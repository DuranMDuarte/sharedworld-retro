package link.sharedworld.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;

/** Draws a 64x64 world icon (or the vanilla "unknown server" picture) at any size. */
final class IconRenderer {
    private static final ResourceLocation UNKNOWN = new ResourceLocation("textures/misc/unknown_server.png");

    private IconRenderer() {
    }

    static void draw(FaviconTexture texture, int x, int y, int size) {
        ResourceLocation location = texture != null && texture.hasImage() ? texture.location() : UNKNOWN;
        Minecraft.getMinecraft().getTextureManager().bindTexture(location);
        GlStateManager.enableBlend();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        Gui.drawScaledCustomSizeModalRect(x, y, 0.0F, 0.0F, 64, 64, size, size, 64.0F, 64.0F);
        GlStateManager.disableBlend();
    }
}
