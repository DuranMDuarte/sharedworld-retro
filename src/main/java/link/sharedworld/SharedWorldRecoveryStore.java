package link.sharedworld;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;

public final class SharedWorldRecoveryStore implements SharedWorldSessionCoordinator.RecoveryPersistence {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path file;

    public SharedWorldRecoveryStore() {
        this(link.sharedworld.platform.SharedWorldPlatform.get().configDir().resolve("sharedworld-recovery.json"));
    }

    SharedWorldRecoveryStore(Path file) {
        this.file = file;
    }

    @Override
    public synchronized RecoveryRecord load() {
        if (!Files.exists(this.file)) {
            return null;
        }
        try (Reader reader = Files.newBufferedReader(this.file)) {
            return GSON.fromJson(reader, RecoveryRecord.class);
        } catch (IOException | RuntimeException exception) {
            // A crash mid-write can leave truncated JSON behind; a corrupt
            // record must clear itself instead of crashing every startup.
            clear();
            return null;
        }
    }

    @Override
    public synchronized void save(RecoveryRecord record) throws IOException {
        link.sharedworld.util.AtomicJsonFile.write(this.file, GSON, record);
    }

    @Override
    public synchronized void clear() {
        link.sharedworld.util.AtomicJsonFile.deleteQuietly(this.file);
    }

    public static final class RecoveryRecord {
        private final String worldId;
        private final String worldName;
        private final long runtimeEpoch;
        private final String flowKind;
        private final String previousJoinTarget;
        private final String waiterSessionId;

        public RecoveryRecord(String worldId, String worldName, long runtimeEpoch, String flowKind, String previousJoinTarget, String waiterSessionId) {
            this.worldId = worldId;
            this.worldName = worldName;
            this.runtimeEpoch = runtimeEpoch;
            this.flowKind = flowKind;
            this.previousJoinTarget = previousJoinTarget;
            this.waiterSessionId = waiterSessionId;
        }

        public String worldId() {
            return this.worldId;
        }

        public String worldName() {
            return this.worldName;
        }

        public long runtimeEpoch() {
            return this.runtimeEpoch;
        }

        public String flowKind() {
            return this.flowKind;
        }

        public String previousJoinTarget() {
            return this.previousJoinTarget;
        }

        public String waiterSessionId() {
            return this.waiterSessionId;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            RecoveryRecord other = (RecoveryRecord) o;
            return java.util.Objects.equals(this.worldId, other.worldId) && java.util.Objects.equals(this.worldName, other.worldName) && this.runtimeEpoch == other.runtimeEpoch && java.util.Objects.equals(this.flowKind, other.flowKind) && java.util.Objects.equals(this.previousJoinTarget, other.previousJoinTarget) && java.util.Objects.equals(this.waiterSessionId, other.waiterSessionId);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.worldId, this.worldName, this.runtimeEpoch, this.flowKind, this.previousJoinTarget, this.waiterSessionId);
        }

        @Override
        public String toString() {
            return "RecoveryRecord[" + "worldId=" + this.worldId + ", " + "worldName=" + this.worldName + ", " + "runtimeEpoch=" + this.runtimeEpoch + ", " + "flowKind=" + this.flowKind + ", " + "previousJoinTarget=" + this.previousJoinTarget + ", " + "waiterSessionId=" + this.waiterSessionId + "]";
        }

    
    }
}
