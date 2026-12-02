package link.sharedworld.screen;

import link.sharedworld.SharedWorldClient;
import link.sharedworld.SharedWorldText;
import link.sharedworld.api.SharedWorldModels.InviteCodeDto;
import link.sharedworld.api.SharedWorldModels.WorldSummaryDto;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

import java.util.function.BiConsumer;
import java.util.function.Supplier;

/** Shows (and can reset) the share code of a world. */
public final class SharedWorldInviteScreen extends BaseScreen {
    private final SharedWorldScreen parent;
    private final WorldSummaryDto world;
    private final boolean justCreated;
    private String code;
    private String status;
    private boolean busy;
    private GuiButton resetButton;

    public SharedWorldInviteScreen(SharedWorldScreen parent, WorldSummaryDto world) {
        this(parent, world, false);
    }

    public SharedWorldInviteScreen(SharedWorldScreen parent, WorldSummaryDto world, boolean justCreated) {
        this.parent = parent;
        this.world = world;
        this.justCreated = justCreated;
        this.status = SharedWorldText.string("screen.sharedworld.invite_creating");
        this.load(false);
    }

    private void load(final boolean reset) {
        this.busy = true;
        Async.run(new Supplier<InviteCodeDto>() {
            @Override
            public InviteCodeDto get() {
                try {
                    return reset
                            ? SharedWorldClient.apiClient().resetInvite(world.id()).invite()
                            : SharedWorldClient.apiClient().createInvite(world.id());
                } catch (Exception exception) {
                    throw new RuntimeException(exception);
                }
            }
        }, new BiConsumer<InviteCodeDto, Throwable>() {
            @Override
            public void accept(InviteCodeDto invite, Throwable error) {
                busy = false;
                if (error != null) {
                    status = SharedWorldText.errorMessageOrDefault(link.sharedworld.api.SharedWorldApiClient.friendlyErrorMessage(error));
                } else {
                    code = invite.code();
                    status = "";
                }
                if (resetButton != null) {
                    resetButton.enabled = true;
                }
            }
        });
    }

    @Override
    protected void build() {
        this.addCentered(this.height / 4 + 72, SharedWorldText.string("screen.sharedworld.copy_code"), new Runnable() {
            @Override
            public void run() {
                if (code != null) {
                    GuiScreen.setClipboardString(code);
                    status = SharedWorldText.string("screen.sharedworld.invite_copied");
                }
            }
        });
        this.resetButton = this.addCentered(this.height / 4 + 96, SharedWorldText.string("screen.sharedworld.invite_create_new_code"), new Runnable() {
            @Override
            public void run() {
                if (!busy) {
                    resetButton.enabled = false;
                    load(true);
                }
            }
        });
        this.addCentered(this.height / 4 + 120, SharedWorldText.string("screen.sharedworld.back"), new Runnable() {
            @Override
            public void run() {
                goTo(parent);
            }
        });
    }

    @Override
    protected void onEscape() {
        this.goTo(this.parent);
    }

    @Override
    protected void drawContent(int mouseX, int mouseY, float partialTicks) {
        this.drawTitle(SharedWorldText.string(this.justCreated ? "screen.sharedworld.invite_title_created" : "screen.sharedworld.invite_title"), 32);
        this.drawTitle(SharedWorldText.displayWorldName(this.world), 48);
        if (this.code != null) {
            this.drawTitle("§e" + this.code, this.height / 4 + 40);
        }
        if (this.status != null && !this.status.isEmpty()) {
            this.drawWrapped(this.status, this.height / 4 + 150, 0xA0A0A0);
        }
    }
}
