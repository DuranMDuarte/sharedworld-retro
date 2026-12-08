package link.sharedworld.sync;


import link.sharedworld.util.J8;import com.google.gson.Gson;
import link.sharedworld.api.SharedWorldModels.PackedManifestFileDto;
import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.LogManager;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Persistent per-world cache of expensive scan results: file content hashes
 * keyed by (size, mtime) and pack hashes keyed by a fingerprint of the pack's
 * member entries.
 *
 * <p>The cache is strictly advisory. Every consumer whose correctness depends
 * on real bytes (delta base checks, post-download verification) hashes the
 * actual file regardless, so a stale entry can only cost a needless transfer,
 * never a corrupt sync. That is the same trust model rsync and git place in
 * their stat caches.
 */
public final class WorldScanCache {
    private static final Logger LOGGER = LogManager.getLogger("sharedworld-retro-sync");
    private static final Gson GSON = new Gson();
    private static final int FORMAT_VERSION = 1;
    private static final String DISABLE_PROPERTY = "sharedworld.dev.disableScanCache";
    /**
     * A file hashed in the same instant it was last written could be rewritten
     * again without the mtime ticking; entries whose mtime is within this
     * window of when they were recorded are never trusted (git's racy-stat
     * rule).
     */
    private static final long RACY_MTIME_WINDOW_MS = 2_000L;

    private final Path cacheFile;
    private final ConcurrentHashMap<String, FileEntry> files;
    private final ConcurrentHashMap<String, PackEntry> packs;

    private WorldScanCache(Path cacheFile, Map<String, FileEntry> files, Map<String, PackEntry> packs) {
        this.cacheFile = cacheFile;
        this.files = new ConcurrentHashMap<>(files);
        this.packs = new ConcurrentHashMap<>(packs);
    }

    public static WorldScanCache load(Path cacheFile) {
        if (isDisabled() || !Files.exists(cacheFile)) {
            return new WorldScanCache(cacheFile, J8.mapOf(), J8.mapOf());
        }
        try (Reader reader = Files.newBufferedReader(cacheFile, StandardCharsets.UTF_8)) {
            PersistedCache persisted = GSON.fromJson(reader, PersistedCache.class);
            if (persisted == null || persisted.formatVersion() != FORMAT_VERSION
                    || persisted.files() == null || persisted.packs() == null) {
                return new WorldScanCache(cacheFile, J8.mapOf(), J8.mapOf());
            }
            return new WorldScanCache(cacheFile, persisted.files(), persisted.packs());
        } catch (IOException | RuntimeException exception) {
            // A crash mid-write or hand-edited file must cost a cold scan, not
            // a failed sync.
            LOGGER.warn("SharedWorld Retro scan cache at {} was unreadable; starting cold", cacheFile, exception);
            return new WorldScanCache(cacheFile, J8.mapOf(), J8.mapOf());
        }
    }

    /** Best effort: a cache that cannot be written only costs the next scan. */
    public void save() {
        if (isDisabled()) {
            return;
        }
        try {
            if (this.cacheFile.getParent() != null) {
                Files.createDirectories(this.cacheFile.getParent());
            }
            Path tempFile = this.cacheFile.resolveSibling(this.cacheFile.getFileName() + ".tmp");
            try (Writer writer = Files.newBufferedWriter(tempFile, StandardCharsets.UTF_8)) {
                GSON.toJson(new PersistedCache(FORMAT_VERSION, J8.mapCopyOf(this.files), J8.mapCopyOf(this.packs)), writer);
            }
            try {
                Files.move(tempFile, this.cacheFile, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(tempFile, this.cacheFile, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(tempFile);
            }
        } catch (IOException | RuntimeException exception) {
            LOGGER.warn("SharedWorld Retro failed to persist the scan cache at {}", this.cacheFile, exception);
        }
    }

    /** Returns the cached content hash, or null when the entry is absent, stale, or racy. */
    public String cachedFileHash(String relativePath, long size, long mtimeMillis) {
        if (isDisabled()) {
            return null;
        }
        FileEntry entry = this.files.get(relativePath);
        if (entry == null || entry.size() != size || entry.mtimeMillis() != mtimeMillis) {
            return null;
        }
        if (!entry.verified() && entry.mtimeMillis() >= entry.recordedAtMillis() - RACY_MTIME_WINDOW_MS) {
            return null;
        }
        return entry.hash();
    }

    public void recordFileHash(String relativePath, long size, long mtimeMillis, String hash) {
        this.files.put(relativePath, new FileEntry(size, mtimeMillis, System.currentTimeMillis(), hash, false));
    }

    /**
     * Records a hash that was verified against the very bytes at this path
     * (a hash-checked download this client just moved into place). Such
     * entries skip the racy-mtime rule: nothing else can have written the
     * file in the same timestamp tick, so the next scan may trust them
     * immediately instead of re-hashing the whole freshly downloaded world.
     */
    public void recordVerifiedFileHash(String relativePath, long size, long mtimeMillis, String hash) {
        this.files.put(relativePath, new FileEntry(size, mtimeMillis, System.currentTimeMillis(), hash, true));
    }

    public String cachedPackHash(String packId, String fingerprint) {
        if (isDisabled()) {
            return null;
        }
        PackEntry entry = this.packs.get(packId);
        if (entry == null || !entry.fingerprint().equals(fingerprint)) {
            return null;
        }
        return entry.hash();
    }

    public void recordPackHash(String packId, String fingerprint, String hash) {
        this.packs.put(packId, new PackEntry(fingerprint, hash));
    }

    /** Drops entries for files and packs that no longer exist in the world. */
    public void retainOnly(Set<String> relativePaths, Set<String> packIds) {
        this.files.keySet().retainAll(relativePaths);
        this.packs.keySet().retainAll(packIds);
    }

    /**
     * Fingerprint of everything that determines a pack's bytes besides the
     * member contents themselves (the member hashes stand in for those). The
     * pack format version is included so a future format bump invalidates
     * every cached pack hash by construction; entries are sorted the same way
     * the pack builder sorts them, so callers need not pre-sort.
     */
    public static String packFingerprint(String packId, List<PreparedWorldFile> files) {
        return fingerprint(packId, files.stream()
                .map(file -> new FingerprintEntry(file.relativePath(), file.hash(), file.size(), file.contentType()))
                .collect(java.util.stream.Collectors.toList()));
    }

    /**
     * Same digest as {@link #packFingerprint}, computed from a downloaded
     * pack's manifest: lets a client that just applied a snapshot seed the
     * pack cache so its next scan describes the pack without rebuilding it.
     */
    public static String packFingerprintFromManifest(String packId, PackedManifestFileDto[] files) {
        return fingerprint(packId, java.util.Arrays.stream(files)
                .map(file -> new FingerprintEntry(file.path(), file.hash(), file.size(), file.contentType()))
                .collect(java.util.stream.Collectors.toList()));
    }

    private static String fingerprint(String packId, List<FingerprintEntry> entries) {
        MessageDigest digest = LocalWorldHasher.newSha256();
        digest.update(("sharedworld-pack-v" + SharedWorldPack.FORMAT_VERSION + "\n").getBytes(StandardCharsets.UTF_8));
        digest.update((packId + "\n").getBytes(StandardCharsets.UTF_8));
        for (FingerprintEntry entry : entries.stream().sorted(java.util.Comparator.comparing(FingerprintEntry::path)).collect(java.util.stream.Collectors.toList())) {
            String line = entry.path() + "|" + entry.hash() + "|" + entry.size() + "|" + entry.contentType() + "\n";
            digest.update(line.getBytes(StandardCharsets.UTF_8));
        }
        return J8.toHex(digest.digest());
    }

    private static final class FingerprintEntry {
        private final String path;
        private final String hash;
        private final long size;
        private final String contentType;

        public FingerprintEntry(String path, String hash, long size, String contentType) {
            this.path = path;
            this.hash = hash;
            this.size = size;
            this.contentType = contentType;
        }

        public String path() {
            return this.path;
        }

        public String hash() {
            return this.hash;
        }

        public long size() {
            return this.size;
        }

        public String contentType() {
            return this.contentType;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            FingerprintEntry other = (FingerprintEntry) o;
            return java.util.Objects.equals(this.path, other.path) && java.util.Objects.equals(this.hash, other.hash) && this.size == other.size && java.util.Objects.equals(this.contentType, other.contentType);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.path, this.hash, this.size, this.contentType);
        }

        @Override
        public String toString() {
            return "FingerprintEntry[" + "path=" + this.path + ", " + "hash=" + this.hash + ", " + "size=" + this.size + ", " + "contentType=" + this.contentType + "]";
        }

    
    }

    private static boolean isDisabled() {
        return Boolean.getBoolean(DISABLE_PROPERTY);
    }

    private static final class PersistedCache {
        private final int formatVersion;
        private final Map<String, FileEntry> files;
        private final Map<String, PackEntry> packs;

        public PersistedCache(int formatVersion, Map<String, FileEntry> files, Map<String, PackEntry> packs) {
            this.formatVersion = formatVersion;
            this.files = files;
            this.packs = packs;
        }

        public int formatVersion() {
            return this.formatVersion;
        }

        public Map<String, FileEntry> files() {
            return this.files;
        }

        public Map<String, PackEntry> packs() {
            return this.packs;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            PersistedCache other = (PersistedCache) o;
            return this.formatVersion == other.formatVersion && java.util.Objects.equals(this.files, other.files) && java.util.Objects.equals(this.packs, other.packs);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.formatVersion, this.files, this.packs);
        }

        @Override
        public String toString() {
            return "PersistedCache[" + "formatVersion=" + this.formatVersion + ", " + "files=" + this.files + ", " + "packs=" + this.packs + "]";
        }

    
    }

    private static final class FileEntry {
        private final long size;
        private final long mtimeMillis;
        private final long recordedAtMillis;
        private final String hash;
        private final boolean verified;

        public FileEntry(long size, long mtimeMillis, long recordedAtMillis, String hash, boolean verified) {
            this.size = size;
            this.mtimeMillis = mtimeMillis;
            this.recordedAtMillis = recordedAtMillis;
            this.hash = hash;
            this.verified = verified;
        }

        public long size() {
            return this.size;
        }

        public long mtimeMillis() {
            return this.mtimeMillis;
        }

        public long recordedAtMillis() {
            return this.recordedAtMillis;
        }

        public String hash() {
            return this.hash;
        }

        public boolean verified() {
            return this.verified;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            FileEntry other = (FileEntry) o;
            return this.size == other.size && this.mtimeMillis == other.mtimeMillis && this.recordedAtMillis == other.recordedAtMillis && java.util.Objects.equals(this.hash, other.hash) && this.verified == other.verified;
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.size, this.mtimeMillis, this.recordedAtMillis, this.hash, this.verified);
        }

        @Override
        public String toString() {
            return "FileEntry[" + "size=" + this.size + ", " + "mtimeMillis=" + this.mtimeMillis + ", " + "recordedAtMillis=" + this.recordedAtMillis + ", " + "hash=" + this.hash + ", " + "verified=" + this.verified + "]";
        }

    
    }

    private static final class PackEntry {
        private final String fingerprint;
        private final String hash;

        public PackEntry(String fingerprint, String hash) {
            this.fingerprint = fingerprint;
            this.hash = hash;
        }

        public String fingerprint() {
            return this.fingerprint;
        }

        public String hash() {
            return this.hash;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            PackEntry other = (PackEntry) o;
            return java.util.Objects.equals(this.fingerprint, other.fingerprint) && java.util.Objects.equals(this.hash, other.hash);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.fingerprint, this.hash);
        }

        @Override
        public String toString() {
            return "PackEntry[" + "fingerprint=" + this.fingerprint + ", " + "hash=" + this.hash + "]";
        }

    
    }
}
