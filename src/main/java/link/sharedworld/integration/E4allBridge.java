package link.sharedworld.integration;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Thin reflection bridge to the e4all legacy mod's config (link.e4mc.Config.INSTANCE.offlineMode),
 * the value that /e4all offline toggles. No compile-time dependency on e4all.
 */
public final class E4allBridge {
    private E4allBridge() {
    }

    private static Object offlineValue() throws ReflectiveOperationException {
        Class<?> config = Class.forName("link.e4mc.Config");
        Object instance = config.getField("INSTANCE").get(null);
        Field field = config.getField("offlineMode");
        return field.get(instance);
    }

    /** True when e4all's config can be reached. */
    public static boolean isAvailable() {
        try {
            offlineValue();
            return true;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
            return false;
        }
    }

    /** Current value of e4all's "offline mode" (offline profiles may join); false when unreachable. */
    public static boolean isOfflineMode() {
        try {
            Object value = offlineValue();
            return Boolean.TRUE.equals(value.getClass().getMethod("value").invoke(value));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
            return false;
        }
    }

    /**
     * Does what /e4all offline does: flips the config value and, when an integrated server is
     * running, applies it to that server's online mode. Returns the new value, or null on failure.
     */
    public static Boolean toggleOfflineMode(net.minecraft.client.Minecraft minecraft) {
        try {
            Object value = offlineValue();
            boolean offline = !isOfflineMode();
            Method set = null;
            for (Method method : value.getClass().getMethods()) {
                if (method.getName().equals("setValue") && method.getParameterTypes().length == 1) {
                    set = method;
                    break;
                }
            }
            if (set == null) {
                return null;
            }
            set.invoke(value, offline);
            if (minecraft.getIntegratedServer() != null) {
                minecraft.getIntegratedServer().setOnlineMode(!offline);
            }
            return offline;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
            return null;
        }
    }
}
