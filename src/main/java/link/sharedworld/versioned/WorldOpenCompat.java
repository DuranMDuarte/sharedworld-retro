package link.sharedworld.versioned;

import net.minecraft.client.Minecraft;

/** Opens a world that already exists on disk. {@code levelId} is the (possibly ../-relative) saves folder name. */
public final class WorldOpenCompat {
    private WorldOpenCompat() {
    }

    public static void openExistingWorld(Minecraft minecraft, String levelId, Runnable onCancel) {
        // null WorldSettings = load existing; the display name is read from level.dat by the server.
        minecraft.launchIntegratedServer(levelId, levelId, null);
    }
}
