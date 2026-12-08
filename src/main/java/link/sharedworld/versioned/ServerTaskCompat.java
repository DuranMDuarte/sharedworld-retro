package link.sharedworld.versioned;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.relauncher.Side;
import net.minecraft.server.MinecraftServer;

import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Supplier;

/**
 * MinecraftServer.addScheduledTask / submit equivalent for 1.7.10, whose server has no task queue.
 * Tasks are queued here and run on the server thread by {@link #drain()}, which SharedWorldForgeEvents
 * calls on every ServerTickEvent (and SharedWorldMod once more when the server is stopping).
 */
public final class ServerTaskCompat {
    private static final Queue<Runnable> TASKS = new ConcurrentLinkedQueue<Runnable>();

    private ServerTaskCompat() {
    }

    /** True when called from the (integrated or dedicated) server thread. */
    public static boolean isServerThread() {
        return FMLCommonHandler.instance().getEffectiveSide() == Side.SERVER;
    }

    /** Runs the task now when already on the server thread, otherwise on the next server tick. */
    public static void run(MinecraftServer server, Runnable task) {
        if (isServerThread()) {
            task.run();
        } else {
            TASKS.add(task);
        }
    }

    public static <T> CompletableFuture<T> submit(MinecraftServer server, final Supplier<T> task) {
        final CompletableFuture<T> future = new CompletableFuture<T>();
        Runnable run = new Runnable() {
            @Override
            public void run() {
                try {
                    future.complete(task.get());
                } catch (Throwable throwable) {
                    future.completeExceptionally(throwable);
                }
            }
        };
        run(server, run);
        return future;
    }

    /** Server thread only: runs every task queued so far. */
    public static void drain() {
        int budget = TASKS.size();
        while (budget-- > 0) {
            Runnable task = TASKS.poll();
            if (task == null) {
                return;
            }
            try {
                task.run();
            } catch (RuntimeException exception) {
                link.sharedworld.SharedWorldClient.LOGGER.warn("SharedWorld Retro server task failed", exception);
            }
        }
    }
}
