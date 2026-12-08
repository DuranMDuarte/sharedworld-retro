package link.sharedworld.versioned;

import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.Dialog;
import java.io.File;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Swing dialogs (LWJGL 2 has no native dialogs). The callback runs on the client thread; null = cancelled.
 *
 * <p>The chooser runs inside its own modal {@link JDialog} with an always-on-top owner: a bare
 * {@code showOpenDialog(null)} could end up behind the fullscreen game window (and its modal loop then
 * looked like "the picker only opens once"). The {@code OPEN} guard is always cleared when the dialog
 * closes, so a later click can open it again.</p>
 */
public final class FileDialogCompat {
    private static final AtomicBoolean OPEN = new AtomicBoolean();
    /** Kept alive across calls: an ownerless dialog is unreliable on Windows. Created on the EDT. */
    private static JFrame owner;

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
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                String result = null;
                try {
                    JFrame frame = ownerFrame();
                    final JFileChooser chooser = new JFileChooser(defaultPath == null ? null : new File(defaultPath));
                    chooser.setDialogTitle(title);
                    chooser.setDialogType(JFileChooser.OPEN_DIALOG);
                    if (folder) {
                        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
                    } else {
                        chooser.setFileFilter(new FileNameExtensionFilter("Images (png, jpg, gif, bmp)", "png", "jpg", "jpeg", "gif", "bmp"));
                    }

                    final JDialog dialog = new JDialog(frame, title, Dialog.ModalityType.APPLICATION_MODAL);
                    final String[] holder = new String[1];
                    chooser.addActionListener(event -> {
                        if (JFileChooser.APPROVE_SELECTION.equals(event.getActionCommand())) {
                            File selected = chooser.getSelectedFile();
                            if (selected != null) {
                                holder[0] = selected.getAbsolutePath();
                            }
                        }
                        dialog.dispose();
                    });
                    dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
                    dialog.getContentPane().add(chooser);
                    dialog.pack();
                    dialog.setLocationRelativeTo(frame);
                    dialog.setAlwaysOnTop(true);
                    dialog.setVisible(true);
                    result = holder[0];
                } catch (Throwable ignored) {
                    result = null;
                } finally {
                    OPEN.set(false);
                }
                final String picked = result;
                ClientCompat.runOnClientThread(new Runnable() {
                    @Override
                    public void run() {
                        callback.accept(picked);
                    }
                });
            }
        });
    }

    /** Must be called on the EDT. */
    private static JFrame ownerFrame() {
        if (owner == null || !owner.isDisplayable()) {
            owner = new JFrame("SharedWorld");
            owner.setUndecorated(true);
            owner.setSize(1, 1);
            owner.setLocationRelativeTo(null);
        }
        return owner;
    }
}
