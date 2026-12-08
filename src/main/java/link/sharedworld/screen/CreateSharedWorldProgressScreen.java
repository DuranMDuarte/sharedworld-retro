package link.sharedworld.screen;

import link.sharedworld.SharedWorldClient;
import link.sharedworld.progress.SharedWorldProgressState;
import link.sharedworld.sync.ManagedWorldStore;
import link.sharedworld.sync.WorldSyncCoordinator;
import link.sharedworld.text.Component;
import net.minecraft.client.gui.GuiButton;

import java.nio.file.Path;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/** Runs the create flow; cancelling interrupts the worker, which deletes the half-created world. */
public final class CreateSharedWorldProgressScreen extends BaseScreen {
    private static final long LEASE_KEEPALIVE_INTERVAL_MS = 30_000L;

    private final SharedWorldScreen parent;
    private final CreateSharedWorldScreen.CreateRequest request;
    private final ManagedWorldStore worldStore = new ManagedWorldStore();
    private final SharedWorldCreateFlow createFlow = new SharedWorldCreateFlow(
            new SharedWorldCreateFlow.CreateBackend() {
                @Override
                public link.sharedworld.api.SharedWorldModels.CreateWorldResultDto createWorld(String name, String motdLine1, String customIconPngBase64, link.sharedworld.api.SharedWorldModels.ImportedWorldSourceDto importSource, String storageLinkSessionId, boolean useLinkedStorageAccount, String linkedStorageProvider) throws java.io.IOException, InterruptedException {
                    return SharedWorldClient.apiClient().createWorld(name, motdLine1, null, customIconPngBase64, importSource, storageLinkSessionId, useLinkedStorageAccount, linkedStorageProvider);
                }

                @Override
                public void releaseHost(String worldId, boolean graceful, long runtimeEpoch, String hostToken) throws java.io.IOException, InterruptedException {
                    SharedWorldClient.apiClient().releaseHost(worldId, graceful, runtimeEpoch, hostToken);
                }

                @Override
                public void heartbeatHost(String worldId, long runtimeEpoch, String hostToken) throws java.io.IOException, InterruptedException {
                    SharedWorldClient.apiClient().heartbeatHost(worldId, runtimeEpoch, hostToken, null);
                }

                @Override
                public void deleteWorld(String worldId) throws java.io.IOException, InterruptedException {
                    SharedWorldClient.apiClient().deleteWorld(worldId);
                }

                @Override
                public String canonicalAssignedPlayerUuidWithHyphens(String backendAssignedPlayerUuid) {
                    return SharedWorldClient.apiClient().canonicalAssignedPlayerUuidWithHyphens(backendAssignedPlayerUuid);
                }
            },
            new SharedWorldCreateFlow.IconEncoder() {
                @Override
                public String encodePngBase64(Path path) throws java.io.IOException {
                    return SharedWorldClient.customIconStore().encodePngBase64(path);
                }
            },
            new InitialSnapshotUploadPipeline.WorkingCopyStore() {
                @Override
                public void resetWorkingCopy(String worldId) throws java.io.IOException {
                    worldStore.resetWorkingCopy(worldId);
                }

                @Override
                public Path workingCopy(String worldId) {
                    return worldStore.workingCopy(worldId);
                }
            },
            new InitialSnapshotUploadPipeline.SnapshotUploader() {
                private final WorldSyncCoordinator syncCoordinator = new WorldSyncCoordinator(SharedWorldClient.apiClient(), worldStore);

                @Override
                public void uploadSnapshot(String worldId, Path worldDirectory, String hostPlayerUuid, long runtimeEpoch, String hostToken, link.sharedworld.sync.WorldSyncProgressListener progressListener) throws java.io.IOException, InterruptedException {
                    this.syncCoordinator.uploadSnapshot(worldId, worldDirectory, hostPlayerUuid, runtimeEpoch, hostToken, progressListener);
                }
            },
            new InitialSnapshotUploadPipeline.LeaseKeepAlive() {
                @Override
                public AutoCloseable start(Runnable heartbeat) {
                    final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(new java.util.concurrent.ThreadFactory() {
                        @Override
                        public Thread newThread(Runnable runnable) {
                            Thread thread = new Thread(runnable, "sharedworld-create-keepalive");
                            thread.setDaemon(true);
                            return thread;
                        }
                    });
                    scheduler.scheduleWithFixedDelay(heartbeat, LEASE_KEEPALIVE_INTERVAL_MS, LEASE_KEEPALIVE_INTERVAL_MS, TimeUnit.MILLISECONDS);
                    return new AutoCloseable() {
                        @Override
                        public void close() {
                            scheduler.shutdownNow();
                        }
                    };
                }
            }
    );

    private volatile SharedWorldProgressState progressState = SharedWorldProgressState.indeterminate(
            Component.translatable("screen.sharedworld.create_progress_title"),
            Component.translatable("screen.sharedworld.progress.preparing_world"),
            "create_prepare",
            null);
    private boolean started;
    private volatile Thread workerThread;
    private volatile boolean cancelRequested;
    private GuiButton cancelButton;

    public CreateSharedWorldProgressScreen(SharedWorldScreen parent, CreateSharedWorldScreen.CreateRequest request) {
        this.parent = parent;
        this.request = request;
    }

    @Override
    protected void build() {
        this.cancelButton = this.addCentered(this.height - 40, Component.translatable("screen.sharedworld.cancel").getString(), new Runnable() {
            @Override
            public void run() {
                requestCancel();
            }
        });
        this.cancelButton.enabled = !this.cancelRequested;
        if (!this.started) {
            this.started = true;
            this.start();
        }
    }

    private void requestCancel() {
        if (this.cancelRequested) {
            return;
        }
        this.cancelRequested = true;
        this.cancelButton.enabled = false;
        Thread worker = this.workerThread;
        if (worker != null) {
            worker.interrupt();
        }
    }

    private void start() {
        Async.run(new Supplier<SharedWorldCreateFlow.Outcome>() {
            @Override
            public SharedWorldCreateFlow.Outcome get() {
                workerThread = Thread.currentThread();
                try {
                    return createFlow.create(request, new InitialSnapshotUploadPipeline.ProgressSink() {
                        @Override
                        public void updateDeterminate(Component label, String phase, double targetFraction, Long bytesDone, Long bytesTotal) {
                            progressState = SharedWorldProgressState.determinate(
                                    Component.translatable("screen.sharedworld.create_progress_title"), label, phase, targetFraction, progressState, bytesDone, bytesTotal);
                        }

                        @Override
                        public void updateIndeterminate(Component label, String phase) {
                            progressState = SharedWorldProgressState.indeterminate(
                                    Component.translatable("screen.sharedworld.create_progress_title"), label, phase, progressState);
                        }
                    });
                } catch (Exception exception) {
                    throw new RuntimeException(exception);
                } finally {
                    workerThread = null;
                    Thread.interrupted(); // do not leak the interrupt flag into the shared IO pool
                }
            }
        }, new BiConsumer<SharedWorldCreateFlow.Outcome, Throwable>() {
            @Override
            public void accept(SharedWorldCreateFlow.Outcome outcome, Throwable error) {
                if (error != null) {
                    if (cancelRequested) {
                        parent.showTransientWarning(link.sharedworld.SharedWorldText.string("screen.sharedworld.create_cancelled"));
                        goTo(parent);
                        return;
                    }
                    Throwable cause = error.getCause() == null ? error : error.getCause();
                    SharedWorldClient.LOGGER.warn("SharedWorld Retro world create failed", cause);
                    goTo(CreateSharedWorldScreen.restored(parent, request, link.sharedworld.api.SharedWorldApiClient.friendlyErrorMessage(cause)));
                    return;
                }
                parent.onChildOperationFinished(outcome.worldId());
                goTo(new SharedWorldInviteScreen(parent, outcome.world(), true));
            }
        });
    }

    @Override
    protected void drawContent(int mouseX, int mouseY, float partialTicks) {
        this.drawProgress(this.progressState, this.height / 2);
    }
}
