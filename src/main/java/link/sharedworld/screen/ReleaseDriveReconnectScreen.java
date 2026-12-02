package link.sharedworld.screen;

import link.sharedworld.SharedWorldClient;
import link.sharedworld.SharedWorldClientLifecycleRouter;
import link.sharedworld.SharedWorldText;
import link.sharedworld.text.Component;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/**
 * The quit-time upload failed because the Google Drive grant is dead. The router parks navigation
 * here, so the OAuth reconnect runs on this screen and a successful reconnect retries the upload.
 */
public final class ReleaseDriveReconnectScreen extends BaseScreen {
    private static final long POLL_MS = 2_000L;
    private static final int POLL_LIMIT = 150;

    private final GuiScreen parent;
    private final Component title;
    private final Component body;
    private final SharedWorldStatusBanner banner = new SharedWorldStatusBanner();
    private volatile boolean inFlight;
    private volatile int generation;
    private GuiButton reconnectButton;
    private GuiButton retryButton;
    private GuiButton leaveButton;

    public ReleaseDriveReconnectScreen(GuiScreen parent, Component title, Component body) {
        this.parent = parent;
        this.title = title;
        this.body = body;
    }

    @Override
    protected void build() {
        this.leaveButton = this.addCentered(this.height - 80, SharedWorldText.string("screen.sharedworld.release_keep_changes_and_leave"), new Runnable() {
            @Override
            public void run() {
                SharedWorldClientLifecycleRouter.abandonParkedRelease(SharedWorldClient.releaseCoordinator(), parent);
            }
        });
        this.reconnectButton = this.addCentered(this.height - 54, SharedWorldText.string("screen.sharedworld.account_reconnect"), new Runnable() {
            @Override
            public void run() {
                reconnect();
            }
        });
        this.retryButton = this.addCentered(this.height - 28, SharedWorldText.string("screen.sharedworld.retry_finalization"), new Runnable() {
            @Override
            public void run() {
                retry();
            }
        });
        this.refreshButtons();
    }

    private void refreshButtons() {
        boolean enabled = !this.inFlight;
        if (this.reconnectButton != null) {
            this.reconnectButton.enabled = enabled;
            this.retryButton.enabled = enabled;
            this.leaveButton.enabled = enabled;
        }
    }

    private void reconnect() {
        if (this.inFlight) {
            return;
        }
        this.inFlight = true;
        final int myGeneration = ++this.generation;
        this.banner.set(SharedWorldStatusBanner.Kind.INFO, Component.translatable("screen.sharedworld.account_reconnect_waiting"));
        this.refreshButtons();
        SharedWorldClient.ioExecutor().execute(new Runnable() {
            @Override
            public void run() {
                try {
                    link.sharedworld.api.SharedWorldModels.StorageLinkSessionDto session = SharedWorldClient.apiClient().createStorageLink(true);
                    final String url = session.authUrl();
                    net.minecraft.client.Minecraft.getMinecraft().addScheduledTask(new Runnable() {
                        @Override
                        public void run() {
                            net.minecraft.client.gui.GuiScreen.setClipboardString(url);
                        }
                    });
                    link.sharedworld.util.BrowserOpener.open(url);
                    for (int poll = 0; poll < POLL_LIMIT; poll++) {
                        Thread.sleep(POLL_MS);
                        if (myGeneration != generation) {
                            return;
                        }
                        link.sharedworld.api.SharedWorldModels.StorageLinkSessionDto polled = SharedWorldClient.apiClient().getStorageLink(session.id());
                        String status = polled.status() == null ? "" : polled.status();
                        if ("linked".equals(status)) {
                            finished(myGeneration, null);
                            return;
                        }
                        if ("failed".equals(status) || "expired".equals(status) || "cancelled".equals(status)) {
                            finished(myGeneration, SharedWorldText.errorMessageOrDefault(polled.errorMessage()));
                            return;
                        }
                    }
                    finished(myGeneration, SharedWorldText.errorMessageOrDefault(null));
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                } catch (Exception exception) {
                    Throwable root = exception;
                    while (root.getCause() != null && root.getCause() != root) {
                        root = root.getCause();
                    }
                    finished(myGeneration, SharedWorldText.errorMessageOrDefault(root.getMessage()));
                }
            }
        });
    }

    private void finished(final int myGeneration, final String error) {
        net.minecraft.client.Minecraft.getMinecraft().addScheduledTask(new Runnable() {
            @Override
            public void run() {
                if (myGeneration != generation) {
                    return;
                }
                inFlight = false;
                if (error != null) {
                    banner.set(SharedWorldStatusBanner.Kind.ERROR, Component.literal(error));
                    refreshButtons();
                    return;
                }
                banner.set(SharedWorldStatusBanner.Kind.SUCCESS, Component.translatable("screen.sharedworld.account_reconnect_done"));
                retry();
            }
        });
    }

    private void retry() {
        this.generation++;
        SharedWorldClient.releaseCoordinator().retry();
        this.goTo(SharedWorldClientLifecycleRouter.defaultSavingScreen(SharedWorldClient.releaseCoordinator().activeWorldName()));
    }

    @Override
    protected void drawContent(int mouseX, int mouseY, float partialTicks) {
        int top = Math.max(16, this.height / 2 - 80);
        this.drawTitle(this.title.getString(), top);
        int y = this.drawWrapped(this.body.getString(), top + 20, 0xFFFFFF);
        if (!this.banner.isEmpty()) {
            this.drawWrapped(this.banner.text(), y + 8, this.banner.color());
        }
    }
}
