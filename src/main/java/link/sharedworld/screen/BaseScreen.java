package link.sharedworld.screen;

import link.sharedworld.progress.SharedWorldProgressState;
import link.sharedworld.versioned.ClientCompat;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Small button/text toolkit shared by the 1.12.2 SharedWorld screens. */
public abstract class BaseScreen extends GuiScreen {
    private final Map<Integer, Runnable> actions = new HashMap<Integer, Runnable>();
    private int nextButtonId;
    private final List<GuiTextField> fields = new ArrayList<GuiTextField>();

    /** Build buttons here via {@link #addButton}; called on open and after every resize. */
    protected abstract void build();

    /** Draw text/content here (background and buttons are already drawn). */
    protected abstract void drawContent(int mouseX, int mouseY, float partialTicks);

    /** Esc handler; default closes nothing. Screens that may be dismissed override it. */
    protected void onEscape() {
    }

    @Override
    public final void initGui() {
        this.buttonList.clear();
        this.actions.clear();
        this.fields.clear();
        this.nextButtonId = 0;
        this.build();
    }

    protected GuiTextField addField(int x, int y, int width, int maxLength, String initial) {
        GuiTextField field = new GuiTextField(100 + this.fields.size(), this.fontRenderer, x, y, width, 20);
        field.setMaxStringLength(maxLength);
        field.setText(initial == null ? "" : initial);
        if (this.fields.isEmpty()) {
            field.setFocused(true);
        }
        this.fields.add(field);
        return field;
    }

    /** Call from updateScreen() for cursor blinking. */
    protected void tickFields() {
        for (GuiTextField field : this.fields) {
            field.updateCursorCounter();
        }
    }

    /** Extra key handling (arrow keys etc.) before fields; return true if consumed. */
    protected boolean onKey(char typedChar, int keyCode) {
        return false;
    }

    protected GuiButton addButton(int x, int y, int width, String label, Runnable action) {
        GuiButton button = new GuiButton(this.nextButtonId++, x, y, width, 20, label);
        this.buttonList.add(button);
        this.actions.put(button.id, action);
        return button;
    }

    /** Centered 200px-wide button. */
    protected GuiButton addCentered(int y, String label, Runnable action) {
        return this.addButton(this.width / 2 - 100, y, 200, label, action);
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        Runnable action = this.actions.get(button.id);
        if (action != null) {
            action.run();
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == 1) { // Esc
            this.onEscape();
            return;
        }
        if (this.onKey(typedChar, keyCode)) {
            return;
        }
        if (keyCode == 15 && this.fields.size() > 1) { // Tab cycles fields
            int focused = -1;
            for (int i = 0; i < this.fields.size(); i++) {
                if (this.fields.get(i).isFocused()) {
                    focused = i;
                }
                this.fields.get(i).setFocused(false);
            }
            this.fields.get((focused + 1) % this.fields.size()).setFocused(true);
            return;
        }
        for (GuiTextField field : this.fields) {
            field.textboxKeyTyped(typedChar, keyCode);
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        for (GuiTextField field : this.fields) {
            field.mouseClicked(mouseX, mouseY, mouseButton);
        }
        this.onClick(mouseX, mouseY, mouseButton);
    }

    protected void onClick(int mouseX, int mouseY, int mouseButton) {
    }

    @Override
    public final void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.drawDefaultBackground();
        this.drawContent(mouseX, mouseY, partialTicks);
        super.drawScreen(mouseX, mouseY, partialTicks);
        for (GuiTextField field : this.fields) {
            field.drawTextBox();
        }
    }

    /** Draws word-wrapped centered text; returns the y below the last line. */
    protected int drawWrapped(String text, int y, int color) {
        List<String> lines = this.fontRenderer.listFormattedStringToWidth(text, Math.min(this.width - 60, 320));
        for (String line : lines) {
            this.drawCenteredString(this.fontRenderer, line, this.width / 2, y, color);
            y += 12;
        }
        return y;
    }

    protected void drawTitle(String title, int y) {
        this.drawCenteredString(this.fontRenderer, title, this.width / 2, y, 0xFFFFFF);
    }

    protected void goTo(GuiScreen screen) {
        ClientCompat.setScreen(screen);
    }

    /** Title + label + bar for a progress state (indeterminate bars sweep). */
    protected void drawProgress(SharedWorldProgressState state, int centerY) {
        int barWidth = Math.min(this.width - 80, 240);
        int left = this.width / 2 - barWidth / 2;
        this.drawTitle(state.title().getString(), centerY - 28);
        this.drawCenteredString(this.fontRenderer, state.label().getString(), this.width / 2, centerY - 14, 0xA0A0A0);
        drawRect(left, centerY, left + barWidth, centerY + 8, 0xFF303030);
        Double fraction = state.mode() == SharedWorldProgressState.ProgressMode.DETERMINATE ? state.displayedFraction() : null;
        if (fraction != null) {
            drawRect(left, centerY, left + (int) (barWidth * fraction), centerY + 8, 0xFF55FF55);
        } else {
            int sweep = (int) ((System.currentTimeMillis() / 8) % (barWidth + 40)) - 40;
            int from = Math.max(0, sweep);
            int to = Math.min(barWidth, sweep + 40);
            if (to > from) {
                drawRect(left + from, centerY, left + to, centerY + 8, 0xFF55FF55);
            }
        }
    }
}
