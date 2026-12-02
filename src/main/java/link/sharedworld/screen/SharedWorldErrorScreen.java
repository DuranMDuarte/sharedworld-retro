package link.sharedworld.screen;

import link.sharedworld.text.Component;
import net.minecraft.client.gui.GuiScreen;

public final class SharedWorldErrorScreen extends BaseScreen {
    private final GuiScreen parent;
    private final Component title;
    private final Component body;
    private final Component buttonLabel;
    private final Runnable onBack;
    private final Runnable onCloseAction;
    private final Component secondaryLabel;
    private final Runnable onSecondary;

    public SharedWorldErrorScreen(GuiScreen parent, Component title, Component body) {
        this(parent, title, body, Component.translatable("screen.sharedworld.return_to_sharedworld"));
    }

    public SharedWorldErrorScreen(GuiScreen parent, Component title, Component body, Component buttonLabel) {
        this(parent, title, body, buttonLabel, null, null);
    }

    public SharedWorldErrorScreen(GuiScreen parent, Component title, Component body, Component buttonLabel, Runnable onBack, Runnable onCloseAction) {
        this(parent, title, body, buttonLabel, onBack, onCloseAction, null, null);
    }

    /** With a second, less prominent action drawn above the main button. */
    public SharedWorldErrorScreen(GuiScreen parent, Component title, Component body, Component buttonLabel, Runnable onBack, Runnable onCloseAction, Component secondaryLabel, Runnable onSecondary) {
        this.parent = parent;
        this.title = title;
        this.body = body;
        this.buttonLabel = buttonLabel;
        this.onBack = onBack;
        this.onCloseAction = onCloseAction;
        this.secondaryLabel = secondaryLabel;
        this.onSecondary = onSecondary;
    }

    @Override
    protected void build() {
        int y = this.height - 28;
        this.addCentered(y, this.buttonLabel.getString(), new Runnable() {
            @Override
            public void run() {
                back();
            }
        });
        if (this.secondaryLabel != null && this.onSecondary != null) {
            this.addCentered(y - 24, this.secondaryLabel.getString(), this.onSecondary);
        }
    }

    private void back() {
        if (this.onCloseAction != null) {
            this.onCloseAction.run();
        }
        if (this.onBack != null) {
            this.onBack.run();
        } else {
            this.goTo(this.parent);
        }
    }

    @Override
    protected void onEscape() {
        if (this.onSecondary == null) {
            this.back();
        }
    }

    @Override
    protected void drawContent(int mouseX, int mouseY, float partialTicks) {
        int top = this.height / 2 - 40;
        this.drawTitle(this.title.getString(), top);
        this.drawWrapped(this.body.getString(), top + 20, 0xFFFFFF);
    }
}
