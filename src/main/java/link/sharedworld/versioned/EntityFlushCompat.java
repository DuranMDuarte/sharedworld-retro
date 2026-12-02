package link.sharedworld.versioned;

import net.minecraft.world.WorldServer;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** 1.12.2 stores entities inside chunks, so WorldFlushCompat already covers them. */
public final class EntityFlushCompat {
    private EntityFlushCompat() {
    }

    public static void collectDrains(WorldServer level, List<CompletableFuture<?>> drainFutures, List<Runnable> serverThreadEntityDrains) {
    }
}
