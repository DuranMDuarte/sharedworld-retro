package link.sharedworld.versioned;

import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.FileDialog;
import java.io.File;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Opens the system file picker (LWJGL 2 has no native dialogs). On Windows this is the normal
 * Windows Explorer "Open" dialog; elsewhere it falls back to a Swing chooser. The callback runs
 * on the client thread; null = cancelled.
 */
public final class FileDialogCompat {
    private static final String[] IMAGE_EXTENSIONS = {"png", "jpg", "jpeg", "gif", "bmp"};
    private static final AtomicBoolean OPEN = new AtomicBoolean();

    private FileDialogCompat() {
    }

    public static void openImageFile(final String title, final Consumer<String> onPicked) {
        if (!OPEN.compareAndSet(false, true)) {
            return;
        }
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                String result = null;
                JFrame owner = null;
                try {
                    // A tiny always-on-top owner keeps the dialog in front of the fullscreen game window.
                    owner = new JFrame("SharedWorld");
                    owner.setUndecorated(true);
                    owner.setSize(1, 1);
                    owner.setLocationRelativeTo(null);
                    owner.setAlwaysOnTop(true);
                    owner.setVisible(true);
                    result = isWindows() ? pickWithWindowsDialog(owner, title) : pickWithSwing(owner, title);
                } catch (Throwable ignored) {
                    result = null;
                } finally {
                    if (owner != null) {
                        owner.dispose();
                    }
                    OPEN.set(false);
                }
                final String picked = result;
                net.minecraft.client.Minecraft.getMinecraft().addScheduledTask(new Runnable() {
                    @Override
                    public void run() {
                        onPicked.accept(picked);
                    }
                });
            }
        });
    }

    private static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
    }

    /** java.awt.FileDialog is the native Windows Explorer dialog; the pattern in the name box filters the list. */
    private static String pickWithWindowsDialog(JFrame owner, String title) {
        FileDialog dialog = new FileDialog(owner, title, FileDialog.LOAD);
        dialog.setFile("*.png;*.jpg;*.jpeg;*.gif;*.bmp");
        dialog.setAlwaysOnTop(true);
        dialog.setVisible(true);
        String file = dialog.getFile();
        if (file == null || dialog.getDirectory() == null) {
            return null;
        }
        return new File(dialog.getDirectory(), file).getAbsolutePath();
    }

    private static String pickWithSwing(JFrame owner, String title) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle(title);
        chooser.setFileFilter(new FileNameExtensionFilter("Images (png, jpg, gif, bmp)", IMAGE_EXTENSIONS));
        if (chooser.showOpenDialog(owner) == JFileChooser.APPROVE_OPTION) {
            return chooser.getSelectedFile().getAbsolutePath();
        }
        return null;
    }
}
