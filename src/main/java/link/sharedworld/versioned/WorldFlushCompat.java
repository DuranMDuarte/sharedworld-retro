package link.sharedworld.versioned;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.MinecraftException;
import net.minecraft.world.WorldServer;

import java.util.concurrent.CompletableFuture;

/**
 * Snapshot flush window for 1.7.10: re-enable level saving, force-save, wait for the IO thread.
 * WorldServer.levelSaving is true while saving is DISABLED (what 1.8+ renamed disableLevelSaving).
 */
public final class WorldFlushCompat {
    private WorldFlushCompat() {
    }

    /** Must be called on the server thread. Saves chunks, then waits for ThreadedFileIOBase to drain. */
    public static CompletableFuture<?> synchronizeChunks(WorldServer level) {
        CompletableFuture<Void> done = new CompletableFuture<Void>();
        try {
            boolean previous = level.levelSaving;
            level.levelSaving = false;
            try {
                level.saveAllChunks(true, null);
            } finally {
                level.levelSaving = previous;
            }
            net.minecraft.world.storage.ThreadedFileIOBase.threadedIOInstance.waitForFinish();
            done.complete(null);
        } catch (MinecraftException | InterruptedException | RuntimeException exception) {
            done.completeExceptionally(exception);
        }
        return done;
    }

    public static boolean isAutoSave(MinecraftServer server) {
        WorldServer overworld = server.worldServers == null ? null : server.worldServers[0];
        return overworld == null || !overworld.levelSaving;
    }

    public static void setAutoSave(MinecraftServer server, boolean enabled) {
        if (server.worldServers == null) {
            return;
        }
        for (WorldServer world : server.worldServers) {
            if (world != null) {
                world.levelSaving = !enabled;
            }
        }
    }
}
