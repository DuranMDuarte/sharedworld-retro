package link.sharedworld.screen;

import link.sharedworld.SharedWorldClient;
import net.minecraft.client.Minecraft;

import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/** Runs a task on the SharedWorld IO pool and delivers the result on the Minecraft client thread. */
final class Async {
    private Async() {
    }

    static <T> void run(Supplier<T> task, final BiConsumer<T, Throwable> onClientThread) {
        CompletableFuture.supplyAsync(task, SharedWorldClient.ioExecutor()).whenComplete(new BiConsumer<T, Throwable>() {
            @Override
            public void accept(final T result, final Throwable error) {
                link.sharedworld.versioned.ClientCompat.runOnClientThread(new Runnable() {
                    @Override
                    public void run() {
                        onClientThread.accept(result, error);
                    }
                });
            }
        });
    }
}
