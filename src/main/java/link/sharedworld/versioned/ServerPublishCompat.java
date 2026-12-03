package link.sharedworld.versioned;

import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.world.GameType;

/**
 * Opens the integrated server to LAN. 1.12.2's shareToLAN always picks a random free port;
 * a positive requestedPort is additionally bound as its own endpoint. 0 = random port only.
 * The e4mc-retro hook on NetworkSystem.addEndpoint tunnels whatever port is opened.
 */
public final class ServerPublishCompat {
    private static volatile int lastPort = -1;

    private ServerPublishCompat() {
    }

    public static int lastPort() {
        return lastPort;
    }

    public static boolean publish(IntegratedServer server, GameType gameMode, int requestedPort) {
        if (server.getPublic()) {
            return true;
        }
        if (requestedPort > 0) {
            // 1.12.2's shareToLAN opens its own random port and cannot be told another one,
            // so a fixed (custom-join-address) port is bound as an extra endpoint first.
            if (!bindExtraEndpoint(server.getNetworkSystem(), requestedPort)) {
                return false;
            }
        }
        // e4all's "offline mode" (same switch as /e4all offline): let offline profiles join.
        if (link.sharedworld.integration.E4allBridge.isOfflineMode()) {
            server.setOnlineMode(false);
        }
        // A null mode means "keep the world's own game mode" (SharedWorld syncs playerdata).
        String port = server.shareToLAN(gameMode != null ? gameMode : server.getGameType(), false);
        if (port == null) {
            return false;
        }
        try {
            lastPort = requestedPort > 0 ? requestedPort : Integer.parseInt(port.trim());
        } catch (NumberFormatException ignored) {
            lastPort = server.getServerPort();
        }
        return true;
    }

    /** NetworkSystem.addLanEndpoint/addEndpoint(InetAddress,int): looked up by signature so it survives name differences. */
    private static boolean bindExtraEndpoint(Object networkSystem, int port) {
        for (java.lang.reflect.Method method : networkSystem.getClass().getMethods()) {
            Class<?>[] types = method.getParameterTypes();
            if (types.length == 2 && types[0] == java.net.InetAddress.class && types[1] == int.class) {
                try {
                    method.invoke(networkSystem, null, port);
                    return true;
                } catch (Exception exception) {
                    return false;
                }
            }
        }
        return false;
    }
}
