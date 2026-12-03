package link.sharedworld.screen;

import link.sharedworld.SharedWorldClient;
import link.sharedworld.SharedWorldText;
import link.sharedworld.host.SharedWorldHostingManager;
import net.minecraft.client.gui.GuiButton;

/**
 * Asked only when this computer holds never-uploaded changes AND the shared copy moved on.
 * Discard needs a second click; closing or the countdown cancels with the working copy intact.
 */
public final class LocalChangesConflictScreen extends BaseScreen {
    private static final int AUTO_CANCEL_TICKS = 120 * 20;

    private final HostAcquiredScreen startupScreen;
    private final SharedWorldHostingManager.LocalChangesPrompt prompt;
    private GuiButton discardButton;
    private boolean discardArmed;
    private boolean decided;
    private int ticksShown;

    public LocalChangesConflictScreen(HostAcquiredScreen startupScreen, SharedWorldHostingManager.LocalChangesPrompt prompt) {
        this.startupScreen = startupScreen;
        this.prompt = prompt;
    }

    @Override
    public void updateScreen() {
        if (++this.ticksShown >= AUTO_CANCEL_TICKS) {
            this.cancel();
        }
    }

    @Override
    protected void build() {
        this.addCentered(this.height - 100, SharedWorldText.string("screen.sharedworld.local_changes_upload"), new Runnable() {
            @Override
            public void run() {
                decide(SharedWorldHostingManager.LocalChangesDecision.UPLOAD_LOCAL);
            }
        });
        this.discardButton = this.addCentered(this.height - 76, SharedWorldText.string("screen.sharedworld.local_changes_discard"), new Runnable() {
            @Override
            public void run() {
                if (!discardArmed) {
                    discardArmed = true;
                    discardButton.displayString = SharedWorldText.string("screen.sharedworld.local_changes_discard_confirm");
                    return;
                }
                decide(SharedWorldHostingManager.LocalChangesDecision.DISCARD_LOCAL);
            }
        });
        this.addCentered(this.height - 52, SharedWorldText.string("screen.sharedworld.local_changes_cancel"), new Runnable() {
            @Override
            public void run() {
                cancel();
            }
        });
    }

    private void decide(SharedWorldHostingManager.LocalChangesDecision decision) {
        if (this.decided) {
            return;
        }
        this.decided = true;
        SharedWorldClient.hostingManager().resolveLocalChanges(decision);
        this.goTo(this.startupScreen);
    }

    private void cancel() {
        if (this.decided) {
            return;
        }
        this.decided = true;
        this.startupScreen.requestCancel();
        this.goTo(this.startupScreen);
    }

    @Override
    protected void onEscape() {
        this.cancel();
    }

    @Override
    protected void drawContent(int mouseX, int mouseY, float partialTicks) {
        int top = this.height / 2 - 70;
        this.drawTitle(SharedWorldText.string("screen.sharedworld.local_changes_title"), top);
        int y = this.drawWrapped(SharedWorldText.string("screen.sharedworld.local_changes_body",
                SharedWorldText.displayWorldName(this.prompt.worldName())), top + 20, 0xFFFFFF);
        this.drawCenteredString(this.fontRendererObj,
                SharedWorldText.string("screen.sharedworld.local_changes_countdown", Math.max(0, (AUTO_CANCEL_TICKS - this.ticksShown) / 20)),
                this.width / 2, y + 6, 0xA0A0A0);
    }
}
