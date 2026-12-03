package link.sharedworld.screen;

import link.sharedworld.SharedWorldClient;
import link.sharedworld.SharedWorldText;
import link.sharedworld.api.SharedWorldApiClient;
import link.sharedworld.api.SharedWorldModels.WorldDetailsDto;
import link.sharedworld.text.Component;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiTextField;

import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

public final class RedeemInviteScreen extends BaseScreen {
    private final SharedWorldScreen parent;
    private GuiTextField codeBox;
    private GuiButton doneButton;
    private boolean inFlight;
    private String status = "";
    private String draft = "";

    public RedeemInviteScreen(SharedWorldScreen parent) {
        this.parent = parent;
    }

    @Override
    protected void build() {
        this.codeBox = this.addField(this.width / 2 - 100, 106, 200, 32, this.draft);
        this.doneButton = this.addCentered(this.height / 4 + 96, SharedWorldText.string("screen.sharedworld.done"), new Runnable() {
            @Override
            public void run() {
                submit();
            }
        });
        this.doneButton.enabled = !this.inFlight;
        this.addCentered(this.height / 4 + 120, SharedWorldText.string("screen.sharedworld.cancel"), new Runnable() {
            @Override
            public void run() {
                goTo(parent);
            }
        });
    }

    @Override
    public void updateScreen() {
        this.tickFields();
    }

    @Override
    protected void onEscape() {
        this.goTo(this.parent);
    }

    @Override
    protected boolean onKey(char typedChar, int keyCode) {
        if (keyCode == 28 || keyCode == 156) { // Enter
            this.submit();
            return true;
        }
        return false;
    }

    @Override
    protected void drawContent(int mouseX, int mouseY, float partialTicks) {
        this.drawTitle(SharedWorldText.string("screen.sharedworld.redeem_title"), 32);
        this.drawString(this.fontRendererObj, SharedWorldText.string("screen.sharedworld.invite_code"), this.width / 2 - 100, 92, 0xA0A0A0);
        int statusY = Math.min(158, this.height / 4 + 96 - 12);
        this.drawString(this.fontRendererObj, this.status, this.width / 2 - 100, statusY, 0xA0A0A0);
    }

    private void submit() {
        if (this.inFlight) {
            return;
        }
        final String code = this.codeBox.getText().trim().toUpperCase(Locale.ROOT);
        this.draft = code;
        if (code.isEmpty()) {
            this.status = SharedWorldText.string("screen.sharedworld.invite_code_required");
            return;
        }
        this.inFlight = true;
        this.doneButton.enabled = false;
        this.status = SharedWorldText.string("screen.sharedworld.redeem_adding_world");
        Async.run(new Supplier<WorldDetailsDto>() {
            @Override
            public WorldDetailsDto get() {
                try {
                    return SharedWorldClient.apiClient().redeemInvite(code);
                } catch (Exception exception) {
                    throw new RuntimeException(exception);
                }
            }
        }, new BiConsumer<WorldDetailsDto, Throwable>() {
            @Override
            public void accept(WorldDetailsDto result, Throwable error) {
                inFlight = false;
                if (doneButton != null) {
                    doneButton.enabled = true;
                }
                if (error != null) {
                    goTo(new SharedWorldErrorScreen(parent, Component.translatable("screen.sharedworld.error_title"), errorMessage(error)));
                } else {
                    parent.onChildOperationFinished(result.id());
                    goTo(parent);
                }
            }
        });
    }

    private static Component errorMessage(Throwable error) {
        String code = SharedWorldApiClient.errorCode(error);
        if ("invite_not_found".equals(code)) {
            return Component.translatable("screen.sharedworld.invite_error_not_found");
        }
        if ("invite_inactive".equals(code)) {
            return Component.translatable("screen.sharedworld.invite_error_inactive");
        }
        if ("invite_expired".equals(code)) {
            return Component.translatable("screen.sharedworld.invite_error_expired");
        }
        return Component.literal(SharedWorldText.errorMessageOrDefault(SharedWorldApiClient.friendlyErrorMessage(error)));
    }
}
