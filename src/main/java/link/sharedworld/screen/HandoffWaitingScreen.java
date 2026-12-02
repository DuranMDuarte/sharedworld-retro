package link.sharedworld.screen;

import link.sharedworld.SharedWorldClient;
import link.sharedworld.SharedWorldSessionCoordinator;
import link.sharedworld.progress.SharedWorldProgressState;
import link.sharedworld.text.Component;
import net.minecraft.client.gui.GuiScreen;

public final class HandoffWaitingScreen extends BaseScreen {
    private final GuiScreen parent;
    private final String worldId;
    private final String worldName;

    public HandoffWaitingScreen(GuiScreen parent, String worldId, String worldName) {
        this(parent, worldId, worldName, null);
    }

    public HandoffWaitingScreen(GuiScreen parent, String worldId, String worldName, String ownerUuid) {
        this.parent = parent;
        this.worldId = worldId;
        this.worldName = worldName;
    }

    @Override
    protected void build() {
        this.addCentered(this.height - 28, Component.translatable("screen.sharedworld.cancel").getString(), new Runnable() {
            @Override
            public void run() {
                SharedWorldClient.sessionCoordinator().cancelWaiting();
            }
        });
    }

    @Override
    protected void onEscape() {
        SharedWorldClient.sessionCoordinator().cancelWaiting();
    }

    @Override
    protected void drawContent(int mouseX, int mouseY, float partialTicks) {
        SharedWorldSessionCoordinator.WaitingView view = SharedWorldClient.sessionCoordinator().waitingView();
        SharedWorldProgressState state = view != null && view.progressState() != null
                ? view.progressState()
                : SharedWorldProgressState.indeterminate(
                        Component.translatable("screen.sharedworld.joining_title"),
                        Component.translatable("screen.sharedworld.progress.waiting_for_host"),
                        "handoff_wait",
                        null);
        this.drawProgress(state, this.height / 2);
    }

    public void resumeAfterHostStartupCancel() {
        SharedWorldClient.sessionCoordinator().resumeAfterHostStartupCancel();
    }
}
