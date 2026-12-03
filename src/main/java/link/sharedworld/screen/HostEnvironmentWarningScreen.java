package link.sharedworld.screen;

import link.sharedworld.SharedWorldText;
import link.sharedworld.host.HostEnvironmentCheck;
import net.minecraft.client.gui.GuiScreen;

/** Warns that this machine's game version / mod set differs from the previous host's. */
public final class HostEnvironmentWarningScreen extends BaseScreen {
    private static final int AUTO_DECLINE_TICKS = 60 * 20;

    private final GuiScreen parent;
    private final String worldName;
    private final HostEnvironmentCheck.Changes changes;
    private final Runnable accept;
    private final Runnable decline;
    private boolean decided;
    private int ticks;

    public HostEnvironmentWarningScreen(GuiScreen parent, String worldName, HostEnvironmentCheck.Changes changes, Runnable accept, Runnable decline) {
        this.parent = parent;
        this.worldName = worldName;
        this.changes = changes;
        this.accept = accept;
        this.decline = decline;
    }

    @Override
    public void updateScreen() {
        if (++this.ticks >= AUTO_DECLINE_TICKS) {
            this.decide(this.decline);
        }
    }

    @Override
    protected void build() {
        this.addCentered(this.height - 52, SharedWorldText.string("screen.sharedworld.env_host"), new Runnable() {
            @Override
            public void run() {
                decide(accept);
            }
        });
        this.addCentered(this.height - 28, SharedWorldText.string("screen.sharedworld.env_cancel"), new Runnable() {
            @Override
            public void run() {
                decide(decline);
            }
        });
    }

    private void decide(Runnable action) {
        if (this.decided) {
            return;
        }
        this.decided = true;
        action.run();
    }

    @Override
    protected void onEscape() {
        this.decide(this.decline);
    }

    @Override
    protected void drawContent(int mouseX, int mouseY, float partialTicks) {
        int y = 24;
        this.drawTitle(SharedWorldText.string("screen.sharedworld.env_title"), y);
        y += 16;
        if (this.changes.versionFrom() != null) {
            y = this.drawWrapped(SharedWorldText.string("screen.sharedworld.env_version_header", this.changes.versionFrom(), this.changes.versionTo()), y, 0xFFFF55);
            y = this.drawWrapped(this.changes.downgrade()
                    ? SharedWorldText.string("screen.sharedworld.env_downgrade_note", this.changes.versionTo())
                    : SharedWorldText.string("screen.sharedworld.env_upgrade_note", this.changes.versionTo(), this.changes.versionFrom()), y, 0xFFFFFF) + 6;
        }
        if (!this.changes.missingMods().isEmpty()) {
            y = this.drawWrapped(SharedWorldText.string("screen.sharedworld.env_missing_header", this.changes.missingMods().size()), y, 0xFFFF55);
            int shown = 0;
            for (String mod : this.changes.missingMods()) {
                if (y > this.height - 70 || shown >= 10) {
                    this.drawCenteredString(this.fontRendererObj, "...", this.width / 2, y, 0xA0A0A0);
                    break;
                }
                this.drawCenteredString(this.fontRendererObj, "- " + mod, this.width / 2, y, 0xA0A0A0);
                y += 11;
                shown++;
            }
        }
    }
}
