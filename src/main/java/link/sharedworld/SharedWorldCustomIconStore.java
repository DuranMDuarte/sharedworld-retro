package link.sharedworld;


import link.sharedworld.util.J8;import link.sharedworld.api.SharedWorldModels.SignedBlobUrlDto;
import link.sharedworld.api.SharedWorldModels.WorldSummaryDto;
import link.sharedworld.versioned.FileDialogCompat;
import net.minecraft.client.Minecraft;
import link.sharedworld.screen.FaviconTexture;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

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
        }
        return null;
    }

    public void uploadPreview(FaviconTexture texture, Path iconPath) {
        if (iconPath == null || !Files.isRegularFile(iconPath)) {
            texture.clear();
            return;
        }

        try (InputStream input = Files.newInputStream(iconPath)) {
            java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(input);
            if (image == null) {
                texture.clear();
                return;
            }
            texture.upload(image);
        } catch (IOException | IllegalArgumentException exception) {
            texture.clear();
        }
    }

    /**
     * Opens the PNG picker. {@code onChosen} runs on the client thread with the
     * validated icon and is skipped when the player cancels; validation failures go
     * to {@code onError}. The dialog may answer after this returns (26.3+).
     */
    public void chooseIcon(Consumer<SelectedIcon> onChosen, Consumer<Exception> onError) {
        FileDialogCompat.openImageFile("Choose Shared World Icon", selectedPath -> {
            if (selectedPath == null) {
                return;
            }
            try {
                Path path = normalizeIcon(java.nio.file.Paths.get(selectedPath));
                validateIcon(path);
                onChosen.accept(new SelectedIcon(path, link.sharedworld.sync.LocalWorldHasher.hashFile(path)));
            } catch (Exception exception) {
                onError.accept(exception);
            }
        });
    }

    /**
     * Turns any image the player picks (PNG, JPG, GIF, BMP; any size or aspect ratio) into a
     * 64x64 PNG: the image is centre-cropped to a square, then scaled down. Returns the new file.
     */
    public Path normalizeIcon(Path source) throws IOException {
        if (source == null || !Files.isRegularFile(source)) {
            throw new IOException("Custom icon file was not found.");
        }
        java.awt.image.BufferedImage image;
        try (InputStream input = Files.newInputStream(source)) {
            image = javax.imageio.ImageIO.read(input);
        } catch (IllegalArgumentException exception) {
            image = null;
        }
        if (image == null) {
            throw new IOException("Custom icon must be a valid image (PNG, JPG, GIF or BMP).");
        }
        int side = Math.min(image.getWidth(), image.getHeight());
        java.awt.image.BufferedImage current = image.getSubimage(
                (image.getWidth() - side) / 2, (image.getHeight() - side) / 2, side, side);
        int size = side;
        // Halve repeatedly while far above 64 so the result stays sharp instead of aliased.
        while (size / 2 >= 64) {
            size /= 2;
            current = scaleSquare(current, size, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        }
        current = scaleSquare(current, 64, java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);

        Path dir = Minecraft.getMinecraft().gameDir.toPath().resolve("sharedworld").resolve("selected-icons");
        Files.createDirectories(dir);
        Path temp = dir.resolve("pending.tmp");
        try (java.io.OutputStream output = Files.newOutputStream(temp)) {
            javax.imageio.ImageIO.write(current, "png", output);
        }
        Path result = dir.resolve("selected-" + link.sharedworld.sync.LocalWorldHasher.hashFile(temp) + ".png");
        Files.move(temp, result, StandardCopyOption.REPLACE_EXISTING);
        return result;
    }

    private static java.awt.image.BufferedImage scaleSquare(java.awt.image.BufferedImage source, int size, Object interpolation) {
        java.awt.image.BufferedImage out = new java.awt.image.BufferedImage(size, size, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = out.createGraphics();
        try {
            g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, interpolation);
            g.setRenderingHint(java.awt.RenderingHints.KEY_RENDERING, java.awt.RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(source, 0, 0, size, size, null);
        } finally {
            g.dispose();
        }
        return out;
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
        return Minecraft.getMinecraft().gameDir.toPath()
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
            return;
        }
        this.inFlightDownloads.computeIfAbsent(storageKey, ignoredKey -> CompletableFuture.supplyAsync(() -> {
            try {
                Files.createDirectories(cached.getParent());
                Path temp = cached.resolveSibling(cached.getFileName() + ".tmp");
                SharedWorldClient.apiClient().downloadRawBlobToFile(signedUrl, temp);
                Files.move(temp, cached, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                this.failedDownloadsAtMs.remove(storageKey);
                return cached;
            } catch (Exception exception) {
                this.failedDownloadsAtMs.put(storageKey, System.currentTimeMillis());
                SharedWorldClient.LOGGER.warn("Failed to cache Shared World custom icon {}", storageKey, exception);
                return null;
            }
        }, SharedWorldClient.ioExecutor()).whenComplete((ignoredResult, error) -> this.inFlightDownloads.remove(storageKey)));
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
