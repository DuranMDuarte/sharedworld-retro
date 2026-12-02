package link.sharedworld.versioned;

import link.sharedworld.api.ProfileCertificateData;
import link.sharedworld.api.ProfileCertificateFetcher;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;

import java.io.IOException;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeoutException;

/**
 * Minecraft 1.12.2 (Forge) implementation of the client-side version seam. Every call that
 * differs between Minecraft generations lives here so the logic layer stays version-neutral.
 */
public final class ClientCompat {
    public static final String MINECRAFT_VERSION = "1.12.2";
    /** The Anvil DataVersion Minecraft 1.12.2 writes into level.dat. */
    public static final int DATA_VERSION = 1343;

    private static final ProfileCertificateFetcher CERTIFICATE_FETCHER = new ProfileCertificateFetcher();

    private ClientCompat() {
    }

    public static String currentMinecraftVersion() {
        return MINECRAFT_VERSION;
    }

    public static int currentDataVersion() {
        return DATA_VERSION;
    }

    public static String playerName() {
        return Minecraft.getMinecraft().getSession().getUsername();
    }

    public static UUID playerUuid() {
        return Minecraft.getMinecraft().getSession().getProfile().getId();
    }

    public static String accessToken() {
        return Minecraft.getMinecraft().getSession().getToken();
    }

    public static Optional<ProfileCertificateData> profileCertificate() throws IOException, InterruptedException, TimeoutException {
        java.nio.file.Path cacheFile = Minecraft.getMinecraft().gameDir.toPath().resolve("sharedworld").resolve("profilekeys").resolve(playerUuid() + ".json");
        return CERTIFICATE_FETCHER.fetch(accessToken(), cacheFile);
    }

    private static volatile String exceptionFailure;

    public static void recordProfileKeyFailure(String text) {
        exceptionFailure = "the request failed (" + text + "). Check your internet/firewall and that Java 8 is recent (8u101+).";
    }

    /** Why the last profile-key fetch failed, or null. */
    public static String lastProfileKeyFailure() {
        String fetcher = CERTIFICATE_FETCHER.lastFailure();
        return fetcher != null ? fetcher : exceptionFailure;
    }

    public static GuiScreen currentScreen() {
        return Minecraft.getMinecraft().currentScreen;
    }

    /** Opens a screen on the client thread (Minecraft.displayGuiScreen is not thread-safe). */
    public static void setScreen(final GuiScreen screen) {
        final Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.isCallingFromMinecraftThread()) {
            minecraft.displayGuiScreen(screen);
        } else {
            minecraft.addScheduledTask(new Runnable() {
                @Override
                public void run() {
                    minecraft.displayGuiScreen(screen);
                }
            });
        }
    }

    /** Shows a line in the local chat HUD. */
    public static void showChatMessage(String text) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.player != null) {
            minecraft.player.sendMessage(new net.minecraft.util.text.TextComponentString(text));
        }
    }

    public static GuiScreen currentScreen(Minecraft minecraft) {
        return minecraft.currentScreen;
    }

    /** Leaves the current world exactly like the vanilla "Save and Quit" button, ending on the main menu. */
    public static void disconnectFromWorld(Minecraft minecraft) {
        if (disconnecting) {
            return;
        }
        disconnecting = true;
        try {
            startShutdownGuard(minecraft);
            if (minecraft.world != null) {
                minecraft.world.sendQuittingDisconnectingPacket();
                stopIncomingPackets(minecraft);
                drainScheduledTasks(minecraft);
            }
            minecraft.loadWorld(null);
            minecraft.displayGuiScreen(new net.minecraft.client.gui.GuiMainMenu());
        } finally {
            disconnecting = false;
        }
    }

    private static volatile boolean disconnecting;

    /** Called before vanilla's own Save and Quit: stop queuing packets and run the pending ones while the world exists. */
    public static void prepareQuit(Minecraft minecraft) {
        if (minecraft.world != null) {
            stopIncomingPackets(minecraft);
            drainScheduledTasks(minecraft);
        }
    }
    private static volatile boolean guardRunning;

    /**
     * Vanilla's integrated-server shutdown blocks the client thread on a task queued to the server thread.
     * When the server already stopped itself (player logged out), nothing ever runs that task and the game
     * stops responding. This guard runs the queued tasks from a helper thread once the server thread is gone.
     */
    public static void startShutdownGuard(final Minecraft minecraft) {
        final Object server = minecraft.getIntegratedServer();
        if (server == null || guardRunning) {
            return;
        }
        guardRunning = true;
        Thread guard = new Thread(new Runnable() {
            @Override
            @SuppressWarnings("unchecked")
            public void run() {
                try {
                    java.lang.reflect.Field queueField = findFieldUp(server.getClass(), "futureTaskQueue", "field_175589_i");
                    java.lang.reflect.Field threadField = findFieldUp(server.getClass(), "serverThread", "field_175590_aa");
                    if (queueField == null || threadField == null) {
                        return;
                    }
                    long end = System.currentTimeMillis() + 120000L;
                    while (System.currentTimeMillis() < end) {
                        Thread.sleep(150L);
                        Thread serverThread = (Thread) threadField.get(server);
                        if (serverThread != null && serverThread.isAlive()) {
                            continue;
                        }
                        java.util.Queue<java.util.concurrent.FutureTask<?>> queue =
                                (java.util.Queue<java.util.concurrent.FutureTask<?>>) queueField.get(server);
                        boolean ran = false;
                        while (true) {
                            java.util.concurrent.FutureTask<?> task;
                            synchronized (queue) {
                                task = queue.poll();
                            }
                            if (task == null) {
                                break;
                            }
                            ran = true;
                            try {
                                task.run();
                            } catch (RuntimeException ignored) {
                                // keep draining
                            }
                        }
                        if (ran) {
                            return;
                        }
                    }
                } catch (Exception | LinkageError ignored) {
                    // best effort
                } finally {
                    guardRunning = false;
                }
            }
        }, "sharedworld-shutdown-guard");
        guard.setDaemon(true);
        guard.start();
    }

    private static java.lang.reflect.Field findFieldUp(Class<?> type, String... names) {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            for (String name : names) {
                try {
                    java.lang.reflect.Field field = c.getDeclaredField(name);
                    field.setAccessible(true);
                    return field;
                } catch (NoSuchFieldException ignored) {
                    // next
                }
            }
        }
        return null;
    }


    /**
     * Packets already queued for the main thread would run after the world is gone and throw NPEs
     * (SPacketEntity*, "Error executing task"). Stop reading and run what is queued while the world still exists.
     */
    private static void stopIncomingPackets(Minecraft minecraft) {
        try {
            Object handler = minecraft.getConnection();
            if (handler == null) {
                return;
            }
            java.lang.reflect.Method getManager = findMethod(handler.getClass(), "getNetworkManager", "func_147298_b");
            Object manager = getManager.invoke(handler);
            java.lang.reflect.Method disable = findMethod(manager.getClass(), "disableAutoRead", "func_150434_a");
            disable.invoke(manager);
        } catch (Exception | LinkageError ignored) {
            // best effort
        }
    }

    @SuppressWarnings("unchecked")
    private static void drainScheduledTasks(Minecraft minecraft) {
        try {
            java.lang.reflect.Field field = null;
            for (String name : new String[] {"scheduledTasks", "field_152351_aB"}) {
                try {
                    field = Minecraft.class.getDeclaredField(name);
                    break;
                } catch (NoSuchFieldException ignored) {
                    // next mapping
                }
            }
            if (field == null) {
                return;
            }
            field.setAccessible(true);
            java.util.Queue<java.util.concurrent.FutureTask<?>> queue =
                    (java.util.Queue<java.util.concurrent.FutureTask<?>>) field.get(minecraft);
            for (int i = 0; i < 4096; i++) {
                java.util.concurrent.FutureTask<?> task;
                synchronized (queue) {
                    task = queue.poll();
                }
                if (task == null) {
                    break;
                }
                try {
                    task.run();
                } catch (RuntimeException ignored) {
                    // a stale packet must not block leaving the world
                }
            }
        } catch (Exception | LinkageError ignored) {
            // best effort
        }
    }

    private static java.lang.reflect.Method findMethod(Class<?> type, String... names) throws NoSuchMethodException {
        for (String name : names) {
            try {
                java.lang.reflect.Method method = type.getMethod(name);
                method.setAccessible(true);
                return method;
            } catch (NoSuchMethodException ignored) {
                // next mapping
            }
        }
        throw new NoSuchMethodException(names[0]);
    }

    /** True for the transient screens vanilla shows while a world is being entered. */
    public static boolean isWorldEntryScreen(GuiScreen screen) {
        return screen instanceof net.minecraft.client.gui.GuiDownloadTerrain
                || screen instanceof net.minecraft.client.multiplayer.GuiConnecting
                || screen instanceof net.minecraft.client.gui.GuiScreenWorking;
    }
}
