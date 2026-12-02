package link.sharedworld.host;

import net.minecraft.world.GameType;

public final class SharedWorldPublishedJoinModePolicy {
    private SharedWorldPublishedJoinModePolicy() {
    }


    public static GameType publishGameMode() {
        return null;
    }


    public static GameType forcedGameMode(GameType vanillaForcedGameMode, boolean hostingSharedWorld) {
        if (hostingSharedWorld) {
            return null;
        }
        return vanillaForcedGameMode;
    }
}
