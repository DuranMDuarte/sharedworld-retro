package link.sharedworld.screen;

import link.sharedworld.SharedWorldClient;
import link.sharedworld.SharedWorldClientLifecycleRouter;
import link.sharedworld.SharedWorldText;
import link.sharedworld.host.SharedWorldReleaseCoordinator;
import link.sharedworld.host.SharedWorldReleasePhase;
import link.sharedworld.text.Component;
import net.minecraft.client.gui.GuiScreen;

/** Shown while the hosted world is flushed and uploaded on quit; has no way out until the release ends. */
public final class SharedWorldSavingScreen extends BaseScreen {
    private final GuiScreen parent;
    private final String worldName;
    private boolean errorScreenOpened;

    public SharedWorldSavingScreen(GuiScreen parent, String worldName) {
        this.parent = parent;
        this.worldName = worldName;
    }

    public GuiScreen parent() {
        return this.parent;
    }

    @Override
    protected void build() {
    }

    /** Port of the original tick(): leaves this screen as soon as the release reaches a terminal phase. */
    @Override
    public void updateScreen() {
        super.updateScreen();
        SharedWorldReleaseCoordinator coordinator = SharedWorldClient.releaseCoordinator();
        SharedWorldReleaseCoordinator.ReleaseView view = coordinator.view();
        if (view == null) {
            SharedWorldClient.openMainScreen(this.parent);
            return;
        }
        if (view.phase() == SharedWorldReleasePhase.ERROR_RECOVERABLE && !this.errorScreenOpened) {
            this.errorScreenOpened = true;
            link.sharedworld.versioned.ClientCompat.setScreen(
                    SharedWorldClientLifecycleRouter.screenForLifecycleView(coordinator, this.parent));
            return;
        }
        if (view.phase() == SharedWorldReleasePhase.COMPLETE) {
            coordinator.acknowledgeTerminal();
            SharedWorldClient.openMainScreen(this.parent);
            return;
        }
        if (view.phase() == SharedWorldReleasePhase.TERMINATED_DELETED) {
            coordinator.acknowledgeTerminal();
            link.sharedworld.versioned.ClientCompat.setScreen(new SharedWorldErrorScreen(
                    this.parent,
                    Component.translatable("screen.sharedworld.deleted_title"),
                    Component.translatable("screen.sharedworld.deleted_detail")));
            return;
        }
        if (view.phase() == SharedWorldReleasePhase.TERMINATED_REVOKED) {
            coordinator.acknowledgeTerminal();
            SharedWorldClient.openMembershipRevokedScreen(this.parent);
        }
    }

    /** No way out until the release ends. */
    @Override
    protected void onEscape() {
    }

    @Override
    protected void drawContent(int mouseX, int mouseY, float partialTicks) {
        int cy = this.height / 2;
        this.drawTitle(SharedWorldText.string("screen.sharedworld.saving_title"), cy - 28);
        String dots = "...".substring(0, 1 + (int) ((System.currentTimeMillis() / 400) % 3));
        SharedWorldReleaseCoordinator.ReleaseView view = SharedWorldClient.releaseCoordinator().view();
        String label = view != null && view.progressState() != null
                ? view.progressState().label().getString()
                : SharedWorldText.string("screen.sharedworld.progress.saving_world");
        this.drawCenteredString(this.fontRendererObj,
                label.replace("...", "") + dots,
                this.width / 2, cy - 12, 0xA0A0A0);
    }
}
