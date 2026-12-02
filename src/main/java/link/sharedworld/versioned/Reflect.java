package link.sharedworld.versioned;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * Minecraft 1.7.10 keeps many members under their SRG name (func_152605_a ...) in MCP stable_12.
 * This looks a method up by any of several candidate names (SRG and mapped) and argument types,
 * so the same code runs in the dev environment and in an obfuscated production jar.
 */
final class Reflect {
    private Reflect() {
    }

    /** Invokes the first method on {@code target} (or a superclass) whose name is in {@code names} and accepts {@code args}. */
    static Object call(Object target, String[] names, Object... args) {
        Method method = find(target.getClass(), names, args);
        if (method == null) {
            throw new IllegalStateException("No method " + names[0] + " on " + target.getClass().getName());
        }
        try {
            method.setAccessible(true);
            return method.invoke(target, args);
        } catch (InvocationTargetException exception) {
            Throwable cause = exception.getCause();
            if (cause instanceof RuntimeException) {
                throw (RuntimeException) cause;
            }
            throw new IllegalStateException(cause);
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static Method find(Class<?> type, String[] names, Object[] args) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            for (Method method : current.getDeclaredMethods()) {
                if (accepts(method, names, args)) {
                    return method;
                }
            }
        }
        return null;
    }

    private static boolean accepts(Method method, String[] names, Object[] args) {
        boolean named = false;
        for (String name : names) {
            if (name.equals(method.getName())) {
                named = true;
                break;
            }
        }
        if (!named) {
            return false;
        }
        Class<?>[] types = method.getParameterTypes();
        if (types.length != args.length) {
            return false;
        }
        for (int i = 0; i < types.length; i++) {
            if (args[i] != null && !wrap(types[i]).isInstance(args[i])) {
                return false;
            }
        }
        return true;
    }

    private static Class<?> wrap(Class<?> type) {
        if (!type.isPrimitive()) {
            return type;
        }
        if (type == boolean.class) {
            return Boolean.class;
        }
        if (type == int.class) {
            return Integer.class;
        }
        if (type == long.class) {
            return Long.class;
        }
        if (type == double.class) {
            return Double.class;
        }
        if (type == float.class) {
            return Float.class;
        }
        if (type == short.class) {
            return Short.class;
        }
        if (type == byte.class) {
            return Byte.class;
        }
        return Character.class;
    }
}
