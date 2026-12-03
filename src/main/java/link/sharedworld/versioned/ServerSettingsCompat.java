package link.sharedworld.versioned;

import com.mojang.authlib.GameProfile;
import link.sharedworld.host.SharedWorldGameRule;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;

import java.util.UUID;

/** 1.7.10 server-side settings access (Forge 10.13.x, MCP stable_12 names; UNVERIFIED against real jars). */
public final class ServerSettingsCompat {
    private static final String[] HAS_ENTRY = {"func_152692_d", "hasEntry"};
    private static final String[] REMOVE_ENTRY = {"func_152684_c", "removeEntry"};
    private static final String[] BANNED_PLAYERS = {"func_152608_h", "getBannedPlayers"};
    private static final String[] SET_WHITELIST = {"func_72371_a", "setWhiteListEnabled"};

    /** 1.7.10 has no weather-cycle gamerule; emulated by a tick handler in SharedWorldForgeEvents. */
    private static volatile boolean weatherCycle = true;

    private ServerSettingsCompat() {
    }

    public static boolean weatherCycleEnabled() {
        return weatherCycle;
    }

    private static WorldServer overworld(MinecraftServer server) {
        return server.worldServerForDimension(0);
    }

    public static void setDifficulty(MinecraftServer server, EnumDifficulty difficulty) {
        for (WorldServer world : server.worldServers) {
            if (world == null) {
                continue;
            }
            // vanilla's setDifficultyForAllWorlds: hardcore worlds stay on HARD, and the
            // spawn flags follow the new difficulty (PEACEFUL stops hostile spawning).
            EnumDifficulty effective = world.getWorldInfo().isHardcoreModeEnabled() ? EnumDifficulty.HARD : difficulty;
            world.difficultySetting = effective;
            world.setAllowedSpawnTypes(effective != EnumDifficulty.PEACEFUL, true);
        }
    }

    public static void setDefaultGameMode(MinecraftServer server, WorldSettings.GameType gameType) {
        for (WorldServer world : server.worldServers) {
            if (world != null) {
                world.getWorldInfo().setGameType(gameType);
            }
        }
    }

    /** The difficulty lock was added in 1.9; on 1.7.10 there is nothing to lock. */
    public static void setDifficultyLocked(MinecraftServer server, boolean locked) {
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

    public static WorldSettings.GameType getDefaultGameMode(MinecraftServer server) {
        return overworld(server).getWorldInfo().getGameType();
    }

    public static EnumDifficulty getDifficulty(MinecraftServer server) {
        return overworld(server).difficultySetting;
    }

    public static boolean getGameRule(MinecraftServer server, SharedWorldGameRule rule) {
        switch (rule) {
            case PVP:
                return server.isPVPEnabled();
            case WEATHER_CYCLE:
                return weatherCycle;
            default:
                return overworld(server).getGameRules().getGameRuleBooleanValue(ruleName(rule));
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
        Object bans = Reflect.call(server.getConfigurationManager(), BANNED_PLAYERS);
        if (Boolean.TRUE.equals(Reflect.call(bans, HAS_ENTRY, profile))) {
            Reflect.call(bans, REMOVE_ENTRY, profile);
        }
    }

    public static void forceWhitelistOff(MinecraftServer server) {
        Reflect.call(server.getConfigurationManager(), SET_WHITELIST, Boolean.FALSE);
    }
}
