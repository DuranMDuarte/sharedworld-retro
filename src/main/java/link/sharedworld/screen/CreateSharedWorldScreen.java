package link.sharedworld.screen;

import link.sharedworld.SharedWorldClient;
import link.sharedworld.SharedWorldCustomIconStore.SelectedIcon;
import link.sharedworld.SharedWorldText;
import link.sharedworld.api.SharedWorldModels.ImportedWorldSourceDto;
import link.sharedworld.api.SharedWorldModels.StorageAccountSummaryDto;
import link.sharedworld.api.SharedWorldModels.StorageLinkSessionDto;
import link.sharedworld.text.Component;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiTextField;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/** Pick a local save, name it, make sure a Drive account is linked, then create + upload. */
public final class CreateSharedWorldScreen extends BaseScreen {
    private final SharedWorldScreen parent;
    private final List<LocalSaveCatalog.LocalSaveOption> saves = LocalSaveCatalog.discover();
    private int saveIndex;
    private String name = "";
    private String motd = "";
    private GuiTextField nameBox;
    private GuiTextField motdBox;
    private GuiButton createButton;
    private GuiButton linkButton;
    private StorageAccountSummaryDto account;
    private StorageLinkSessionDto freshLink;
    private boolean accountChecked;
    private volatile boolean linking;
    private volatile int linkGeneration;
    private final SharedWorldStatusBanner banner = new SharedWorldStatusBanner();

    public CreateSharedWorldScreen(SharedWorldScreen parent) {
        this.parent = parent;
        this.checkAccount();
    }

    /** Re-opened after a failed create with the player's inputs and the error shown. */
    static CreateSharedWorldScreen restored(SharedWorldScreen parent, CreateRequest request, String error) {
        CreateSharedWorldScreen screen = new CreateSharedWorldScreen(parent);
        screen.name = request.name();
        screen.motd = request.motd() == null ? "" : request.motd();
        screen.freshLink = request.storageLink();
        for (int i = 0; i < screen.saves.size(); i++) {
            if (screen.saves.get(i).id().equals(request.save().id())) {
                screen.saveIndex = i;
            }
        }
        screen.banner.set(SharedWorldStatusBanner.Kind.ERROR, Component.literal(error));
        return screen;
    }

    private void checkAccount() {
        Async.run(new Supplier<StorageAccountSummaryDto>() {
            @Override
            public StorageAccountSummaryDto get() {
                try {
                    return SharedWorldClient.apiClient().getStorageAccount();
                } catch (Exception exception) {
                    throw new RuntimeException(exception);
                }
            }
        }, new BiConsumer<StorageAccountSummaryDto, Throwable>() {
            @Override
            public void accept(StorageAccountSummaryDto result, Throwable error) {
                accountChecked = true;
                account = result;
                refreshButtons();
            }
        });
    }

    private boolean driveReady() {
        return this.freshLink != null || (this.account != null && this.account.linked() && this.account.healthy());
    }

    @Override
    protected void build() {
        if (this.nameBox != null) {
            this.name = this.nameBox.getText();
            this.motd = this.motdBox.getText();
        }
        int cx = this.width / 2;
        this.addButton(cx - 100, 52, 20, "<", new Runnable() {
            @Override
            public void run() {
                if (!saves.isEmpty()) {
                    saveIndex = (saveIndex + saves.size() - 1) % saves.size();
                }
            }
        });
        this.addButton(cx + 80, 52, 20, ">", new Runnable() {
            @Override
            public void run() {
                if (!saves.isEmpty()) {
                    saveIndex = (saveIndex + 1) % saves.size();
                }
            }
        });
        this.nameBox = this.addField(cx - 100, 94, 200, 64, this.name);
        this.motdBox = this.addField(cx - 100, 132, 200, 64, this.motd);
        this.linkButton = this.addCentered(this.height - 76, SharedWorldText.string("screen.sharedworld.storage_link_google_drive"), new Runnable() {
            @Override
            public void run() {
                link();
            }
        });
        this.createButton = this.addCentered(this.height - 52, SharedWorldText.string("screen.sharedworld.create_world"), new Runnable() {
            @Override
            public void run() {
                create();
            }
        });
        this.addCentered(this.height - 28, SharedWorldText.string("screen.sharedworld.cancel"), new Runnable() {
            @Override
            public void run() {
                goTo(parent);
            }
        });
        this.refreshButtons();
    }

    private void refreshButtons() {
        if (this.createButton == null) {
            return;
        }
        this.createButton.enabled = !this.saves.isEmpty() && this.driveReady() && !this.linking;
        this.linkButton.visible = this.accountChecked && !this.driveReady();
        this.linkButton.enabled = !this.linking;
    }

    @Override
    public void updateScreen() {
        this.tickFields();
    }

    @Override
    protected void onEscape() {
        this.goTo(this.parent);
    }

    private void link() {
        if (this.linking) {
            return;
        }
        this.linking = true;
        final int generation = ++this.linkGeneration;
        this.banner.set(SharedWorldStatusBanner.Kind.INFO, Component.translatable("screen.sharedworld.account_link_waiting"));
        this.refreshButtons();
        SharedWorldClient.ioExecutor().execute(new Runnable() {
            @Override
            public void run() {
                String error = null;
                StorageLinkSessionDto linked = null;
                try {
                    StorageLinkSessionDto session = SharedWorldClient.apiClient().createStorageLink(false);
                    link.sharedworld.util.BrowserOpener.open(session.authUrl());
                    for (int poll = 0; poll < 150 && linked == null && error == null; poll++) {
                        Thread.sleep(2_000L);
                        if (generation != linkGeneration) {
                            return;
                        }
                        StorageLinkSessionDto polled = SharedWorldClient.apiClient().getStorageLink(session.id());
                        String status = polled.status() == null ? "" : polled.status();
                        if ("linked".equals(status)) {
                            linked = polled;
                        } else if ("failed".equals(status) || "expired".equals(status) || "cancelled".equals(status)) {
                            error = SharedWorldText.errorMessageOrDefault(polled.errorMessage());
                        }
                    }
                    if (linked == null && error == null) {
                        error = SharedWorldText.errorMessageOrDefault(null);
                    }
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return;
                } catch (Exception exception) {
                    error = SharedWorldText.errorMessageOrDefault(link.sharedworld.api.SharedWorldApiClient.friendlyErrorMessage(exception));
                }
                final StorageLinkSessionDto finalLinked = linked;
                final String finalError = error;
                link.sharedworld.versioned.ClientCompat.runOnClientThread(new Runnable() {
                    @Override
                    public void run() {
                        if (generation != linkGeneration) {
                            return;
                        }
                        linking = false;
                        if (finalError != null) {
                            banner.set(SharedWorldStatusBanner.Kind.ERROR, Component.literal(finalError));
                        } else {
                            freshLink = finalLinked;
                            banner.set(SharedWorldStatusBanner.Kind.SUCCESS, Component.translatable("screen.sharedworld.account_link_done"));
                        }
                        refreshButtons();
                    }
                });
            }
        });
    }

    private void create() {
        if (this.saves.isEmpty() || !this.driveReady()) {
            return;
        }
        String worldName = this.nameBox.getText().trim();
        if (worldName.isEmpty()) {
            worldName = this.saves.get(this.saveIndex).displayName();
        }
        String message = this.motdBox.getText().trim();
        CreateRequest request = new CreateRequest(
                this.saves.get(this.saveIndex),
                this.freshLink,
                worldName,
                message.isEmpty() ? SharedWorldText.defaultMotd() : message,
                null,
                false,
                null);
        this.goTo(new CreateSharedWorldProgressScreen(this.parent, request));
    }

    @Override
    protected void drawContent(int mouseX, int mouseY, float partialTicks) {
        int cx = this.width / 2;
        this.drawTitle(SharedWorldText.string("screen.sharedworld.create_title"), 24);
        this.drawString(this.fontRendererObj, SharedWorldText.string("screen.sharedworld.create_pick_save"), cx - 100, 40, 0xA0A0A0);
        if (this.saves.isEmpty()) {
            this.drawTitle(SharedWorldText.string("screen.sharedworld.create_no_saves"), 58);
        } else {
            this.drawTitle(SharedWorldText.truncate(this.fontRendererObj, this.saves.get(this.saveIndex).displayName(), 140), 58);
        }
        this.drawString(this.fontRendererObj, SharedWorldText.string("screen.sharedworld.create_name"), cx - 100, 82, 0xA0A0A0);
        this.drawString(this.fontRendererObj, SharedWorldText.string("screen.sharedworld.create_motd"), cx - 100, 120, 0xA0A0A0);
        String driveLine;
        if (!this.accountChecked) {
            driveLine = SharedWorldText.string("screen.sharedworld.account_status_loading");
        } else if (this.freshLink != null) {
            driveLine = SharedWorldText.string("screen.sharedworld.account_linked_now");
        } else if (this.account != null && this.account.linked()) {
            driveLine = SharedWorldText.string("screen.sharedworld.account_status_linked", String.valueOf(this.account.email()));
        } else {
            driveLine = SharedWorldText.string("screen.sharedworld.account_status_not_linked");
        }
        this.drawTitle(driveLine, 168);
        if (!this.banner.isEmpty()) {
            this.drawWrapped(this.banner.text(), 184, this.banner.color());
        }
    }

    /** Everything the create flow needs; storageLink == null means "use the already-linked account". */
    static final class CreateRequest {
        private final LocalSaveCatalog.LocalSaveOption save;
        private final StorageLinkSessionDto storageLink;
        private final String name;
        private final String motd;
        private final SelectedIcon selectedIcon;
        private final boolean clearCustomIcon;
        private final String linkedStorageProvider;

        CreateRequest(LocalSaveCatalog.LocalSaveOption save, StorageLinkSessionDto storageLink, String name, String motd, SelectedIcon selectedIcon, boolean clearCustomIcon, String linkedStorageProvider) {
            this.save = save;
            this.storageLink = storageLink;
            this.name = name;
            this.motd = motd;
            this.selectedIcon = selectedIcon;
            this.clearCustomIcon = clearCustomIcon;
            this.linkedStorageProvider = linkedStorageProvider;
        }

        LocalSaveCatalog.LocalSaveOption save() {
            return this.save;
        }

        StorageLinkSessionDto storageLink() {
            return this.storageLink;
        }

        String name() {
            return this.name;
        }

        String motd() {
            return this.motd;
        }

        SelectedIcon selectedIcon() {
            return this.selectedIcon;
        }

        boolean clearCustomIcon() {
            return this.clearCustomIcon;
        }

        String linkedStorageProvider() {
            return this.linkedStorageProvider;
        }

        ImportedWorldSourceDto importSource() {
            return new ImportedWorldSourceDto("local-save", this.save.id(), this.save.displayName());
        }
    }
}
