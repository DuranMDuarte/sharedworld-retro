package link.sharedworld.versioned;

import link.sharedworld.integration.SharedWorldJoinIdentity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.ServerData;

/** 1.12.2 server-connect entry point: GuiConnecting(parent, mc, ServerData). */
public final class ConnectCompat {
    private ConnectCompat() {
    }

    public static void startConnecting(GuiScreen parent, Minecraft minecraft, String target, String worldId, String worldName) {
        // ServerData's name is the stable per-world identity (mods key per-server data on it);
        // its ip is the real, changing join target that GuiConnecting dials.
        String identity = SharedWorldJoinIdentity.serverAddress(worldId);
        ServerData serverData = new ServerData(identity, target, false);
        minecraft.displayGuiScreen(new GuiConnecting(parent, minecraft, serverData));
    }
}
