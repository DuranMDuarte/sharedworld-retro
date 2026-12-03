package link.sharedworld.screen;

import link.sharedworld.SharedWorldClient;
import link.sharedworld.SharedWorldClientConfigStore;
import link.sharedworld.SharedWorldText;
import link.sharedworld.api.SharedWorldApiClient;
import link.sharedworld.api.SharedWorldModels.StorageAccountSummaryDto;
import link.sharedworld.api.SharedWorldModels.StorageLinkSessionDto;
import link.sharedworld.host.CustomJoinAddressPolicy;
import link.sharedworld.text.Component;
import link.sharedworld.util.BrowserOpener;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;

import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/** Options: where worlds are stored (Google Drive or an S3 bucket) and the custom join address. */
public final class SharedWorldOptionsScreen extends BaseScreen {
    private static final long POLL_MS = 2000L;
    private static final int POLL_LIMIT = 150;

    private final GuiScreen parent;
    private final SharedWorldStatusBanner banner = new SharedWorldStatusBanner();
    private StorageAccountSummaryDto drive;
    private StorageAccountSummaryDto s3;
    private boolean loaded;
    private boolean linking;
    private volatile int generation;
    private boolean driveUnlinkArmed;
    private boolean s3UnlinkArmed;
    private String joinAddress;
    private GuiTextField joinField;
    private GuiTextField apiField;
    private GuiButton driveConnect;
    private GuiButton driveDisconnect;
    private GuiButton s3Connect;
    private GuiButton s3Disconnect;

    public SharedWorldOptionsScreen(GuiScreen parent) {
        this.parent = parent;
        String saved = SharedWorldClientConfigStore.shared().customJoinAddress();
        this.joinAddress = saved == null ? "" : saved;
        this.loadAccounts();
    }

    private void loadAccounts() {
        Async.run(new Supplier<StorageAccountSummaryDto[]>() {
            @Override
            public StorageAccountSummaryDto[] get() {
                try {
                    return new StorageAccountSummaryDto[]{
                            SharedWorldClient.apiClient().getStorageAccount(),
                            SharedWorldClient.apiClient().getStorageAccount("s3")};
                } catch (Exception exception) {
                    throw new RuntimeException(exception);
                }
            }
        }, new BiConsumer<StorageAccountSummaryDto[], Throwable>() {
            @Override
            public void accept(StorageAccountSummaryDto[] result, Throwable error) {
                if (error != null) {
                    showError(error);
                    return;
                }
                drive = result[0];
                s3 = result[1];
                loaded = true;
                updateButtons();
            }
        });
    }

    private void showError(Throwable error) {
        this.banner.set(SharedWorldStatusBanner.Kind.ERROR, Component.literal(
                SharedWorldText.errorMessageOrDefault(SharedWorldApiClient.friendlyErrorMessage(error))));
    }

    @Override
    protected void build() {
        int cx = this.width / 2;
        int left = cx - 150;
        this.driveConnect = this.addButton(left, 54, 146, "", new Runnable() {
            @Override
            public void run() {
                beginLink(null, drive != null && drive.linked());
            }
        });
        this.driveDisconnect = this.addButton(left + 154, 54, 146, "", new Runnable() {
            @Override
            public void run() {
                unlink(null);
            }
        });
        this.s3Connect = this.addButton(left, 90, 146, "", new Runnable() {
            @Override
            public void run() {
                beginLink("s3", false);
            }
        });
        this.s3Disconnect = this.addButton(left + 154, 90, 146, "", new Runnable() {
            @Override
            public void run() {
                unlink("s3");
            }
        });
        this.joinField = this.addField(left, 126, 220, 260, this.joinAddress);
        this.addButton(left + 228, 126, 72, SharedWorldText.string("screen.sharedworld.ret_save"), new Runnable() {
            @Override
            public void run() {
                saveJoinAddress();
            }
        });
        this.apiField = this.addField(left, 162, 220, 300, SharedWorldClientConfigStore.shared().customBackendBaseUrl());
        this.addButton(left + 228, 162, 72, SharedWorldText.string("screen.sharedworld.ret_save"), new Runnable() {
            @Override
            public void run() {
                saveApiLink();
            }
        });
        this.addCentered(this.height - 28, SharedWorldText.string("screen.sharedworld.back"), new Runnable() {
            @Override
            public void run() {
                close();
            }
        });
        this.updateButtons();
    }

    private void close() {
        this.generation++;
        this.goTo(this.parent);
    }

    @Override
    protected void onEscape() {
        this.close();
    }

    private void updateButtons() {
        if (this.driveConnect == null) {
            return;
        }
        boolean busy = this.linking;
        boolean driveLinked = this.drive != null && this.drive.linked();
        boolean s3Linked = this.s3 != null && this.s3.linked();
        this.driveConnect.displayString = SharedWorldText.string(driveLinked && !this.drive.healthy()
                ? "screen.sharedworld.storage_reconnect" : "screen.sharedworld.storage_connect");
        this.driveConnect.enabled = this.loaded && !busy && (!driveLinked || !this.drive.healthy());
        this.driveDisconnect.displayString = SharedWorldText.string(this.driveUnlinkArmed
                ? "screen.sharedworld.storage_disconnect_confirm" : "screen.sharedworld.storage_disconnect");
        this.driveDisconnect.enabled = this.loaded && !busy && driveLinked;
        this.s3Connect.displayString = SharedWorldText.string("screen.sharedworld.storage_connect");
        this.s3Connect.enabled = this.loaded && !busy && !s3Linked;
        this.s3Disconnect.displayString = SharedWorldText.string(this.s3UnlinkArmed
                ? "screen.sharedworld.storage_disconnect_confirm" : "screen.sharedworld.storage_disconnect");
        this.s3Disconnect.enabled = this.loaded && !busy && s3Linked;
    }

    private void unlink(final String provider) {
        boolean armed = provider == null ? this.driveUnlinkArmed : this.s3UnlinkArmed;
        if (!armed) {
            this.driveUnlinkArmed = provider == null;
            this.s3UnlinkArmed = provider != null;
            this.updateButtons();
            return;
        }
        this.driveUnlinkArmed = false;
        this.s3UnlinkArmed = false;
        this.linking = true;
        this.updateButtons();
        Async.run(new Supplier<Boolean>() {
            @Override
            public Boolean get() {
                try {
                    SharedWorldClient.apiClient().unlinkStorageAccount(provider);
                    return Boolean.TRUE;
                } catch (Exception exception) {
                    throw new RuntimeException(exception);
                }
            }
        }, new BiConsumer<Boolean, Throwable>() {
            @Override
            public void accept(Boolean ok, Throwable error) {
                linking = false;
                if (error != null) {
                    showError(error);
                } else {
                    banner.set(SharedWorldStatusBanner.Kind.SUCCESS,
                            Component.translatable("screen.sharedworld.storage_disconnect_done"));
                    loadAccounts();
                }
                updateButtons();
            }
        });
    }

    /** provider null = Google Drive OAuth; "s3" = the bucket form. Both finish in the browser. */
    private void beginLink(final String provider, final boolean forceConsent) {
        if (this.linking) {
            return;
        }
        this.linking = true;
        final int mine = ++this.generation;
        this.banner.set(SharedWorldStatusBanner.Kind.INFO, Component.translatable("screen.sharedworld.account_reconnect_waiting"));
        this.updateButtons();
        CompletableFuture.runAsync(new Runnable() {
            @Override
            public void run() {
                String failure = null;
                try {
                    StorageLinkSessionDto session = SharedWorldClient.apiClient().createStorageLink(forceConsent, provider);
                    final String url = session.authUrl();
                    if (url == null) {
                        failure = SharedWorldText.string("screen.sharedworld.storage_missing_auth_url");
                    } else {
                        net.minecraft.client.Minecraft.getMinecraft().addScheduledTask(new Runnable() {
                            @Override
                            public void run() {
                                GuiScreen.setClipboardString(url);
                            }
                        });
                        BrowserOpener.open(url);
                        for (int poll = 0; poll < POLL_LIMIT && failure == null; poll++) {
                            Thread.sleep(POLL_MS);
                            if (mine != generation) {
                                return;
                            }
                            StorageLinkSessionDto polled = SharedWorldClient.apiClient().getStorageLink(session.id());
                            String status = polled.status() == null ? "" : polled.status();
                            if ("linked".equals(status)) {
                                finishLink(mine, null);
                                return;
                            }
                            if ("failed".equals(status) || "expired".equals(status) || "cancelled".equals(status)) {
                                failure = SharedWorldText.errorMessageOrDefault(polled.errorMessage());
                            }
                        }
                        if (failure == null) {
                            failure = SharedWorldText.errorMessageOrDefault(null);
                        }
                    }
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return;
                } catch (Exception exception) {
                    failure = SharedWorldText.errorMessageOrDefault(SharedWorldApiClient.friendlyErrorMessage(exception));
                }
                finishLink(mine, failure);
            }
        }, SharedWorldClient.ioExecutor());
        this.activeProvider = provider;
    }

    private String activeProvider;

    private void finishLink(final int mine, final String failure) {
        net.minecraft.client.Minecraft.getMinecraft().addScheduledTask(new Runnable() {
            @Override
            public void run() {
                if (mine != generation) {
                    return;
                }
                linking = false;
                if (failure != null) {
                    banner.set(SharedWorldStatusBanner.Kind.ERROR, Component.literal(failure));
                } else {
                    banner.set(SharedWorldStatusBanner.Kind.SUCCESS, Component.translatable(
                            "s3".equals(activeProvider) ? "screen.sharedworld.account_s3_link_done" : "screen.sharedworld.account_reconnect_done"));
                    loadAccounts();
                }
                updateButtons();
            }
        });
    }

    private boolean joinValid() {
        String value = CustomJoinAddressPolicy.normalize(this.joinField.getText());
        return value == null || CustomJoinAddressPolicy.isValid(value);
    }

    private void saveJoinAddress() {
        if (!this.joinValid()) {
            return;
        }
        String value = CustomJoinAddressPolicy.normalize(this.joinField.getText());
        SharedWorldClientConfigStore.shared().setCustomJoinAddress(value);
        this.joinAddress = value == null ? "" : value;
        this.banner.set(SharedWorldStatusBanner.Kind.SUCCESS, Component.translatable("screen.sharedworld.settings_saved"));
    }

    private boolean apiValid() {
        return SharedWorldClientConfigStore.isValidBackendBaseUrl(this.apiField.getText());
    }

    private void saveApiLink() {
        if (!this.apiValid()) {
            return;
        }
        String value = this.apiField.getText().trim();
        SharedWorldClientConfigStore.shared().setConfiguredBackendBaseUrl(value.isEmpty() ? null : value);
        this.banner.set(SharedWorldStatusBanner.Kind.SUCCESS, Component.literal(
                SharedWorldText.string("screen.sharedworld.ret_api_saved")));
    }

    @Override
    public void updateScreen() {
        this.tickFields();
    }

    private String statusLine(StorageAccountSummaryDto account, boolean isS3) {
        if (!this.loaded || account == null) {
            return SharedWorldText.string("screen.sharedworld.account_status_loading");
        }
        if (!account.linked()) {
            return SharedWorldText.string(isS3 ? "screen.sharedworld.account_s3_status_not_linked" : "screen.sharedworld.account_status_not_linked");
        }
        String who = account.email() == null ? "" : account.email();
        if (isS3) {
            return SharedWorldText.string("screen.sharedworld.account_s3_status_linked", who);
        }
        return SharedWorldText.string(account.healthy()
                ? "screen.sharedworld.account_status_linked" : "screen.sharedworld.account_status_linked_unhealthy", who);
    }

    @Override
    protected void drawContent(int mouseX, int mouseY, float partialTicks) {
        int cx = this.width / 2;
        int left = cx - 150;
        this.drawCenteredString(this.fontRenderer, SharedWorldText.string("screen.sharedworld.ret_options_title"), cx, 16, 0xFFFFFF);
        this.drawCenteredString(this.fontRenderer, SharedWorldText.truncate(this.fontRenderer,
                SharedWorldText.string("screen.sharedworld.ret_storage_hint"), 300), cx, 32, 0xA0A0A0);
        this.drawString(this.fontRenderer, SharedWorldText.truncate(this.fontRenderer, statusLine(this.drive, false), 300), left, 44, 0xB0B0B0);
        this.drawString(this.fontRenderer, SharedWorldText.truncate(this.fontRenderer, statusLine(this.s3, true), 300), left, 80, 0xB0B0B0);
        this.drawString(this.fontRenderer, SharedWorldText.string("screen.sharedworld.custom_join_address"), left, 116, 0xA0A0A0);
        this.drawString(this.fontRenderer, SharedWorldText.string("screen.sharedworld.ret_api_label"), left, 152, 0xA0A0A0);
        int y = 188;
        if (!this.joinValid()) {
            this.drawString(this.fontRenderer, SharedWorldText.truncate(this.fontRenderer,
                    SharedWorldText.string("screen.sharedworld.custom_join_address_invalid"), 300), left, y, 0xFF5555);
            y += 12;
        }
        if (!this.apiValid()) {
            this.drawString(this.fontRenderer, SharedWorldText.truncate(this.fontRenderer,
                    SharedWorldText.string("screen.sharedworld.ret_api_invalid"), 300), left, y, 0xFF5555);
            y += 12;
        }
        if (y + 20 < this.height - 50) {
            y = this.drawWrappedAt(SharedWorldText.string("screen.sharedworld.custom_join_address_explain_1"), left, y, 300) + 4;
        }
        if (y + 10 < this.height - 50) {
            this.drawWrappedAt(SharedWorldText.string("screen.sharedworld.custom_join_address_explain_3"), left, y, 300);
        }
        if (!this.banner.isEmpty()) {
            this.drawCenteredString(this.fontRenderer, SharedWorldText.truncate(this.fontRenderer, this.banner.text(), this.width - 20),
                    cx, this.height - 44, this.banner.color());
        }
    }

    private int drawWrappedAt(String text, int x, int y, int width) {
        for (Object line : this.fontRenderer.listFormattedStringToWidth(text, width)) {
            this.drawString(this.fontRenderer, String.valueOf(line), x, y, 0xA0A0A0);
            y += 10;
        }
        return y;
    }
}
