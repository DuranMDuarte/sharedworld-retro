package link.sharedworld;


import link.sharedworld.api.SharedWorldApiClient.SharedWorldApiException;
import link.sharedworld.api.SharedWorldModels.SignedBlobUrlDto;
import link.sharedworld.util.J8;
import link.sharedworld.api.SharedWorldModels.WorldSummaryDto;
import link.sharedworld.versioned.FileDialogCompat;
import net.minecraft.client.Minecraft;
import link.sharedworld.screen.FaviconTexture;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import javax.imageio.ImageIO;

public final class SharedWorldCustomIconStore {
    /**
     * The world list polls {@link #resolveCachedIcon} every frame, so a
     * download that keeps failing must be remembered: without a cool-down a
     * broken icon turns into an infinite request-per-frame retry loop
     * against the backend.
     */
    private static final long FAILED_DOWNLOAD_RETRY_MS = 60_000L;

    private final Map<String, CompletableFuture<Path>> inFlightDownloads = new ConcurrentHashMap<>();
    private final Map<String, Long> failedDownloadsAtMs = new ConcurrentHashMap<>();
    /**
     * URL that was rejected as expired (401/403/410/400). A refreshed signed URL
     * bypasses the cool-down, while network/server failures keep waiting even when
     * the backend hands out a new URL on every list refresh.
     */
    private final Map<String, String> rejectedDownloadUrls = new ConcurrentHashMap<>();
    private final java.util.Set<String> missingUrlWarned =
            java.util.Collections.newSetFromMap(new ConcurrentHashMap<String, Boolean>());
    /** First download attempt per icon is logged, so a silent list shows whether one happened. */
    private final java.util.Set<String> downloadAttemptLogged =
            java.util.Collections.newSetFromMap(new ConcurrentHashMap<String, Boolean>());

    public Path resolveCachedIcon(WorldSummaryDto world) {
        return resolveCachedIcon(world.customIconStorageKey(), world.customIconDownload());
    }

    /** The cached icon file for storageKey, or null (kicking off a download when a URL is known). */
    public Path resolveCachedIcon(String storageKey, SignedBlobUrlDto download) {
        if (storageKey == null || J8.isBlank(storageKey)) {
            return null;
        }
        Path cached = this.cachedIconPath(storageKey);
        if (Files.isRegularFile(cached)) {
            return cached;
        }
        if (download != null) {
            this.downloadIfNeeded(storageKey, download, cached);
        } else if (this.missingUrlWarned.add(storageKey)) {
            // Every poll would spam this, so warn once per icon. A missing URL on a
            // world that has an icon key means the backend response lacked
            // customIconDownload, which is why the row can only show the placeholder.
            SharedWorldClient.LOGGER.warn(
                    "Shared World icon {} is not cached and the backend returned no download URL", storageKey);
        }
        return null;
    }

    public void uploadPreview(FaviconTexture texture, Path iconPath) {
        if (iconPath == null || !Files.isRegularFile(iconPath)) {
            texture.clear();
            return;
        }

        try (InputStream input = Files.newInputStream(iconPath)) {
            BufferedImage image = ImageIO.read(input);
            if (image == null) {
                texture.clear();
                discardBrokenCachedIcon(iconPath);
                return;
            }
            texture.upload(image);
        } catch (IOException | IllegalArgumentException exception) {
            texture.clear();
            discardBrokenCachedIcon(iconPath);
        }
    }

    /**
     * A cached icon that cannot be decoded (truncated download, an HTML error page
     * saved as the blob) must not stay on disk: resolveCachedIcon would keep
     * returning it and the row would show the placeholder forever.
     */
    private static void discardBrokenCachedIcon(Path iconPath) {
        if (iconPath == null || !isCachedIconFile(iconPath)) {
            return;
        }
        SharedWorldClient.LOGGER.warn("Discarding unreadable Shared World icon cache file {}", iconPath);
        try {
            Files.deleteIfExists(iconPath);
        } catch (IOException ignored) {
            // Best effort: a locked file is retried on the next download.
        }
    }

    private static boolean isCachedIconFile(Path path) {
        try {
            Path iconsDir = Minecraft.getMinecraft().mcDataDir.toPath()
                    .resolve("sharedworld")
                    .resolve("icons")
                    .toAbsolutePath()
                    .normalize();
            return path.toAbsolutePath().normalize().startsWith(iconsDir);
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    /**
     * Opens the PNG picker. {@code onChosen} runs on the client thread with the
     * validated icon and is skipped when the player cancels; validation failures go
     * to {@code onError}. The dialog may answer after this returns (26.3+).
     */
    public void chooseIcon(Consumer<SelectedIcon> onChosen, Consumer<Exception> onError) {
        FileDialogCompat.openPngFile("Choose Shared World Icon", selectedPath -> {
            if (selectedPath == null) {
                return;
            }
            try {
                Path path = java.nio.file.Paths.get(selectedPath);
                validateIcon(path);
                onChosen.accept(new SelectedIcon(path, link.sharedworld.sync.LocalWorldHasher.hashFile(path)));
            } catch (Exception exception) {
                onError.accept(exception);
            }
        });
    }

    public void validateIcon(Path path) throws IOException {
        if (path == null || !Files.isRegularFile(path)) {
            throw new IOException("Custom icon file was not found.");
        }
        if (!path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png")) {
            throw new IOException("Custom icon must be a PNG file.");
        }

        try (InputStream input = Files.newInputStream(path)) {
            java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(input);
            if (image == null) {
                throw new IOException("Custom icon must be a valid PNG image.");
            }
            if (image.getWidth() != 64 || image.getHeight() != 64) {
                throw new IOException("Custom icon must be exactly 64x64 pixels.");
            }
        } catch (IllegalArgumentException exception) {
            throw new IOException("Custom icon must be a valid PNG image.", exception);
        }
    }

    public Path cachedIconPath(String storageKey) {
        String safeName = storageKey.replaceAll("[^a-zA-Z0-9._-]", "_");
        return Minecraft.getMinecraft().mcDataDir.toPath()
                .resolve("sharedworld")
                .resolve("icons")
                .resolve(safeName);
    }

    public String encodePngBase64(Path path) throws IOException {
        validateIcon(path);
        return Base64.getEncoder().encodeToString(Files.readAllBytes(path));
    }

    private void downloadIfNeeded(String storageKey, SignedBlobUrlDto signedUrl, Path cached) {
        Long failedAt = this.failedDownloadsAtMs.get(storageKey);
        if (failedAt != null && System.currentTimeMillis() - failedAt < FAILED_DOWNLOAD_RETRY_MS) {
            String rejectedUrl = this.rejectedDownloadUrls.get(storageKey);
            if (rejectedUrl == null || Objects.equals(rejectedUrl, signedUrl.url())) {
                return;
            }
            // The previous failure was an expired/rejected signature and the backend
            // has issued a new URL: retry immediately instead of waiting out the cool-down.
        }
        this.inFlightDownloads.computeIfAbsent(storageKey, ignoredKey -> CompletableFuture.supplyAsync(() -> {
            Path temp = cached.resolveSibling(cached.getFileName() + ".tmp");
            if (this.downloadAttemptLogged.add(storageKey)) {
                SharedWorldClient.LOGGER.info(
                        "Downloading Shared World icon {} from {}", storageKey, safeHost(signedUrl.url()));
            }
            try {
                Files.createDirectories(cached.getParent());
                SharedWorldClient.apiClient().downloadRawBlobToFile(signedUrl, temp);
                // Never cache something ImageIO cannot read: the world list would then
                // show the placeholder forever because the "cached" file exists.
                try (InputStream input = Files.newInputStream(temp)) {
                    if (ImageIO.read(input) == null) {
                        throw new IOException("Icon download was not a readable image");
                    }
                }
                Files.move(temp, cached, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                this.failedDownloadsAtMs.remove(storageKey);
                this.rejectedDownloadUrls.remove(storageKey);
                SharedWorldClient.LOGGER.info(
                        "Cached Shared World icon {} ({} bytes)", storageKey, Files.size(cached));
                return cached;
            } catch (Exception exception) {
                this.failedDownloadsAtMs.put(storageKey, System.currentTimeMillis());
                if (isRejectedSignedUrl(exception)) {
                    this.rejectedDownloadUrls.put(storageKey, signedUrl.url());
                } else {
                    this.rejectedDownloadUrls.remove(storageKey);
                }
                try {
                    Files.deleteIfExists(temp);
                } catch (IOException ignored) {
                    // Keep the resumable .swpart next to it for the next attempt.
                }
                SharedWorldClient.LOGGER.warn(
                        "Failed to cache Shared World custom icon {} from {}",
                        storageKey,
                        safeHost(signedUrl.url()),
                        exception);
                return null;
            }
        }, SharedWorldClient.ioExecutor()).whenComplete((ignoredResult, error) -> this.inFlightDownloads.remove(storageKey)));
    }

    /** True when the blob store refused the signature itself (expired or re-signed). */
    private static boolean isRejectedSignedUrl(Throwable error) {
        for (Throwable current = error; current != null; current = current.getCause()) {
            if (current instanceof SharedWorldApiException) {
                int status = ((SharedWorldApiException) current).status();
                return status == 400 || status == 401 || status == 403 || status == 410;
            }
        }
        return false;
    }

    /** Host only: signed URLs carry credentials in the query string, so never log them whole. */
    private static String safeHost(String url) {
        try {
            String host = URI.create(url).getHost();
            return host == null ? "unknown-host" : host;
        } catch (RuntimeException ignored) {
            return "unknown-host";
        }
    }

    public static final class SelectedIcon {
        private final Path path;
        private final String hash;

        public SelectedIcon(Path path, String hash) {
            this.path = path;
            this.hash = hash;
        }

        public Path path() {
            return this.path;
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
            SelectedIcon other = (SelectedIcon) o;
            return java.util.Objects.equals(this.path, other.path) && java.util.Objects.equals(this.hash, other.hash);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.path, this.hash);
        }

        @Override
        public String toString() {
            return "SelectedIcon[" + "path=" + this.path + ", " + "hash=" + this.hash + "]";
        }

    
    }
}
