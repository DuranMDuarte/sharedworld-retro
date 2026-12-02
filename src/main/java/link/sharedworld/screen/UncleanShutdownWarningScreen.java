package link.sharedworld.screen;

import link.sharedworld.SharedWorldClient;
import link.sharedworld.SharedWorldText;
import link.sharedworld.CanonicalPlayerIdentity;
import link.sharedworld.api.SharedWorldApiClient;
import link.sharedworld.api.SharedWorldModels.UncleanShutdownWarningDto;
import link.sharedworld.api.SharedWorldModels.WorldRuntimeStatusDto;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;


/** The previous host crashed; launching anyway may lose their last session's changes. */
public final class UncleanShutdownWarningScreen extends BaseScreen {
    private final GuiScreen parent;
    private final String worldId;
    private final String worldName;
    private final WorldRuntimeStatusDto runtimeStatus;
    private GuiButton launchButton;
    private boolean confirmRequested;
    private boolean launchRequested;

    public UncleanShutdownWarningScreen(GuiScreen parent, String worldId, String worldName, WorldRuntimeStatusDto runtimeStatus) {
        this.parent = parent;
        this.worldId = worldId;
        this.worldName = worldName;
        this.runtimeStatus = runtimeStatus;
    }

    private UncleanShutdownWarningDto warning() {
        return this.runtimeStatus == null ? null : this.runtimeStatus.uncleanShutdownWarning();
    }

    private boolean isOwnUncleanShutdown() {
        UncleanShutdownWarningDto warning = this.warning();
        return warning != null
                && warning.hostUuid() != null
                && !link.sharedworld.util.J8.isBlank(warning.hostUuid())
                && CanonicalPlayerIdentity.sameUuid(warning.hostUuid(), SharedWorldApiClient.currentWorldPlayerUuidWithHyphens());
    }

    private String launchLabel() {
        if (this.isOwnUncleanShutdown()) {
            return SharedWorldText.string("screen.sharedworld.unclean_shutdown_launch");
        }
        return SharedWorldText.string(this.confirmRequested
                ? "screen.sharedworld.unclean_shutdown_confirm_launch"
                : "screen.sharedworld.unclean_shutdown_launch_anyway");
    }

    @Override
    protected void build() {
        this.addCentered(this.height - 52, SharedWorldText.string("screen.sharedworld.cancel"), new Runnable() {
            @Override
            public void run() {
                goTo(parent);
            }
        });
        this.launchButton = this.addCentered(this.height - 28, this.launchLabel(), new Runnable() {
            @Override
            public void run() {
                launch();
            }
        });
    }

    private void launch() {
        if (!this.isOwnUncleanShutdown() && !this.confirmRequested) {
            this.confirmRequested = true;
            this.launchButton.displayString = this.launchLabel();
            return;
        }
        if (this.launchRequested) {
            return;
        }
        this.launchRequested = true;
        SharedWorldClient.sessionCoordinator().acknowledgeUncleanShutdown(this.parent, this.worldId, SharedWorldText.displayWorldName(this.worldName));
    }

    @Override
    protected void onEscape() {
        this.goTo(this.parent);
    }

    @Override
    protected void drawContent(int mouseX, int mouseY, float partialTicks) {
        int top = this.height / 2 - 56;
        this.drawTitle(SharedWorldText.string("screen.sharedworld.unclean_shutdown_title"), top);
        UncleanShutdownWarningDto warning = this.warning();
        String host = warning == null || warning.hostPlayerName() == null || link.sharedworld.util.J8.isBlank(warning.hostPlayerName())
                ? SharedWorldText.string("screen.sharedworld.unknown") : warning.hostPlayerName();
        String notice = this.isOwnUncleanShutdown()
                ? SharedWorldText.string("screen.sharedworld.unclean_shutdown_notice_self_latest_snapshot", SharedWorldText.displayWorldName(this.worldName))
                : SharedWorldText.string("screen.sharedworld.unclean_shutdown_notice", SharedWorldText.displayWorldName(this.worldName), host);
        this.drawWrapped(notice, top + 24, 0xFFFFFF);
    }
}
