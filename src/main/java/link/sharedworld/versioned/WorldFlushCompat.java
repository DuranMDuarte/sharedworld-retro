package link.sharedworld.versioned;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;
import net.minecraft.world.MinecraftException;

import java.util.concurrent.CompletableFuture;

/** Snapshot flush window for 1.12.2: disable level saving, force-save, wait for the IO thread. */
public final class WorldFlushCompat {
    private WorldFlushCompat() {
    }

    /** Must be called on the server thread. Saves chunks, then waits for ThreadedFileIOBase to drain. */
    public static CompletableFuture<?> synchronizeChunks(WorldServer level) {
        CompletableFuture<Void> done = new CompletableFuture<Void>();
        try {
            boolean previous = level.disableLevelSaving;
            level.disableLevelSaving = false;
            try {
                level.saveAllChunks(true, null);
            } finally {
                level.disableLevelSaving = previous;
            }
            net.minecraft.world.storage.ThreadedFileIOBase.getThreadedIOInstance().waitForFinish();
            done.complete(null);
        } catch (MinecraftException | InterruptedException | RuntimeException exception) {
            done.completeExceptionally(exception);
        }
        return done;
    }

    public static boolean isAutoSave(MinecraftServer server) {
        WorldServer overworld = server.getWorld(0);
        return overworld == null || !overworld.disableLevelSaving;
    }

    public static void setAutoSave(MinecraftServer server, boolean enabled) {
        for (WorldServer world : server.worlds) {
            if (world != null) {
                world.disableLevelSaving = !enabled;
            }
        }
    }
}
