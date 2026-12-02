package link.sharedworld.screen;

import link.sharedworld.SharedWorldClient;
import link.sharedworld.SharedWorldText;
import link.sharedworld.host.SharedWorldHostingManager;
import link.sharedworld.progress.SharedWorldProgressState;
import link.sharedworld.text.Component;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/** Host startup progress (sync, open, publish, tunnel). */
public final class HostAcquiredScreen extends BaseScreen {
    private final GuiScreen parent;
    private GuiButton actionButton;
    private boolean cancelRequested;
    private long promptShownForAttempt = -1L;

    public HostAcquiredScreen(GuiScreen parent) {
        this.parent = parent;
    }

    @Override
    protected void build() {
        this.actionButton = this.addCentered(this.height - 28, Component.translatable("screen.sharedworld.cancel").getString(), new Runnable() {
            @Override
            public void run() {
                SharedWorldHostingManager manager = SharedWorldClient.hostingManager();
                if (manager.startupView().hasError()) {
                    goTo(parent);
                    return;
                }
                requestCancel();
            }
        });
    }

    /** Cancels startup on behalf of a child dialog; updateScreen returns to the parent once the lease is released. */
    void requestCancel() {
        if (this.cancelRequested) {
            return;
        }
        this.cancelRequested = true;
        SharedWorldClient.hostingManager().cancelStartup();
    }

    @Override
    public void updateScreen() {
        SharedWorldHostingManager manager = SharedWorldClient.hostingManager();
        SharedWorldHostingManager.StartupView view = manager.startupView();
        SharedWorldHostingManager.LocalChangesPrompt prompt = view.localChangesPrompt();
        if (prompt != null && !this.cancelRequested && prompt.startupAttemptId() != this.promptShownForAttempt) {
            this.promptShownForAttempt = prompt.startupAttemptId();
            this.goTo(new LocalChangesConflictScreen(this, prompt));
            return;
        }
        if (view.hasError()) {
            this.goTo(new SharedWorldErrorScreen(
                    this.parent,
                    Component.translatable("screen.sharedworld.error_host_title"),
                    Component.literal(SharedWorldText.errorMessageOrDefault(view.errorMessage()))));
            return;
        }
        if (this.cancelRequested && view.complete()) {
            if (this.parent instanceof HandoffWaitingScreen) {
                ((HandoffWaitingScreen) this.parent).resumeAfterHostStartupCancel();
            }
            this.goTo(this.parent);
            return;
        }
        if (this.actionButton != null) {
            this.actionButton.visible = view.canCancel();
            this.actionButton.enabled = view.canCancel() && !this.cancelRequested;
        }
    }

    @Override
    protected void drawContent(int mouseX, int mouseY, float partialTicks) {
        SharedWorldHostingManager.StartupView view = SharedWorldClient.hostingManager().startupView();
        SharedWorldProgressState state = view.progressState() != null
                ? view.progressState()
                : SharedWorldProgressState.indeterminate(
                        Component.translatable("screen.sharedworld.host_acquired"),
                        Component.translatable("screen.sharedworld.status_starting"),
                        "host_start",
                        null);
        this.drawProgress(state, this.height / 2);
    }
}
