package link.sharedworld.versioned;

import net.minecraft.server.MinecraftServer;

import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/** MinecraftServer.submit(Supplier) equivalent for 1.12.2 (only addScheduledTask exists there). */
public final class ServerTaskCompat {
    private ServerTaskCompat() {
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
        if (server.isCallingFromMinecraftThread()) {
            run.run();
        } else {
            server.addScheduledTask(run);
        }
        return future;
    }
}
