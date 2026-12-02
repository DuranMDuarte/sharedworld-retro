package link.sharedworld.util;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Java 8 stand-ins for the Java 9+ collection factories and I/O helpers the original mod used
 * (Minecraft 1.12.2 runs on Java 8). Behaviour matches the originals closely: factories return
 * unmodifiable collections and reject null elements.
 */
public final class J8 {
    private J8() {
    }

    @SafeVarargs
    public static <T> List<T> listOf(T... items) {
        List<T> copy = new ArrayList<T>(items.length);
        for (T item : items) {
            copy.add(java.util.Objects.requireNonNull(item));
        }
        return Collections.unmodifiableList(copy);
    }

    public static <T> List<T> listCopyOf(Collection<? extends T> items) {
        List<T> copy = new ArrayList<T>(items.size());
        for (T item : items) {
            copy.add(java.util.Objects.requireNonNull(item));
        }
        return Collections.unmodifiableList(copy);
    }

    @SafeVarargs
    public static <T> Set<T> setOf(T... items) {
        Set<T> copy = new LinkedHashSet<T>();
        for (T item : items) {
            if (!copy.add(java.util.Objects.requireNonNull(item))) {
                throw new IllegalArgumentException("duplicate element: " + item);
            }
        }
        return Collections.unmodifiableSet(copy);
    }

    public static <K, V> Map<K, V> mapCopyOf(Map<? extends K, ? extends V> map) {
        Map<K, V> copy = new LinkedHashMap<K, V>();
        for (Map.Entry<? extends K, ? extends V> entry : map.entrySet()) {
            copy.put(java.util.Objects.requireNonNull(entry.getKey()), java.util.Objects.requireNonNull(entry.getValue()));
        }
        return Collections.unmodifiableMap(copy);
    }

    public static <K, V> Map<K, V> mapOf() {
        return Collections.<K, V>emptyMap();
    }

    public static <K, V> Map<K, V> mapOf(K k1, V v1) {
        Map<K, V> map = new LinkedHashMap<K, V>();
        putUnique(map, k1, v1);
        return Collections.unmodifiableMap(map);
    }

    public static <K, V> Map<K, V> mapOf(K k1, V v1, K k2, V v2) {
        Map<K, V> map = new LinkedHashMap<K, V>();
        putUnique(map, k1, v1);
        putUnique(map, k2, v2);
        return Collections.unmodifiableMap(map);
    }

    public static <K, V> Map<K, V> mapOf(K k1, V v1, K k2, V v2, K k3, V v3) {
        Map<K, V> map = new LinkedHashMap<K, V>();
        putUnique(map, k1, v1);
        putUnique(map, k2, v2);
        putUnique(map, k3, v3);
        return Collections.unmodifiableMap(map);
    }

    public static <K, V> Map<K, V> mapOf(K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4) {
        Map<K, V> map = new LinkedHashMap<K, V>();
        putUnique(map, k1, v1);
        putUnique(map, k2, v2);
        putUnique(map, k3, v3);
        putUnique(map, k4, v4);
        return Collections.unmodifiableMap(map);
    }

    public static <K, V> Map<K, V> mapOf(K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k5, V v5) {
        Map<K, V> map = new LinkedHashMap<K, V>();
        putUnique(map, k1, v1);
        putUnique(map, k2, v2);
        putUnique(map, k3, v3);
        putUnique(map, k4, v4);
        putUnique(map, k5, v5);
        return Collections.unmodifiableMap(map);
    }

    public static <K, V> Map<K, V> mapOf(K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k5, V v5, K k6, V v6) {
        Map<K, V> map = new LinkedHashMap<K, V>();
        putUnique(map, k1, v1);
        putUnique(map, k2, v2);
        putUnique(map, k3, v3);
        putUnique(map, k4, v4);
        putUnique(map, k5, v5);
        putUnique(map, k6, v6);
        return Collections.unmodifiableMap(map);
    }

    public static <K, V> Map<K, V> mapOf(K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k5, V v5, K k6, V v6, K k7, V v7) {
        Map<K, V> map = new LinkedHashMap<K, V>();
        putUnique(map, k1, v1);
        putUnique(map, k2, v2);
        putUnique(map, k3, v3);
        putUnique(map, k4, v4);
        putUnique(map, k5, v5);
        putUnique(map, k6, v6);
        putUnique(map, k7, v7);
        return Collections.unmodifiableMap(map);
    }

    public static <K, V> Map<K, V> mapOf(K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k5, V v5, K k6, V v6, K k7, V v7, K k8, V v8) {
        Map<K, V> map = new LinkedHashMap<K, V>();
        putUnique(map, k1, v1);
        putUnique(map, k2, v2);
        putUnique(map, k3, v3);
        putUnique(map, k4, v4);
        putUnique(map, k5, v5);
        putUnique(map, k6, v6);
        putUnique(map, k7, v7);
        putUnique(map, k8, v8);
        return Collections.unmodifiableMap(map);
    }

    public static <K, V> Map<K, V> mapOf(K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k5, V v5, K k6, V v6, K k7, V v7, K k8, V v8, K k9, V v9) {
        Map<K, V> map = new LinkedHashMap<K, V>();
        putUnique(map, k1, v1);
        putUnique(map, k2, v2);
        putUnique(map, k3, v3);
        putUnique(map, k4, v4);
        putUnique(map, k5, v5);
        putUnique(map, k6, v6);
        putUnique(map, k7, v7);
        putUnique(map, k8, v8);
        putUnique(map, k9, v9);
        return Collections.unmodifiableMap(map);
    }

    public static <K, V> Map<K, V> mapOf(K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k5, V v5, K k6, V v6, K k7, V v7, K k8, V v8, K k9, V v9, K k10, V v10) {
        Map<K, V> map = new LinkedHashMap<K, V>();
        putUnique(map, k1, v1);
        putUnique(map, k2, v2);
        putUnique(map, k3, v3);
        putUnique(map, k4, v4);
        putUnique(map, k5, v5);
        putUnique(map, k6, v6);
        putUnique(map, k7, v7);
        putUnique(map, k8, v8);
        putUnique(map, k9, v9);
        putUnique(map, k10, v10);
        return Collections.unmodifiableMap(map);
    }

    public static <K, V> Map<K, V> mapOf(K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k5, V v5, K k6, V v6, K k7, V v7, K k8, V v8, K k9, V v9, K k10, V v10, K k11, V v11) {
        Map<K, V> map = new LinkedHashMap<K, V>();
        putUnique(map, k1, v1);
        putUnique(map, k2, v2);
        putUnique(map, k3, v3);
        putUnique(map, k4, v4);
        putUnique(map, k5, v5);
        putUnique(map, k6, v6);
        putUnique(map, k7, v7);
        putUnique(map, k8, v8);
        putUnique(map, k9, v9);
        putUnique(map, k10, v10);
        putUnique(map, k11, v11);
        return Collections.unmodifiableMap(map);
    }

    public static <K, V> Map<K, V> mapOf(K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k5, V v5, K k6, V v6, K k7, V v7, K k8, V v8, K k9, V v9, K k10, V v10, K k11, V v11, K k12, V v12) {
        Map<K, V> map = new LinkedHashMap<K, V>();
        putUnique(map, k1, v1);
        putUnique(map, k2, v2);
        putUnique(map, k3, v3);
        putUnique(map, k4, v4);
        putUnique(map, k5, v5);
        putUnique(map, k6, v6);
        putUnique(map, k7, v7);
        putUnique(map, k8, v8);
        putUnique(map, k9, v9);
        putUnique(map, k10, v10);
        putUnique(map, k11, v11);
        putUnique(map, k12, v12);
        return Collections.unmodifiableMap(map);
    }

    private static <K, V> void putUnique(Map<K, V> map, K key, V value) {
        java.util.Objects.requireNonNull(key);
        java.util.Objects.requireNonNull(value);
        if (map.put(key, value) != null) {
            throw new IllegalArgumentException("duplicate key: " + key);
        }
    }

    public static boolean isBlank(String value) {
        for (int i = 0; i < value.length(); i++) {
            if (!Character.isWhitespace(value.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    public static String readString(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    public static Path writeString(Path path, CharSequence content, OpenOption... options) throws IOException {
        return Files.write(path, content.toString().getBytes(StandardCharsets.UTF_8), options);
    }

    public static byte[] readAllBytes(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        transferTo(in, out);
        return out.toByteArray();
    }

    /** InputStream.readNBytes(int): reads up to {@code limit} bytes, stopping early at end of stream. */
    public static byte[] readNBytes(InputStream in, int limit) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(Math.min(limit, 8192));
        byte[] buffer = new byte[8192];
        int remaining = limit;
        while (remaining > 0) {
            int read = in.read(buffer, 0, Math.min(buffer.length, remaining));
            if (read < 0) {
                break;
            }
            out.write(buffer, 0, read);
            remaining -= read;
        }
        return out.toByteArray();
    }

    /** InputStream.readNBytes(byte[], int, int): reads until {@code len} bytes arrive or the stream ends. */
    public static int readNBytes(InputStream in, byte[] target, int off, int len) throws IOException {
        int total = 0;
        while (total < len) {
            int read = in.read(target, off + total, len - total);
            if (read < 0) {
                break;
            }
            total += read;
        }
        return total;
    }

    public static long transferTo(InputStream in, OutputStream out) throws IOException {
        byte[] buffer = new byte[8192];
        long total = 0;
        int read;
        while ((read = in.read(buffer)) >= 0) {
            out.write(buffer, 0, read);
            total += read;
        }
        return total;
    }

    public static <T> boolean isEmpty(java.util.Optional<T> optional) {
        return !optional.isPresent();
    }

    private static final char[] HEX = "0123456789abcdef".toCharArray();

    /** Lowercase hex, like HexFormat.of().formatHex(bytes). */
    public static String toHex(byte[] bytes) {
        char[] out = new char[bytes.length * 2];
        for (int i = 0; i < bytes.length; i++) {
            out[i * 2] = HEX[(bytes[i] >> 4) & 0xf];
            out[i * 2 + 1] = HEX[bytes[i] & 0xf];
        }
        return new String(out);
    }

    /** InputStream.skipNBytes(n): skips exactly n bytes or throws EOFException. */
    public static void skipNBytes(InputStream in, long n) throws IOException {
        long remaining = n;
        while (remaining > 0) {
            long skipped = in.skip(remaining);
            if (skipped > 0) {
                remaining -= skipped;
            } else {
                if (in.read() < 0) {
                    throw new java.io.EOFException();
                }
                remaining--;
            }
        }
    }

    public static String readString(Path path, java.nio.charset.Charset charset) throws IOException {
        return new String(java.nio.file.Files.readAllBytes(path), charset);
    }

    public static Path writeString(Path path, CharSequence content, java.nio.charset.Charset charset, OpenOption... options) throws IOException {
        return java.nio.file.Files.write(path, content.toString().getBytes(charset), options);
    }

    /** Stand-in for Arrays.equals(a, 0, n, b, 0, n) (Java 9+). */
    public static boolean rangeEquals(byte[] a, byte[] b, int length) {
        for (int i = 0; i < length; i++) {
            if (a[i] != b[i]) {
                return false;
            }
        }
        return true;
    }
}
