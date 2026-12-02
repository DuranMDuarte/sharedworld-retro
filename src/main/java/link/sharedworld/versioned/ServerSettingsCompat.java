package link.sharedworld.versioned;

import link.sharedworld.host.SharedWorldGameRule;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.GameType;
import net.minecraft.world.World;
import com.mojang.authlib.GameProfile;

import java.util.UUID;

/** 1.12.2 server-side settings access (Forge, MCP stable_39 names; UNVERIFIED against real jars). */
public final class ServerSettingsCompat {
    /** 1.12.2 has no weather-cycle gamerule; emulated by a tick handler in the mod entrypoint. */
    private static volatile boolean weatherCycle = true;

    private ServerSettingsCompat() {
    }

    public static boolean weatherCycleEnabled() {
        return weatherCycle;
    }

    private static World overworld(MinecraftServer server) {
        return server.getWorld(0);
    }

    public static void setDifficulty(MinecraftServer server, EnumDifficulty difficulty) {
        server.setDifficultyForAllWorlds(difficulty);
    }

    public static void setDefaultGameMode(MinecraftServer server, GameType gameType) {
        for (World world : server.worlds) {
            if (world != null) {
                world.getWorldInfo().setGameType(gameType);
            }
        }
    }

    public static void setDifficultyLocked(MinecraftServer server, boolean locked) {
        for (World world : server.worlds) {
            if (world != null) {
                world.getWorldInfo().setDifficultyLocked(locked);
            }
        }
    }

    public static void setGameRule(MinecraftServer server, SharedWorldGameRule rule, boolean value) {
        switch (rule) {
            case PVP:
                server.setAllowPvp(value);
                return;
            case WEATHER_CYCLE:
                weatherCycle = value;
                return;
            default:
                overworld(server).getGameRules().setOrCreateGameRule(ruleName(rule), Boolean.toString(value));
        }
    }

    public static GameType getDefaultGameMode(MinecraftServer server) {
        return overworld(server).getWorldInfo().getGameType();
    }

    public static EnumDifficulty getDifficulty(MinecraftServer server) {
        return overworld(server).getDifficulty();
    }

    public static boolean getGameRule(MinecraftServer server, SharedWorldGameRule rule) {
        switch (rule) {
            case PVP:
                return server.isPVPEnabled();
            case WEATHER_CYCLE:
                return weatherCycle;
            default:
                return overworld(server).getGameRules().getBoolean(ruleName(rule));
        }
    }

    private static String ruleName(SharedWorldGameRule rule) {
        switch (rule) {
            case KEEP_INVENTORY: return "keepInventory";
            case MOB_GRIEFING: return "mobGriefing";
            case DAYLIGHT_CYCLE: return "doDaylightCycle";
            default: throw new IllegalArgumentException(rule.name());
        }
    }

    public static String profileDisplayName(Object banTarget) {
        if (banTarget instanceof GameProfile) {
            String name = ((GameProfile) banTarget).getName();
            return name == null ? "" : name;
        }
        return String.valueOf(banTarget);
    }

    public static void pruneLocalBan(MinecraftServer server, UUID playerUuid, String playerName) {
        GameProfile profile = new GameProfile(playerUuid, playerName);
        if (server.getPlayerList().getBannedPlayers().isBanned(profile)) {
            server.getPlayerList().getBannedPlayers().removeEntry(profile);
        }
    }

    public static void forceWhitelistOff(MinecraftServer server) {
        server.getPlayerList().setWhiteListEnabled(false);
    }
}
