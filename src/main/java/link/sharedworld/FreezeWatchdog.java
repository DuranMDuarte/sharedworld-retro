package link.sharedworld;

import java.util.Map;

/**
 * Diagnostic: armed when a world is being closed. If the client thread does not tick again within
 * a few seconds, every thread's stack is written to the log so a freeze (deadlock) can be pinpointed.
 */
public final class FreezeWatchdog {
    private static volatile long armedAt;
    private static volatile boolean running;

    private FreezeWatchdog() {
    }

    public static synchronized void arm(final String reason) {
        armedAt = System.currentTimeMillis();
        if (running) {
            return;
        }
        running = true;
        Thread thread = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    while (armedAt != 0L) {
                        Thread.sleep(500L);
                        long started = armedAt;
                        if (started != 0L && System.currentTimeMillis() - started > 8000L) {
                            dump(reason);
                            armedAt = 0L;
                        }
                    }
                } catch (InterruptedException ignored) {
                } finally {
                    running = false;
                }
            }
        }, "sharedworld-freeze-watchdog");
        thread.setDaemon(true);
        thread.start();
    }

    /** Called from the client tick: the client thread is alive again. */
    public static void disarm() {
        armedAt = 0L;
    }

    private static void dump(String reason) {
        StringBuilder out = new StringBuilder("SharedWorld freeze watchdog: client did not tick for 8s after ")
                .append(reason).append(". Thread dump:\n");
        for (Map.Entry<Thread, StackTraceElement[]> entry : Thread.getAllStackTraces().entrySet()) {
            out.append("\"").append(entry.getKey().getName()).append("\" state=").append(entry.getKey().getState()).append('\n');
            for (StackTraceElement element : entry.getValue()) {
                out.append("    at ").append(element).append('\n');
            }
        }
        SharedWorldClient.LOGGER.warn(out.toString());
    }
}
