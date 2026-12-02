package link.sharedworld.screen;

import link.sharedworld.SharedWorldText;
import net.minecraft.client.gui.GuiScreen;

/** "The host left; take over hosting?" An unanswered screen declines itself so the lease it holds cannot lapse. */
public final class ConfirmHostTakeoverScreen extends BaseScreen {
    private static final int AUTO_DECLINE_TICKS = 30 * 20;

    private final GuiScreen parent;
    private final String worldName;
    private final Runnable accept;
    private final Runnable decline;
    private boolean decided;
    private int ticks;

    public ConfirmHostTakeoverScreen(GuiScreen parent, String worldName, Runnable accept, Runnable decline) {
        this.parent = parent;
        this.worldName = worldName;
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
        this.addCentered(this.height - 52, SharedWorldText.string("screen.sharedworld.takeover_host"), new Runnable() {
            @Override
            public void run() {
                decide(accept);
            }
        });
        this.addCentered(this.height - 28, SharedWorldText.string("screen.sharedworld.cancel"), new Runnable() {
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
        int top = this.height / 2 - 40;
        this.drawTitle(SharedWorldText.string("screen.sharedworld.takeover_title"), top);
        this.drawWrapped(SharedWorldText.string("screen.sharedworld.takeover_body", SharedWorldText.displayWorldName(this.worldName)), top + 20, 0xFFFFFF);
    }
}
