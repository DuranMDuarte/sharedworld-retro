package link.sharedworld.host;

import net.minecraft.world.WorldSettings;

public final class SharedWorldPublishedJoinModePolicy {
    private SharedWorldPublishedJoinModePolicy() {
    }


    public static WorldSettings.GameType publishGameMode() {
        return null;
    }


    public static WorldSettings.GameType forcedGameMode(WorldSettings.GameType vanillaForcedGameMode, boolean hostingSharedWorld) {
        if (hostingSharedWorld) {
            return null;
        }
        return vanillaForcedGameMode;
    }
}
