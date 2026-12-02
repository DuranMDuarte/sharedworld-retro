package link.sharedworld;

import link.sharedworld.api.SharedWorldApiClient;
import link.sharedworld.integration.SharedWorldConnector;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public final class SharedWorldCoordinatorSupport {
    private SharedWorldCoordinatorSupport() {
    }

    public interface AsyncBridge {
        <T> void supply(ThrowingSupplier<T> supplier, BiConsumer<T, Throwable> completion);

        void run(ThrowingRunnable runnable, Consumer<Throwable> completion);
    }

    public interface ClientShell {
        boolean isIntegratedServerRunning();

        boolean hasLevel();

        boolean isLocalServer();

        GuiScreen currentScreen();

        void setScreen(GuiScreen screen);

        void disconnectFromWorld();

        void openMainScreen(GuiScreen parent);

        void openMembershipRevokedScreen(GuiScreen parent);

        void connect(GuiScreen parent, String joinTarget, String worldId, String worldName, long runtimeEpoch, Consumer<Throwable> failureHandler);

        void clearPlaySession();

        /** The active SharedWorld play session, or null when not in one. Test shells default to none. */
        default SharedWorldPlaySessionTracker.ActiveWorldSession currentPlaySession() {
            return null;
        }

        /**
         * Whether the open singleplayer server is running a SharedWorld-managed world.
         * Fails closed ([P9]): a shell that cannot tell must treat the world as
         * NOT managed, so lifecycle machinery never touches a vanilla world.
         * Shells that do run managed worlds must override this.
         */
        default boolean isManagedWorldOpen() {
            return false;
        }
    }

    @FunctionalInterface
    public interface Clock {
        long nowMillis();
    }

    @FunctionalInterface
    public interface PlayerIdentity {
        String currentPlayerUuid();
    }

    @FunctionalInterface
    public interface ThrowingSupplier<T> {
        T get() throws Exception;
    }

    @FunctionalInterface
    public interface ThrowingRunnable {
        void run() throws Exception;
    }

    public static AsyncBridge asyncBridge(Executor backgroundExecutor, Consumer<Runnable> mainThreadExecutor) {
        Objects.requireNonNull(backgroundExecutor, "backgroundExecutor");
        Objects.requireNonNull(mainThreadExecutor, "mainThreadExecutor");
        return new AsyncBridge() {
            @Override
            public <T> void supply(ThrowingSupplier<T> supplier, BiConsumer<T, Throwable> completion) {
                CompletableFuture
                        .supplyAsync(() -> {
                            try {
                                return supplier.get();
                            } catch (Exception exception) {
                                throw new RuntimeException(exception);
                            }
                        }, backgroundExecutor)
                        .whenComplete((result, error) -> mainThreadExecutor.accept(() -> completion.accept(result, error)));
            }

            @Override
            public void run(ThrowingRunnable runnable, Consumer<Throwable> completion) {
                CompletableFuture
                        .runAsync(() -> {
                            try {
                                runnable.run();
                            } catch (Exception exception) {
                                throw new RuntimeException(exception);
                            }
                        }, backgroundExecutor)
                        .whenComplete((unused, error) -> mainThreadExecutor.accept(() -> completion.accept(error)));
            }
        };
    }

    public static ClientShell liveClientShell() {
        return new ClientShell() {
            @Override
            public boolean isIntegratedServerRunning() {
                return Minecraft.getMinecraft().isIntegratedServerRunning();
            }

            @Override
            public boolean hasLevel() {
                return Minecraft.getMinecraft().world != null;
            }

            @Override
            public boolean isLocalServer() {
                return Minecraft.getMinecraft().isIntegratedServerRunning();
            }

            @Override
            public GuiScreen currentScreen() {
                return link.sharedworld.versioned.ClientCompat.currentScreen(Minecraft.getMinecraft());
            }

            @Override
            public void setScreen(GuiScreen screen) {
                onMainThread(() -> link.sharedworld.versioned.ClientCompat.setScreen(screen));
            }

            @Override
            public void disconnectFromWorld() {
                onMainThread(() -> link.sharedworld.versioned.ClientCompat.disconnectFromWorld(Minecraft.getMinecraft()));
            }

            @Override
            public void openMainScreen(GuiScreen parent) {
                onMainThread(() -> SharedWorldClient.openMainScreen(parent));
            }

            @Override
            public void openMembershipRevokedScreen(GuiScreen parent) {
                onMainThread(() -> SharedWorldClient.openMembershipRevokedScreen(parent));
            }

            @Override
            public void connect(GuiScreen parent, String joinTarget, String worldId, String worldName, long runtimeEpoch, Consumer<Throwable> failureHandler) {
                onMainThread(() -> SharedWorldConnector.connect(parent, joinTarget, worldId, worldName, runtimeEpoch, failureHandler));
            }

            @Override
            public void clearPlaySession() {
                SharedWorldClient.playSessionTracker().clear();
                SharedWorldDevSessionBridge.clearHostingSession();
            }

            @Override
            public SharedWorldPlaySessionTracker.ActiveWorldSession currentPlaySession() {
                return SharedWorldClient.playSessionTracker().currentSession();
            }

            @Override
            public boolean isManagedWorldOpen() {
                return link.sharedworld.host.SharedWorldServerIdentity.isManagedWorldServer(
                        Minecraft.getMinecraft().getIntegratedServer());
            }
        };
    }

    public static Clock systemClock() {
        return System::currentTimeMillis;
    }

    public static PlayerIdentity currentPlayerIdentity() {
        return SharedWorldApiClient::currentPlayerUuid;
    }

    /** Runs on the client thread: inline when already there, else scheduled. */
    private static void onMainThread(Runnable action) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.isCallingFromMinecraftThread()) {
            action.run();
            return;
        }
        minecraft.addScheduledTask(action);
    }
}
