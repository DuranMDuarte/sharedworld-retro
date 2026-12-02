package link.sharedworld.versioned;

import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/** NBT access for Minecraft 1.12.2 ({@code NBTTagCompound}); the logic layer reads level.dat through this. */
public final class NbtCompat {
    /** NBTBase tag-type ids used by {@code hasKey(key, type)}. */
    private static final int TAG_STRING = 8;
    private static final int TAG_COMPOUND = 10;
    private static final int TAG_ANY_NUMERIC = 99;

    private NbtCompat() {
    }

    public static NBTTagCompound readCompressed(Path path) throws IOException {
        try (InputStream input = Files.newInputStream(path)) {
            return CompressedStreamTools.readCompressed(input);
        }
    }

    public static void writeCompressed(NBTTagCompound tag, Path path) throws IOException {
        try (OutputStream output = Files.newOutputStream(path)) {
            CompressedStreamTools.writeCompressed(tag, output);
        }
    }

    public static NBTTagCompound getCompoundOrEmpty(NBTTagCompound parent, String key) {
        return parent.hasKey(key, TAG_COMPOUND) ? parent.getCompoundTag(key) : new NBTTagCompound();
    }

    public static int getIntOr(NBTTagCompound tag, String key, int fallback) {
        return tag.hasKey(key, TAG_ANY_NUMERIC) ? tag.getInteger(key) : fallback;
    }

    public static String getStringOr(NBTTagCompound tag, String key, String fallback) {
        return tag.hasKey(key, TAG_STRING) ? tag.getString(key) : fallback;
    }
}
