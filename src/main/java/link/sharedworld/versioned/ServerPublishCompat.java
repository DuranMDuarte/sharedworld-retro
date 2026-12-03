package link.sharedworld.versioned;

import net.minecraft.network.NetworkSystem;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.world.WorldSettings;

/**
 * Opens the integrated server to LAN. 1.7.10's shareToLAN always picks a random free port;
 * a positive requestedPort is additionally bound as its own endpoint. 0 = random port only.
 * The e4mc-retro hook on NetworkSystem.addLanEndpoint tunnels whatever port is opened.
 */
public final class ServerPublishCompat {
    private static volatile int lastPort = -1;

    private ServerPublishCompat() {
    }

    public static int lastPort() {
        return lastPort;
    }

    public static boolean publish(IntegratedServer server, WorldSettings.GameType gameMode, int requestedPort) {
        if (server.getPublic()) {
            return true;
        }
        if (requestedPort > 0) {
            // shareToLAN opens its own random port and cannot be told another one,
            // so a fixed (custom-join-address) port is bound as an extra endpoint first.
            if (!bindExtraEndpoint(networkSystem(server), requestedPort)) {
                return false;
            }
        }
        // A null mode means "keep the world's own game mode" (SharedWorld syncs playerdata).
        // IntegratedServer.getGameType() reads the launch WorldSettings, which can be stale after
        // ServerSettingsCompat.setDefaultGameMode(); the world info is the live value.
        WorldSettings.GameType mode = gameMode != null
                ? gameMode
                : server.worldServerForDimension(0).getWorldInfo().getGameType();
        String port = server.shareToLAN(mode, false);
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

    /** MinecraftServer exposes the NetworkSystem through func_147137_ag; found by return type to survive naming. */
    private static Object networkSystem(IntegratedServer server) {
        for (java.lang.reflect.Method method : server.getClass().getMethods()) {
            if (method.getParameterTypes().length == 0 && NetworkSystem.class.isAssignableFrom(method.getReturnType())) {
                try {
                    return method.invoke(server);
                } catch (Exception exception) {
                    return null;
                }
            }
        }
        return null;
    }

    /** NetworkSystem.addLanEndpoint(InetAddress,int): looked up by signature so it survives name differences. */
    private static boolean bindExtraEndpoint(Object networkSystem, int port) {
        if (networkSystem == null) {
            return false;
        }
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
