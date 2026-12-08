package link.sharedworld.host;


import link.sharedworld.util.J8;import link.sharedworld.sync.ManagedWorldStore;
import link.sharedworld.versioned.EntityFlushCompat;
import link.sharedworld.versioned.ServerTaskCompat;
import link.sharedworld.versioned.WorldFlushCompat;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.world.WorldServer;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.LogManager;

final class WorldSnapshotCaptureCoordinator {
    private static final Logger LOGGER = LogManager.getLogger(WorldSnapshotCaptureCoordinator.class);
    private static final Duration DRAIN_TIMEOUT = Duration.ofSeconds(60);
    private static final Duration SERVER_TASK_TIMEOUT = Duration.ofSeconds(30);
    private final SnapshotHooks hooks;
    private final SnapshotCopyOperation copyOperation;

    WorldSnapshotCaptureCoordinator(ManagedWorldStore worldStore) {
        this(new VanillaSnapshotHooks(), worldStore::createSnapshotStagingCopy);
    }

    WorldSnapshotCaptureCoordinator(SnapshotHooks hooks, SnapshotCopyOperation copyOperation) {
        this.hooks = hooks;
        this.copyOperation = copyOperation;
    }

    /** Drains pending world writes inside a paused-autosave window, then copies the world to staging. */
    Path capture(String worldId, IntegratedServer server) throws IOException, InterruptedException {
        try (AutoSaveWindow window = this.hooks.openAutosaveWindow(worldId, server)) {
            long drainStartedAt = System.nanoTime();
            window.awaitDrains();
            LOGGER.info(
                    "SharedWorld Retro finished autosave snapshot write drain for {} in {} ms",
                    worldId,
                    (System.nanoTime() - drainStartedAt) / 1_000_000L
            );

            long stagingStartedAt = System.nanoTime();
            LOGGER.info("SharedWorld Retro starting autosave snapshot staging copy for {}", worldId);
            Path stagingDirectory = this.copyOperation.copy(worldId);
            LOGGER.info(
                    "SharedWorld Retro finished autosave snapshot staging copy for {} in {} ms",
                    worldId,
                    (System.nanoTime() - stagingStartedAt) / 1_000_000L
            );
            return stagingDirectory;
        }
    }

    interface SnapshotHooks {
        AutoSaveWindow openAutosaveWindow(String worldId, IntegratedServer server) throws IOException, InterruptedException;
    }

    interface AutoSaveWindow extends AutoCloseable {
        void awaitDrains() throws IOException, InterruptedException;

        @Override
        void close() throws IOException, InterruptedException;
    }

    @FunctionalInterface
    interface SnapshotCopyOperation {
        Path copy(String worldId) throws IOException;
    }

    private static final class VanillaSnapshotHooks implements SnapshotHooks {
        @Override
        public AutoSaveWindow openAutosaveWindow(String worldId, IntegratedServer server) throws IOException, InterruptedException {
            if (server == null) {
                return NoOpAutoSaveWindow.INSTANCE;
            }

            AutoSaveWindowOpenRequest openRequest = new AutoSaveWindowOpenRequest(server, worldId);
            try {
                return awaitServerTask(
                        server,
                        openRequest::open,
                        SERVER_TASK_TIMEOUT,
                        worldId,
                        "open",
                        "SharedWorld failed to open the autosave snapshot window."
                );
            } catch (IOException | InterruptedException | RuntimeException | Error exception) {
                openRequest.cancel();
                throw exception;
            }
        }

    }

    private static final class VanillaAutoSaveWindow implements AutoSaveWindow {
        private final IntegratedServer server;
        private final String worldId;
        private final boolean previousAutoSave;
        private final List<CompletableFuture<?>> drainFutures;
        private final List<Runnable> serverThreadEntityDrains;

        private VanillaAutoSaveWindow(
                IntegratedServer server,
                String worldId,
                boolean previousAutoSave,
                List<CompletableFuture<?>> drainFutures,
                List<Runnable> serverThreadEntityDrains
        ) {
            this.server = server;
            this.worldId = worldId;
            this.previousAutoSave = previousAutoSave;
            this.drainFutures = J8.listCopyOf(drainFutures);
            this.serverThreadEntityDrains = J8.listCopyOf(serverThreadEntityDrains);
        }

        @Override
        public void awaitDrains() throws IOException, InterruptedException {
            if (!this.drainFutures.isEmpty()) {
                awaitFuture(
                        CompletableFuture.allOf(this.drainFutures.toArray(new CompletableFuture[0])),
                        DRAIN_TIMEOUT,
                        this.worldId,
                        "drain",
                        "SharedWorld failed while draining queued world writes for snapshot capture."
                );
            }

            if (!this.serverThreadEntityDrains.isEmpty()) {
                awaitServerTask(this.server, () -> {
                    for (Runnable drain : this.serverThreadEntityDrains) {
                        drain.run();
                    }
                    return null;
                }, SERVER_TASK_TIMEOUT, this.worldId, "entity-deserializer-drain",
                        "SharedWorld failed while draining entity deserializer tasks for snapshot capture.");
            }
        }

        @Override
        public void close() throws IOException, InterruptedException {
            try {
                awaitServerTask(this.server, () -> {
                    WorldFlushCompat.setAutoSave(server, this.previousAutoSave);
                    LOGGER.info(
                            "SharedWorld Retro restored vanilla autosave={} after snapshot window for {}",
                            this.previousAutoSave,
                            this.worldId
                    );
                    return null;
                }, SERVER_TASK_TIMEOUT, this.worldId, "restore",
                        "SharedWorld failed to restore vanilla autosave after snapshot capture.");
            } catch (IOException | InterruptedException | RuntimeException | Error exception) {
                LOGGER.warn("SharedWorld Retro failed to restore vanilla autosave after snapshot capture for {}", this.worldId, exception);
                throw exception;
            }
        }
    }

    private static final class AutoSaveWindowOpenRequest {
        private final IntegratedServer server;
        private final String worldId;
        private final AtomicBoolean cancelled = new AtomicBoolean();
        private volatile boolean autoSaveDisabled;
        private volatile boolean previousAutoSave;

        private AutoSaveWindowOpenRequest(IntegratedServer server, String worldId) {
            this.server = server;
            this.worldId = worldId;
        }

        private AutoSaveWindow open() {
            if (this.cancelled.get()) {
                return NoOpAutoSaveWindow.INSTANCE;
            }

            this.previousAutoSave = WorldFlushCompat.isAutoSave(this.server);
            LOGGER.info("SharedWorld Retro disabling vanilla autosave for snapshot window on {}", this.worldId);
            WorldFlushCompat.setAutoSave(this.server, false);
            this.autoSaveDisabled = true;

            try {
                List<CompletableFuture<?>> drainFutures = new ArrayList<>();
                List<Runnable> serverThreadEntityDrains = new ArrayList<>();
                // 1.7.10: MinecraftServer.worldServers (entries can be null while dimensions load)
                for (WorldServer level : this.server.worldServers) {
                    if (level == null) {
                        continue;
                    }
                    drainFutures.add(WorldFlushCompat.synchronizeChunks(level));
                    EntityFlushCompat.collectDrains(level, drainFutures, serverThreadEntityDrains);
                }

                if (this.cancelled.get()) {
                    restoreAutosaveOnServerThread();
                    return NoOpAutoSaveWindow.INSTANCE;
                }

                return new VanillaAutoSaveWindow(this.server, this.worldId, this.previousAutoSave, drainFutures, serverThreadEntityDrains);
            } catch (RuntimeException | Error exception) {
                restoreAutosaveOnServerThread();
                throw exception;
            }
        }

        private void cancel() {
            this.cancelled.set(true);
            if (!this.autoSaveDisabled) {
                return;
            }
            ServerTaskCompat.run(this.server, () -> restoreAutosaveOnServerThread());
        }

        private void restoreAutosaveOnServerThread() {
            if (!this.autoSaveDisabled) {
                return;
            }
            WorldFlushCompat.setAutoSave(this.server, this.previousAutoSave);
            this.autoSaveDisabled = false;
            LOGGER.info(
                    "SharedWorld Retro restored vanilla autosave={} after abandoning snapshot window open for {}",
                    this.previousAutoSave,
                    this.worldId
            );
        }
    }

    private enum NoOpAutoSaveWindow implements AutoSaveWindow {
        INSTANCE;

        @Override
        public void awaitDrains() {
        }

        @Override
        public void close() {
        }
    }

    private static <T> T awaitServerTask(
            IntegratedServer server,
            Supplier<T> supplier,
            Duration timeout,
            String worldId,
            String phase,
            String failureMessage
    ) throws IOException, InterruptedException {
        return awaitFuture(link.sharedworld.versioned.ServerTaskCompat.submit(server, supplier), timeout, worldId, phase, failureMessage);
    }

    private static <T> T awaitFuture(
            CompletableFuture<T> future,
            Duration timeout,
            String worldId,
            String phase,
            String failureMessage
    ) throws IOException, InterruptedException {
        try {
            return future.get(timeout.toMillis(), java.util.concurrent.TimeUnit.MILLISECONDS);
        } catch (TimeoutException exception) {
            String timeoutMessage = "SharedWorld timed out after " + timeout.getSeconds()
                    + " seconds during snapshot capture phase '" + phase + "' for " + worldId + ".";
            LOGGER.warn(timeoutMessage, exception);
            throw new IOException(timeoutMessage, exception);
        } catch (ExecutionException exception) {
            Throwable cause = exception.getCause();
            if (cause instanceof IOException) {
                IOException ioException = (IOException) cause;
                throw ioException;
            }
            if (cause instanceof InterruptedException) {
                InterruptedException interruptedException = (InterruptedException) cause;
                throw interruptedException;
            }
            if (cause instanceof RuntimeException) {
                RuntimeException runtimeException = (RuntimeException) cause;
                throw runtimeException;
            }
            if (cause instanceof Error) {
                Error error = (Error) cause;
                throw error;
            }
            throw new IOException(failureMessage, cause);
        }
    }
}
