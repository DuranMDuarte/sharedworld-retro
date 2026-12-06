package link.sharedworld.versioned;

import javax.swing.JFileChooser;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.io.File;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/** Swing dialogs (LWJGL 2 has no native dialogs). The callback runs on the client thread; null = cancelled. */
public final class FileDialogCompat {
    private static final AtomicBoolean OPEN = new AtomicBoolean();

    private FileDialogCompat() {
    }

    public static void openImageFile(String title, Consumer<String> onPicked) {
        open(title, null, false, onPicked);
    }

    public static void openFolder(String title, String defaultPath, Consumer<String> onPicked) {
        open(title, defaultPath, true, onPicked);
    }

    private static void open(final String title, final String defaultPath, final boolean folder, final Consumer<String> callback) {
        if (!OPEN.compareAndSet(false, true)) {
            return;
        }
        Thread thread = new Thread(new Runnable() {
            @Override
            public void run() {
                String result = null;
                try {
                    final String[] holder = new String[1];
                    SwingUtilities.invokeAndWait(new Runnable() {
                        @Override
                        public void run() {
                            JFileChooser chooser = new JFileChooser(defaultPath == null ? null : new File(defaultPath));
                            chooser.setDialogTitle(title);
                            if (folder) {
                                chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
                            } else {
                                chooser.setFileFilter(new FileNameExtensionFilter("Images (png, jpg, gif, bmp)", "png", "jpg", "jpeg", "gif", "bmp"));
                            }
                            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                                holder[0] = chooser.getSelectedFile().getAbsolutePath();
                            }
                        }
                    });
                    result = holder[0];
                } catch (Exception ignored) {
                    result = null;
                } finally {
                    OPEN.set(false);
                }
                final String picked = result;
                net.minecraft.client.Minecraft.getMinecraft().addScheduledTask(new Runnable() {
                    @Override
                    public void run() {
                        callback.accept(picked);
                    }
                });
            }
        }, "sharedworld-file-dialog");
        thread.setDaemon(true);
        thread.start();
    }
}
