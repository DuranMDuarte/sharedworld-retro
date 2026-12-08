package link.sharedworld.versioned;

import link.sharedworld.api.ProfileCertificateData;
import link.sharedworld.api.ProfileCertificateFetcher;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.Session;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeoutException;

/**
 * Minecraft 1.7.10 (Forge 10.13.x) implementation of the client-side version seam. Every call that
 * differs between Minecraft generations lives here so the logic layer stays version-neutral.
 */
public final class ClientCompat {
    public static final String MINECRAFT_VERSION = "1.7.10";
    /**
     * 1.7.10 level.dat carries no Anvil DataVersion (introduced in 1.9). 0 makes every snapshot written by a
     * newer Minecraft count as "newer" in {@code WorldVersionGatePolicy}, which is what we want.
     */
    public static final int DATA_VERSION = 0;

    private static final Logger LOGGER = LogManager.getLogger("sharedworld-retro/client-compat");
    private static final ProfileCertificateFetcher CERTIFICATE_FETCHER = new ProfileCertificateFetcher();

    /** 1.7.10 has no Minecraft.addScheduledTask: tasks are queued here and run at the end of each client tick. */
    private static final Queue<Runnable> CLIENT_TASKS = new ConcurrentLinkedQueue<Runnable>();
    private static volatile Thread clientThread;

    private ClientCompat() {
    }

    public static String currentMinecraftVersion() {
        return MINECRAFT_VERSION;
    }

    public static int currentDataVersion() {
        return DATA_VERSION;
    }

    // ---------------------------------------------------------------- threading

    /** Remembers the thread that runs the client tick; called from the mod init and every client tick. */
    public static void bindClientThread() {
        clientThread = Thread.currentThread();
    }

    public static boolean isClientThread() {
        return Thread.currentThread() == clientThread;
    }

    /** Runs the task now when already on the client thread, otherwise at the end of the next client tick. */
    public static void runOnClientThread(Runnable task) {
        if (isClientThread()) {
            task.run();
        } else {
            CLIENT_TASKS.add(task);
        }
    }

    /** Always defers to the end of the next client tick, even from the client thread. */
    public static void runLater(Runnable task) {
        CLIENT_TASKS.add(task);
    }

    /** Client tick entry (see SharedWorldForgeEvents): runs the tasks queued so far. */
    public static void drainClientTasks() {
        int budget = CLIENT_TASKS.size();
        while (budget-- > 0) {
            Runnable task = CLIENT_TASKS.poll();
            if (task == null) {
                return;
            }
            try {
                task.run();
            } catch (RuntimeException exception) {
                LOGGER.warn("SharedWorld Retro client task failed", exception);
            }
        }
    }

    // ---------------------------------------------------------------- identity

    public static String playerName() {
        return Minecraft.getMinecraft().getSession().getUsername();
    }

    public static UUID playerUuid() {
        Session session = Minecraft.getMinecraft().getSession();
        String raw = session.getPlayerID();
        if (raw != null) {
            String compact = raw.replace("-", "").trim();
            if (compact.length() == 32) {
                try {
                    return UUID.fromString(compact.substring(0, 8) + "-" + compact.substring(8, 12) + "-"
                            + compact.substring(12, 16) + "-" + compact.substring(16, 20) + "-" + compact.substring(20));
                } catch (IllegalArgumentException ignored) {
                    // fall through to the offline UUID
                }
            }
        }
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + session.getUsername()).getBytes(StandardCharsets.UTF_8));
    }

    /** Session.getSessionID() is "token:&lt;accessToken&gt;:&lt;profileId&gt;" for an authenticated session. */
    public static String accessToken() {
        String sessionId = Minecraft.getMinecraft().getSession().getSessionID();
        if (sessionId != null && sessionId.startsWith("token:")) {
            String[] parts = sessionId.split(":");
            if (parts.length >= 2) {
                return parts[1];
            }
        }
        return sessionId == null ? "" : sessionId;
    }

    public static Optional<ProfileCertificateData> profileCertificate() throws IOException, InterruptedException, TimeoutException {
        java.nio.file.Path cacheFile = Minecraft.getMinecraft().mcDataDir.toPath().resolve("sharedworld").resolve("profilekeys").resolve(playerUuid() + ".json");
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

    // ---------------------------------------------------------------- screens / chat

    public static GuiScreen currentScreen() {
        return Minecraft.getMinecraft().currentScreen;
    }

    /** Opens a screen on the client thread (Minecraft.displayGuiScreen is not thread-safe). */
    public static void setScreen(final GuiScreen screen) {
        final Minecraft minecraft = Minecraft.getMinecraft();
        runOnClientThread(new Runnable() {
            @Override
            public void run() {
                minecraft.displayGuiScreen(screen);
            }
        });
    }

    /** Shows a line in the local chat HUD. */
    public static void showChatMessage(String text) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.thePlayer != null) {
            minecraft.thePlayer.addChatMessage(new ChatComponentText(text));
        }
    }

    public static GuiScreen currentScreen(Minecraft minecraft) {
        return minecraft.currentScreen;
    }

    // ---------------------------------------------------------------- leaving a world

    /** Leaves the current world exactly like the vanilla "Save and Quit" button, ending on the main menu. */
    public static void disconnectFromWorld(Minecraft minecraft) {
        if (disconnecting) {
            return;
        }
        disconnecting = true;
        try {
            startShutdownGuard(minecraft);
            if (minecraft.theWorld != null) {
                minecraft.theWorld.sendQuittingDisconnectingPacket();
                stopIncomingPackets(minecraft);
                drainScheduledTasks(minecraft);
            }
            minecraft.loadWorld((WorldClient) null);
            minecraft.displayGuiScreen(new net.minecraft.client.gui.GuiMainMenu());
        } finally {
            disconnecting = false;
        }
    }

    private static volatile boolean disconnecting;

    /** Called before vanilla's own Save and Quit: stop queuing packets and run the pending ones while the world exists. */
    public static void prepareQuit(Minecraft minecraft) {
        if (minecraft.theWorld != null) {
            stopIncomingPackets(minecraft);
            drainScheduledTasks(minecraft);
        }
    }

    /**
     * 1.12.2 needed a helper thread here: its integrated-server shutdown blocks the client thread on a task
     * queued to the server thread. 1.7.10's MinecraftServer has no such task queue, so there is nothing to
     * unblock; the method stays so the shared call sites (SharedWorldForgeEvents) read the same.
     */
    public static void startShutdownGuard(final Minecraft minecraft) {
    }

    /**
     * Packets already queued for the main thread would run after the world is gone and throw NPEs.
     * Stop reading and run what is queued while the world still exists. Best effort: the method names
     * are looked up under both their SRG and MCP names.
     */
    private static void stopIncomingPackets(Minecraft minecraft) {
        try {
            Object handler = minecraft.getNetHandler();
            if (handler == null) {
                return;
            }
            java.lang.reflect.Method getManager = findMethod(handler.getClass(), "getNetworkManager", "func_147298_b");
            Object manager = getManager.invoke(handler);
            java.lang.reflect.Method disable = findMethod(manager.getClass(), "disableAutoRead", "func_150721_g");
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
