package link.sharedworld.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.concurrent.atomic.AtomicReference;

/** Draws a 64x64 world icon (or a generated placeholder) at any size. */
final class IconRenderer {
    /**
     * 1.7.10 has no {@code textures/misc/unknown_server.png} (that asset was added later), so binding it
     * produced the purple/black missing-texture checkerboard. Build a small placeholder once, lazily,
     * on the client thread and reuse its dynamic texture.
     */
    private static final AtomicReference<ResourceLocation> PLACEHOLDER = new AtomicReference<ResourceLocation>();

    private IconRenderer() {
    }

    static void draw(FaviconTexture texture, int x, int y, int size) {
        ResourceLocation location = texture != null && texture.hasImage() ? texture.location() : placeholder();
        Minecraft.getMinecraft().getTextureManager().bindTexture(location);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        Gui.func_152125_a(x, y, 0.0F, 0.0F, 64, 64, size, size, 64.0F, 64.0F);
        GL11.glDisable(GL11.GL_BLEND);
    }

    private static ResourceLocation placeholder() {
        ResourceLocation existing = PLACEHOLDER.get();
        if (existing != null) {
            return existing;
        }
        BufferedImage image = bundledPlaceholder();
        if (image == null) {
            image = generatedPlaceholder();
        }
        DynamicTexture texture = new DynamicTexture(image);
        ResourceLocation location = Minecraft.getMinecraft().getTextureManager()
                .getDynamicTextureLocation("sharedworld_icon_missing", texture);
        PLACEHOLDER.compareAndSet(null, location);
        return PLACEHOLDER.get();
    }

    /**
     * Same picture as 1.12.2 ({@code textures/misc/unknown_server.png}). That file is not in 1.7.10, so it is
     * read from the mod's own resources when a copy is bundled at
     * {@code assets/sharedworld/textures/gui/unknown_server.png}.
     */
    private static BufferedImage bundledPlaceholder() {
        try (java.io.InputStream in = IconRenderer.class.getResourceAsStream(
                "/assets/sharedworld/textures/gui/unknown_server.png")) {
            if (in == null) {
                return null;
            }
            BufferedImage image = javax.imageio.ImageIO.read(in);
            if (image == null) {
                return null;
            }
            if (image.getWidth() == 64 && image.getHeight() == 64) {
                return image;
            }
            BufferedImage scaled = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = scaled.createGraphics();
            try {
                g.drawImage(image, 0, 0, 64, 64, null);
            } finally {
                g.dispose();
            }
            return scaled;
        } catch (java.io.IOException | RuntimeException exception) {
            return null;
        }
    }

    private static BufferedImage generatedPlaceholder() {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setColor(new Color(0x2B2B2B));
            graphics.fillRect(0, 0, 64, 64);
            graphics.setColor(new Color(0x4A4A4A));
            graphics.fillRect(1, 1, 62, 62);
            graphics.setColor(new Color(0x1E1E1E));
            graphics.fillRect(4, 4, 56, 56);
            graphics.setColor(new Color(0x9A9A9A));
            graphics.setFont(new Font("SansSerif", Font.BOLD, 38));
            FontMetrics metrics = graphics.getFontMetrics();
            String glyph = "?";
            int glyphX = (64 - metrics.stringWidth(glyph)) / 2;
            int glyphY = (64 - metrics.getHeight()) / 2 + metrics.getAscent();
            graphics.drawString(glyph, glyphX, glyphY);
        } finally {
            graphics.dispose();
        }
        return image;
    }
}
