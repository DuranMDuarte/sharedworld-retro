package link.sharedworld.host;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldSettings;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Read-side twin of WorldSettingsApplier: snapshots the managed gamerules
 * from a running integrated server through the per-version
 * ServerSettingsCompat seam, keyed by SharedWorldGameRule ids (the wire
 * vocabulary). Used by the host to detect in-game /gamerule changes worth
 * persisting to the backend.
 */
public final class WorldSettingsReader {
    private WorldSettingsReader() {
    }

    /**
     * One atomic server-thread read of everything the host persists:
     * the managed gamerules plus the current difficulty (0.3.0; in-game
     * /difficulty persists like /gamerule does). A null difficulty means
     * "unknown, report nothing for it".
     */
    public static final class Snapshot {
        private final Map<String, Boolean> gamerules;
        private final String difficulty;
        private final String defaultGameMode;

        public Snapshot(Map<String, Boolean> gamerules, String difficulty, String defaultGameMode) {
            this.gamerules = gamerules;
            this.difficulty = difficulty;
            this.defaultGameMode = defaultGameMode;
        }

        public Map<String, Boolean> gamerules() {
            return this.gamerules;
        }

        public String difficulty() {
            return this.difficulty;
        }

        public String defaultGameMode() {
            return this.defaultGameMode;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            Snapshot other = (Snapshot) o;
            return java.util.Objects.equals(this.gamerules, other.gamerules) && java.util.Objects.equals(this.difficulty, other.difficulty) && java.util.Objects.equals(this.defaultGameMode, other.defaultGameMode);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.gamerules, this.difficulty, this.defaultGameMode);
        }

        @Override
        public String toString() {
            return "Snapshot[" + "gamerules=" + this.gamerules + ", " + "difficulty=" + this.difficulty + ", " + "defaultGameMode=" + this.defaultGameMode + "]";
        }

    
    }

    /** Must run on the server thread (callers wrap in ServerTaskCompat.run). */
    public static Snapshot readSnapshot(MinecraftServer server) {
        return new Snapshot(readGameRules(server), readDifficultyId(server), readDefaultGameModeId(server));
    }

    /** Must run on the server thread (callers wrap in ServerTaskCompat.run). */
    public static Map<String, Boolean> readGameRules(MinecraftServer server) {
        Map<String, Boolean> values = new LinkedHashMap<>();
        if (server == null) {
            return values;
        }
        for (SharedWorldGameRule rule : SharedWorldGameRule.values()) {
            values.put(rule.id(), link.sharedworld.versioned.ServerSettingsCompat.getGameRule(server, rule));
        }
        return values;
    }

    /** The settings-vocabulary game mode id, or null when unavailable/unmanaged. */
    static String readDefaultGameModeId(MinecraftServer server) {
        if (server == null) {
            return null;
        }
        WorldSettings.GameType mode = link.sharedworld.versioned.ServerSettingsCompat.getDefaultGameMode(server);
        if (mode == null) {
            return null;
        }
        switch (mode) {
            case SURVIVAL: return "survival";
            case CREATIVE: return "creative";
            case ADVENTURE: return "adventure";
            // NOT_SET is not a managed value; report nothing rather than
            // an id the backend would reject.
            default: return null;
        }
    }

    /** The settings-vocabulary difficulty id, or null when unavailable. */
    static String readDifficultyId(MinecraftServer server) {
        if (server == null) {
            return null;
        }
        net.minecraft.world.EnumDifficulty difficulty = link.sharedworld.versioned.ServerSettingsCompat.getDifficulty(server);
        return difficulty == null ? null : difficulty.name().toLowerCase(java.util.Locale.ROOT);
    }
}
