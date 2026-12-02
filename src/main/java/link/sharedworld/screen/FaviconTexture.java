package link.sharedworld.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;

import java.awt.image.BufferedImage;

/** 64x64 icon preview backed by a DynamicTexture (1.12.2 has no FaviconTexture). */
public final class FaviconTexture {
    private DynamicTexture texture;
    private ResourceLocation location;

    public boolean hasImage() {
        return this.location != null;
    }

    public ResourceLocation location() {
        return this.location;
    }

    public void upload(BufferedImage image) {
        this.clear();
        this.texture = new DynamicTexture(image);
        this.location = Minecraft.getMinecraft().getTextureManager().getDynamicTextureLocation("sharedworld_icon", this.texture);
    }

    public void clear() {
        if (this.texture != null) {
            Minecraft.getMinecraft().getTextureManager().deleteTexture(this.location);
            this.texture = null;
            this.location = null;
        }
    }
}
