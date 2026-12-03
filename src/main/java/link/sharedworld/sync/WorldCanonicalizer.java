package link.sharedworld.sync;

import link.sharedworld.versioned.NbtCompat;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.CompressedStreamTools;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Stream;

public final class WorldCanonicalizer {
    private static final String CONTENT_TYPE = "application/octet-stream";
    private static final int MAX_HASHING_THREADS = 8;

    /**
     * Minecraft 26.x owner marker in level.dat (Data.singleplayer_uuid). Modern versions store
     * per-player data in players/data/&lt;uuid&gt;.dat and this key tells the integrated server which
     * player file its owner should load; the canonical snapshot must be owner-neutral or the next
     * host inherits the previous host's inventory.
     */
    public static final String MODERN_OWNER_UUID_KEY = "singleplayer_uuid";

    private WorldCanonicalizer() {
    }

    public static List<PreparedWorldFile> scanCanonical(Path worldDirectory, String hostPlayerUuid) throws IOException, InterruptedException {
        return scanCanonical(worldDirectory, hostPlayerUuid, null);
    }

    public static List<PreparedWorldFile> scanCanonical(Path worldDirectory, String hostPlayerUuid, WorldScanCache cache) throws IOException, InterruptedException {
        List<PreparedWorldFile> files = new ArrayList<>();
        String hostPlayerRelativePath = "playerdata/" + hostPlayerUuid + ".dat";
        byte[] extractedHostPlayer = null;
        boolean hostPlayerSeen = false;
        Set<String> seenPaths = new HashSet<>();
        List<PendingHash> pendingHashes = new ArrayList<>();

        try (Stream<Path> stream = Files.walk(worldDirectory)) {
            for (Path path : stream.filter(Files::isRegularFile)
                    .filter(path -> !LocalOnlyPaths.isLocalOnly(worldDirectory, path))
                    .sorted(Comparator.naturalOrder())
                    .collect(java.util.stream.Collectors.toList())) {
                String relativePath = worldDirectory.relativize(path).toString().replace('\\', '/');
                seenPaths.add(relativePath);

                if ("level.dat".equals(relativePath)) {
                    CanonicalLevelResult result = canonicalizeLevelDat(path);
                    extractedHostPlayer = result.hostPlayerBytes();
                    files.add(prepareOverride(path, relativePath, result.levelBytes()));
                    continue;
                }

                if (relativePath.equals(hostPlayerRelativePath) && extractedHostPlayer != null) {
                    hostPlayerSeen = true;
                    files.add(prepareOverride(path, relativePath, extractedHostPlayer));
                    continue;
                }

                BasicFileAttributes attributes = Files.readAttributes(path, BasicFileAttributes.class);
                long size = attributes.size();
                long mtimeMillis = attributes.lastModifiedTime().toMillis();
                String cachedHash = cache == null ? null : cache.cachedFileHash(relativePath, size, mtimeMillis);
                if (cachedHash != null) {
                    files.add(preparePassthrough(path, relativePath, cachedHash, size));
                    continue;
                }
                pendingHashes.add(new PendingHash(files.size(), path, relativePath, size, mtimeMillis));
                files.add(null);
            }
        }

        hashPendingFiles(files, pendingHashes, cache);

        if (extractedHostPlayer != null && !hostPlayerSeen && !seenPaths.contains(hostPlayerRelativePath)) {
            files.add(prepareOverride(null, hostPlayerRelativePath, extractedHostPlayer));
        }

        return files;
    }

    /**
     * Hashes every cache miss, on a bounded pool when there are several: a cold
     * scan (first create, fresh download) is CPU-bound on SHA-256 and
     * parallelizes cleanly. Results are set into the pre-reserved slots from
     * this thread so the list itself is never touched concurrently.
     */
    private static void hashPendingFiles(List<PreparedWorldFile> files, List<PendingHash> pendingHashes, WorldScanCache cache) throws IOException, InterruptedException {
        if (pendingHashes.isEmpty()) {
            return;
        }
        if (pendingHashes.size() == 1) {
            PendingHash pending = pendingHashes.get(0);
            files.set(pending.slot(), hashPendingFile(pending, cache));
            return;
        }

        int threads = Math.min(pendingHashes.size(), Math.min(Runtime.getRuntime().availableProcessors(), MAX_HASHING_THREADS));
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        try {
            List<Future<PreparedWorldFile>> futures = new ArrayList<>(pendingHashes.size());
            for (PendingHash pending : pendingHashes) {
                futures.add(executor.submit(() -> hashPendingFile(pending, cache)));
            }
            for (int i = 0; i < futures.size(); i++) {
                try {
                    files.set(pendingHashes.get(i).slot(), futures.get(i).get());
                } catch (ExecutionException exception) {
                    Throwable cause = exception.getCause();
                    if (cause instanceof IOException) {
                        IOException ioException = (IOException) cause;
                        throw ioException;
                    }
                    if (cause instanceof RuntimeException) {
                        RuntimeException runtimeException = (RuntimeException) cause;
                        throw runtimeException;
                    }
                    if (cause instanceof Error) {
                        Error error = (Error) cause;
                        throw error;
                    }
                    throw new IOException("SharedWorld failed to hash a world file.", cause);
                }
            }
        } finally {
            executor.shutdownNow();
        }
    }

    private static PreparedWorldFile hashPendingFile(PendingHash pending, WorldScanCache cache) throws IOException {
        String hash = LocalWorldHasher.hashFile(pending.path());
        if (cache != null) {
            cache.recordFileHash(pending.relativePath(), pending.size(), pending.mtimeMillis(), hash);
        }
        return preparePassthrough(pending.path(), pending.relativePath(), hash, pending.size());
    }

    public static void materializeHostPlayer(Path worldDirectory, String hostPlayerUuid) throws IOException {
        Path levelDat = worldDirectory.resolve("level.dat");
        if (!Files.exists(levelDat)) {
            return;
        }
        Path playerDataPath = worldDirectory.resolve("playerdata").resolve(hostPlayerUuid + ".dat");
        boolean materializePlayer = Files.exists(playerDataPath);

        NBTTagCompound levelTag = NbtCompat.readCompressed(levelDat);
        NBTTagCompound dataTag = (NBTTagCompound) NbtCompat.getCompoundOrEmpty(levelTag, "Data").copy();
        boolean changed = dataTag.hasKey(MODERN_OWNER_UUID_KEY);
        dataTag.removeTag(MODERN_OWNER_UUID_KEY);
        if (materializePlayer) {
            NBTTagCompound playerTag = NbtCompat.readCompressed(playerDataPath);
            dataTag.setTag("Player", playerTag.copy());
            changed = true;
        }
        if (!changed) {
            return;
        }

        levelTag.setTag("Data", dataTag);
        NbtCompat.writeCompressed(levelTag, levelDat);
        if (materializePlayer) {
            Files.deleteIfExists(playerDataPath);
        }
    }

    private static CanonicalLevelResult canonicalizeLevelDat(Path levelDat) throws IOException {
        NBTTagCompound levelTag = NbtCompat.readCompressed(levelDat);
        NBTTagCompound canonicalLevel = (NBTTagCompound) levelTag.copy();
        NBTTagCompound dataTag = (NBTTagCompound) NbtCompat.getCompoundOrEmpty(canonicalLevel, "Data").copy();
        byte[] hostPlayerBytes = null;

        if (dataTag.hasKey("Player")) {
            NBTTagCompound playerTag = (NBTTagCompound) NbtCompat.getCompoundOrEmpty(dataTag, "Player").copy();
            dataTag.removeTag("Player");
            hostPlayerBytes = writeCompressed(playerTag);
        }
        dataTag.removeTag(MODERN_OWNER_UUID_KEY);

        canonicalLevel.setTag("Data", dataTag);
        return new CanonicalLevelResult(writeCompressed(canonicalLevel), hostPlayerBytes);
    }

    // compressedSize is reported as the raw size everywhere: the field is
    // retained for wire shape only, unread since per-file whole-gzip transfers
    // were retired (the backend always answers uploads: [] / downloads: []).
    private static PreparedWorldFile preparePassthrough(Path sourcePath, String relativePath, String hash, long size) {
        return new PreparedWorldFile(
                sourcePath,
                relativePath,
                hash,
                size,
                size,
                CONTENT_TYPE,
                SyncPathRules.isTerrainRegionFile(relativePath),
                null
        );
    }

    private static PreparedWorldFile prepareOverride(Path sourcePath, String relativePath, byte[] bytes) {
        return new PreparedWorldFile(
                sourcePath,
                relativePath,
                LocalWorldHasher.hashBytes(bytes),
                bytes.length,
                bytes.length,
                CONTENT_TYPE,
                false,
                bytes
        );
    }

    private static byte[] writeCompressed(NBTTagCompound tag) throws IOException {
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            CompressedStreamTools.writeCompressed(tag, output);
            return output.toByteArray();
        }
    }

    /** Filename-only local files, shared with the vanilla-save import and export copies; see {@link LocalOnlyPaths}. */
    public static boolean isLocalOnlyFileName(String fileName) {
        return LocalOnlyPaths.isLocalOnlyFileName(fileName);
    }

    private static final class CanonicalLevelResult {
        private final byte[] levelBytes;
        private final byte[] hostPlayerBytes;

        public CanonicalLevelResult(byte[] levelBytes, byte[] hostPlayerBytes) {
            this.levelBytes = levelBytes;
            this.hostPlayerBytes = hostPlayerBytes;
        }

        public byte[] levelBytes() {
            return this.levelBytes;
        }

        public byte[] hostPlayerBytes() {
            return this.hostPlayerBytes;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            CanonicalLevelResult other = (CanonicalLevelResult) o;
            return java.util.Objects.equals(this.levelBytes, other.levelBytes) && java.util.Objects.equals(this.hostPlayerBytes, other.hostPlayerBytes);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.levelBytes, this.hostPlayerBytes);
        }

        @Override
        public String toString() {
            return "CanonicalLevelResult[" + "levelBytes=" + this.levelBytes + ", " + "hostPlayerBytes=" + this.hostPlayerBytes + "]";
        }

    
    }

    private static final class PendingHash {
        private final int slot;
        private final Path path;
        private final String relativePath;
        private final long size;
        private final long mtimeMillis;

        public PendingHash(int slot, Path path, String relativePath, long size, long mtimeMillis) {
            this.slot = slot;
            this.path = path;
            this.relativePath = relativePath;
            this.size = size;
            this.mtimeMillis = mtimeMillis;
        }

        public int slot() {
            return this.slot;
        }

        public Path path() {
            return this.path;
        }

        public String relativePath() {
            return this.relativePath;
        }

        public long size() {
            return this.size;
        }

        public long mtimeMillis() {
            return this.mtimeMillis;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            PendingHash other = (PendingHash) o;
            return this.slot == other.slot && java.util.Objects.equals(this.path, other.path) && java.util.Objects.equals(this.relativePath, other.relativePath) && this.size == other.size && this.mtimeMillis == other.mtimeMillis;
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.slot, this.path, this.relativePath, this.size, this.mtimeMillis);
        }

        @Override
        public String toString() {
            return "PendingHash[" + "slot=" + this.slot + ", " + "path=" + this.path + ", " + "relativePath=" + this.relativePath + ", " + "size=" + this.size + ", " + "mtimeMillis=" + this.mtimeMillis + "]";
        }

    
    }
}
