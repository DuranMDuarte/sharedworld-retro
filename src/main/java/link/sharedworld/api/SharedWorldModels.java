package link.sharedworld.api;

import java.util.List;
import java.util.Map;

public final class SharedWorldModels {
    private SharedWorldModels() {
    }

    public static final class AuthChallengeDto {
        private final String serverId;
        private final String expiresAt;

        public AuthChallengeDto(String serverId, String expiresAt) {
            this.serverId = serverId;
            this.expiresAt = expiresAt;
        }

        public String serverId() {
            return this.serverId;
        }

        public String expiresAt() {
            return this.expiresAt;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            AuthChallengeDto other = (AuthChallengeDto) o;
            return java.util.Objects.equals(this.serverId, other.serverId) && java.util.Objects.equals(this.expiresAt, other.expiresAt);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.serverId, this.expiresAt);
        }

        @Override
        public String toString() {
            return "AuthChallengeDto[" + "serverId=" + this.serverId + ", " + "expiresAt=" + this.expiresAt + "]";
        }

    
    }

    public static final class SessionTokenDto {
        private final String token;
        private final String playerUuid;
        private final String playerName;
        private final String expiresAt;

        public SessionTokenDto(String token, String playerUuid, String playerName, String expiresAt) {
            this.token = token;
            this.playerUuid = playerUuid;
            this.playerName = playerName;
            this.expiresAt = expiresAt;
        }

        public String token() {
            return this.token;
        }

        public String playerUuid() {
            return this.playerUuid;
        }

        public String playerName() {
            return this.playerName;
        }

        public String expiresAt() {
            return this.expiresAt;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            SessionTokenDto other = (SessionTokenDto) o;
            return java.util.Objects.equals(this.token, other.token) && java.util.Objects.equals(this.playerUuid, other.playerUuid) && java.util.Objects.equals(this.playerName, other.playerName) && java.util.Objects.equals(this.expiresAt, other.expiresAt);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.token, this.playerUuid, this.playerName, this.expiresAt);
        }

        @Override
        public String toString() {
            return "SessionTokenDto[" + "token=" + this.token + ", " + "playerUuid=" + this.playerUuid + ", " + "playerName=" + this.playerName + ", " + "expiresAt=" + this.expiresAt + "]";
        }

    
    }

    public static final class DevSessionTokenDto {
        private final String token;
        private final String playerUuid;
        private final String playerName;
        private final String expiresAt;
        private final boolean allowInsecureE4mc;

        public DevSessionTokenDto(String token, String playerUuid, String playerName, String expiresAt, boolean allowInsecureE4mc) {
            this.token = token;
            this.playerUuid = playerUuid;
            this.playerName = playerName;
            this.expiresAt = expiresAt;
            this.allowInsecureE4mc = allowInsecureE4mc;
        }

        public String token() {
            return this.token;
        }

        public String playerUuid() {
            return this.playerUuid;
        }

        public String playerName() {
            return this.playerName;
        }

        public String expiresAt() {
            return this.expiresAt;
        }

        public boolean allowInsecureE4mc() {
            return this.allowInsecureE4mc;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            DevSessionTokenDto other = (DevSessionTokenDto) o;
            return java.util.Objects.equals(this.token, other.token) && java.util.Objects.equals(this.playerUuid, other.playerUuid) && java.util.Objects.equals(this.playerName, other.playerName) && java.util.Objects.equals(this.expiresAt, other.expiresAt) && this.allowInsecureE4mc == other.allowInsecureE4mc;
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.token, this.playerUuid, this.playerName, this.expiresAt, this.allowInsecureE4mc);
        }

        @Override
        public String toString() {
            return "DevSessionTokenDto[" + "token=" + this.token + ", " + "playerUuid=" + this.playerUuid + ", " + "playerName=" + this.playerName + ", " + "expiresAt=" + this.expiresAt + ", " + "allowInsecureE4mc=" + this.allowInsecureE4mc + "]";
        }

        public SessionTokenDto sessionToken() {
            return new SessionTokenDto(this.token, this.playerUuid, this.playerName, this.expiresAt);
        }
    
    }

    public static final class WorldSummaryDto {
        private final String id;
        private final String slug;
        private final String name;
        private final String ownerUuid;
        private final String motd;
        private final String customIconStorageKey;
        private final SignedBlobUrlDto customIconDownload;
        private final int memberCount;
        private final String status;
        private final String lastSnapshotId;
        private final String lastSnapshotAt;
        private final String activeHostUuid;
        private final String activeHostPlayerName;
        private final String activeJoinTarget;
        private final int onlinePlayerCount;
        private final String[] onlinePlayerNames;
        private final String storageProvider;
        private final boolean storageLinked;
        private final String storageAccountEmail;
        private final Integer lastSnapshotDataVersion;
        private final String lastSnapshotMinecraftVersion;

        public WorldSummaryDto(String id, String slug, String name, String ownerUuid, String motd, String customIconStorageKey, SignedBlobUrlDto customIconDownload, int memberCount, String status, String lastSnapshotId, String lastSnapshotAt, String activeHostUuid, String activeHostPlayerName, String activeJoinTarget, int onlinePlayerCount, String[] onlinePlayerNames, String storageProvider, boolean storageLinked, String storageAccountEmail, Integer lastSnapshotDataVersion, String lastSnapshotMinecraftVersion) {
            this.id = id;
            this.slug = slug;
            this.name = name;
            this.ownerUuid = ownerUuid;
            this.motd = motd;
            this.customIconStorageKey = customIconStorageKey;
            this.customIconDownload = customIconDownload;
            this.memberCount = memberCount;
            this.status = status;
            this.lastSnapshotId = lastSnapshotId;
            this.lastSnapshotAt = lastSnapshotAt;
            this.activeHostUuid = activeHostUuid;
            this.activeHostPlayerName = activeHostPlayerName;
            this.activeJoinTarget = activeJoinTarget;
            this.onlinePlayerCount = onlinePlayerCount;
            this.onlinePlayerNames = onlinePlayerNames;
            this.storageProvider = storageProvider;
            this.storageLinked = storageLinked;
            this.storageAccountEmail = storageAccountEmail;
            this.lastSnapshotDataVersion = lastSnapshotDataVersion;
            this.lastSnapshotMinecraftVersion = lastSnapshotMinecraftVersion;
        }

        public String id() {
            return this.id;
        }

        public String slug() {
            return this.slug;
        }

        public String name() {
            return this.name;
        }

        public String ownerUuid() {
            return this.ownerUuid;
        }

        public String motd() {
            return this.motd;
        }

        public String customIconStorageKey() {
            return this.customIconStorageKey;
        }

        public SignedBlobUrlDto customIconDownload() {
            return this.customIconDownload;
        }

        public int memberCount() {
            return this.memberCount;
        }

        public String status() {
            return this.status;
        }

        public String lastSnapshotId() {
            return this.lastSnapshotId;
        }

        public String lastSnapshotAt() {
            return this.lastSnapshotAt;
        }

        public String activeHostUuid() {
            return this.activeHostUuid;
        }

        public String activeHostPlayerName() {
            return this.activeHostPlayerName;
        }

        public String activeJoinTarget() {
            return this.activeJoinTarget;
        }

        public int onlinePlayerCount() {
            return this.onlinePlayerCount;
        }

        public String[] onlinePlayerNames() {
            return this.onlinePlayerNames;
        }

        public String storageProvider() {
            return this.storageProvider;
        }

        public boolean storageLinked() {
            return this.storageLinked;
        }

        public String storageAccountEmail() {
            return this.storageAccountEmail;
        }

        public Integer lastSnapshotDataVersion() {
            return this.lastSnapshotDataVersion;
        }

        public String lastSnapshotMinecraftVersion() {
            return this.lastSnapshotMinecraftVersion;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            WorldSummaryDto other = (WorldSummaryDto) o;
            return java.util.Objects.equals(this.id, other.id) && java.util.Objects.equals(this.slug, other.slug) && java.util.Objects.equals(this.name, other.name) && java.util.Objects.equals(this.ownerUuid, other.ownerUuid) && java.util.Objects.equals(this.motd, other.motd) && java.util.Objects.equals(this.customIconStorageKey, other.customIconStorageKey) && java.util.Objects.equals(this.customIconDownload, other.customIconDownload) && this.memberCount == other.memberCount && java.util.Objects.equals(this.status, other.status) && java.util.Objects.equals(this.lastSnapshotId, other.lastSnapshotId) && java.util.Objects.equals(this.lastSnapshotAt, other.lastSnapshotAt) && java.util.Objects.equals(this.activeHostUuid, other.activeHostUuid) && java.util.Objects.equals(this.activeHostPlayerName, other.activeHostPlayerName) && java.util.Objects.equals(this.activeJoinTarget, other.activeJoinTarget) && this.onlinePlayerCount == other.onlinePlayerCount && java.util.Objects.equals(this.onlinePlayerNames, other.onlinePlayerNames) && java.util.Objects.equals(this.storageProvider, other.storageProvider) && this.storageLinked == other.storageLinked && java.util.Objects.equals(this.storageAccountEmail, other.storageAccountEmail) && java.util.Objects.equals(this.lastSnapshotDataVersion, other.lastSnapshotDataVersion) && java.util.Objects.equals(this.lastSnapshotMinecraftVersion, other.lastSnapshotMinecraftVersion);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.id, this.slug, this.name, this.ownerUuid, this.motd, this.customIconStorageKey, this.customIconDownload, this.memberCount, this.status, this.lastSnapshotId, this.lastSnapshotAt, this.activeHostUuid, this.activeHostPlayerName, this.activeJoinTarget, this.onlinePlayerCount, this.onlinePlayerNames, this.storageProvider, this.storageLinked, this.storageAccountEmail, this.lastSnapshotDataVersion, this.lastSnapshotMinecraftVersion);
        }

        @Override
        public String toString() {
            return "WorldSummaryDto[" + "id=" + this.id + ", " + "slug=" + this.slug + ", " + "name=" + this.name + ", " + "ownerUuid=" + this.ownerUuid + ", " + "motd=" + this.motd + ", " + "customIconStorageKey=" + this.customIconStorageKey + ", " + "customIconDownload=" + this.customIconDownload + ", " + "memberCount=" + this.memberCount + ", " + "status=" + this.status + ", " + "lastSnapshotId=" + this.lastSnapshotId + ", " + "lastSnapshotAt=" + this.lastSnapshotAt + ", " + "activeHostUuid=" + this.activeHostUuid + ", " + "activeHostPlayerName=" + this.activeHostPlayerName + ", " + "activeJoinTarget=" + this.activeJoinTarget + ", " + "onlinePlayerCount=" + this.onlinePlayerCount + ", " + "onlinePlayerNames=" + this.onlinePlayerNames + ", " + "storageProvider=" + this.storageProvider + ", " + "storageLinked=" + this.storageLinked + ", " + "storageAccountEmail=" + this.storageAccountEmail + ", " + "lastSnapshotDataVersion=" + this.lastSnapshotDataVersion + ", " + "lastSnapshotMinecraftVersion=" + this.lastSnapshotMinecraftVersion + "]";
        }

        /** Pre-guardrail arity: callers without version knowledge leave both fields null. */
        public WorldSummaryDto(
                String id,
                String slug,
                String name,
                String ownerUuid,
                String motd,
                String customIconStorageKey,
                SignedBlobUrlDto customIconDownload,
                int memberCount,
                String status,
                String lastSnapshotId,
                String lastSnapshotAt,
                String activeHostUuid,
                String activeHostPlayerName,
                String activeJoinTarget,
                int onlinePlayerCount,
                String[] onlinePlayerNames,
                String storageProvider,
                boolean storageLinked,
                String storageAccountEmail
        ) {
            this(id, slug, name, ownerUuid, motd, customIconStorageKey, customIconDownload, memberCount, status,
                    lastSnapshotId, lastSnapshotAt, activeHostUuid, activeHostPlayerName, activeJoinTarget,
                    onlinePlayerCount, onlinePlayerNames, storageProvider, storageLinked, storageAccountEmail,
                    null, null);
        }
    
    }

    public static final class WorldMembershipDto {
        private final String worldId;
        private final String playerUuid;
        private final String playerName;
        private final String role;
        private final String joinedAt;
        private final String deletedAt;
        private final boolean canUseCommands;

        public WorldMembershipDto(String worldId, String playerUuid, String playerName, String role, String joinedAt, String deletedAt, boolean canUseCommands) {
            this.worldId = worldId;
            this.playerUuid = playerUuid;
            this.playerName = playerName;
            this.role = role;
            this.joinedAt = joinedAt;
            this.deletedAt = deletedAt;
            this.canUseCommands = canUseCommands;
        }

        public String worldId() {
            return this.worldId;
        }

        public String playerUuid() {
            return this.playerUuid;
        }

        public String playerName() {
            return this.playerName;
        }

        public String role() {
            return this.role;
        }

        public String joinedAt() {
            return this.joinedAt;
        }

        public String deletedAt() {
            return this.deletedAt;
        }

        public boolean canUseCommands() {
            return this.canUseCommands;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            WorldMembershipDto other = (WorldMembershipDto) o;
            return java.util.Objects.equals(this.worldId, other.worldId) && java.util.Objects.equals(this.playerUuid, other.playerUuid) && java.util.Objects.equals(this.playerName, other.playerName) && java.util.Objects.equals(this.role, other.role) && java.util.Objects.equals(this.joinedAt, other.joinedAt) && java.util.Objects.equals(this.deletedAt, other.deletedAt) && this.canUseCommands == other.canUseCommands;
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.worldId, this.playerUuid, this.playerName, this.role, this.joinedAt, this.deletedAt, this.canUseCommands);
        }

        @Override
        public String toString() {
            return "WorldMembershipDto[" + "worldId=" + this.worldId + ", " + "playerUuid=" + this.playerUuid + ", " + "playerName=" + this.playerName + ", " + "role=" + this.role + ", " + "joinedAt=" + this.joinedAt + ", " + "deletedAt=" + this.deletedAt + ", " + "canUseCommands=" + this.canUseCommands + "]";
        }

    
    }

    public static final class WorldDetailsDto {
        private final String id;
        private final String slug;
        private final String name;
        private final String ownerUuid;
        private final String motd;
        private final String customIconStorageKey;
        private final SignedBlobUrlDto customIconDownload;
        private final int memberCount;
        private final String status;
        private final String lastSnapshotId;
        private final String lastSnapshotAt;
        private final String activeHostUuid;
        private final String activeHostPlayerName;
        private final String activeJoinTarget;
        private final int onlinePlayerCount;
        private final String[] onlinePlayerNames;
        private final String storageProvider;
        private final boolean storageLinked;
        private final String storageAccountEmail;
        private final WorldMembershipDto membership;
        private final WorldMembershipDto[] memberships;
        private final StorageUsageSummaryDto storageUsage;
        private final InviteCodeDto activeInviteCode;
        private final WorldSettingsDto settings;
        private final Long settingsRevision;

        public WorldDetailsDto(String id, String slug, String name, String ownerUuid, String motd, String customIconStorageKey, SignedBlobUrlDto customIconDownload, int memberCount, String status, String lastSnapshotId, String lastSnapshotAt, String activeHostUuid, String activeHostPlayerName, String activeJoinTarget, int onlinePlayerCount, String[] onlinePlayerNames, String storageProvider, boolean storageLinked, String storageAccountEmail, WorldMembershipDto membership, WorldMembershipDto[] memberships, StorageUsageSummaryDto storageUsage, InviteCodeDto activeInviteCode, WorldSettingsDto settings, Long settingsRevision) {
            this.id = id;
            this.slug = slug;
            this.name = name;
            this.ownerUuid = ownerUuid;
            this.motd = motd;
            this.customIconStorageKey = customIconStorageKey;
            this.customIconDownload = customIconDownload;
            this.memberCount = memberCount;
            this.status = status;
            this.lastSnapshotId = lastSnapshotId;
            this.lastSnapshotAt = lastSnapshotAt;
            this.activeHostUuid = activeHostUuid;
            this.activeHostPlayerName = activeHostPlayerName;
            this.activeJoinTarget = activeJoinTarget;
            this.onlinePlayerCount = onlinePlayerCount;
            this.onlinePlayerNames = onlinePlayerNames;
            this.storageProvider = storageProvider;
            this.storageLinked = storageLinked;
            this.storageAccountEmail = storageAccountEmail;
            this.membership = membership;
            this.memberships = memberships;
            this.storageUsage = storageUsage;
            this.activeInviteCode = activeInviteCode;
            this.settings = settings;
            this.settingsRevision = settingsRevision;
        }

        public String id() {
            return this.id;
        }

        public String slug() {
            return this.slug;
        }

        public String name() {
            return this.name;
        }

        public String ownerUuid() {
            return this.ownerUuid;
        }

        public String motd() {
            return this.motd;
        }

        public String customIconStorageKey() {
            return this.customIconStorageKey;
        }

        public SignedBlobUrlDto customIconDownload() {
            return this.customIconDownload;
        }

        public int memberCount() {
            return this.memberCount;
        }

        public String status() {
            return this.status;
        }

        public String lastSnapshotId() {
            return this.lastSnapshotId;
        }

        public String lastSnapshotAt() {
            return this.lastSnapshotAt;
        }

        public String activeHostUuid() {
            return this.activeHostUuid;
        }

        public String activeHostPlayerName() {
            return this.activeHostPlayerName;
        }

        public String activeJoinTarget() {
            return this.activeJoinTarget;
        }

        public int onlinePlayerCount() {
            return this.onlinePlayerCount;
        }

        public String[] onlinePlayerNames() {
            return this.onlinePlayerNames;
        }

        public String storageProvider() {
            return this.storageProvider;
        }

        public boolean storageLinked() {
            return this.storageLinked;
        }

        public String storageAccountEmail() {
            return this.storageAccountEmail;
        }

        public WorldMembershipDto membership() {
            return this.membership;
        }

        public WorldMembershipDto[] memberships() {
            return this.memberships;
        }

        public StorageUsageSummaryDto storageUsage() {
            return this.storageUsage;
        }

        public InviteCodeDto activeInviteCode() {
            return this.activeInviteCode;
        }

        public WorldSettingsDto settings() {
            return this.settings;
        }

        public Long settingsRevision() {
            return this.settingsRevision;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            WorldDetailsDto other = (WorldDetailsDto) o;
            return java.util.Objects.equals(this.id, other.id) && java.util.Objects.equals(this.slug, other.slug) && java.util.Objects.equals(this.name, other.name) && java.util.Objects.equals(this.ownerUuid, other.ownerUuid) && java.util.Objects.equals(this.motd, other.motd) && java.util.Objects.equals(this.customIconStorageKey, other.customIconStorageKey) && java.util.Objects.equals(this.customIconDownload, other.customIconDownload) && this.memberCount == other.memberCount && java.util.Objects.equals(this.status, other.status) && java.util.Objects.equals(this.lastSnapshotId, other.lastSnapshotId) && java.util.Objects.equals(this.lastSnapshotAt, other.lastSnapshotAt) && java.util.Objects.equals(this.activeHostUuid, other.activeHostUuid) && java.util.Objects.equals(this.activeHostPlayerName, other.activeHostPlayerName) && java.util.Objects.equals(this.activeJoinTarget, other.activeJoinTarget) && this.onlinePlayerCount == other.onlinePlayerCount && java.util.Objects.equals(this.onlinePlayerNames, other.onlinePlayerNames) && java.util.Objects.equals(this.storageProvider, other.storageProvider) && this.storageLinked == other.storageLinked && java.util.Objects.equals(this.storageAccountEmail, other.storageAccountEmail) && java.util.Objects.equals(this.membership, other.membership) && java.util.Objects.equals(this.memberships, other.memberships) && java.util.Objects.equals(this.storageUsage, other.storageUsage) && java.util.Objects.equals(this.activeInviteCode, other.activeInviteCode) && java.util.Objects.equals(this.settings, other.settings) && java.util.Objects.equals(this.settingsRevision, other.settingsRevision);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.id, this.slug, this.name, this.ownerUuid, this.motd, this.customIconStorageKey, this.customIconDownload, this.memberCount, this.status, this.lastSnapshotId, this.lastSnapshotAt, this.activeHostUuid, this.activeHostPlayerName, this.activeJoinTarget, this.onlinePlayerCount, this.onlinePlayerNames, this.storageProvider, this.storageLinked, this.storageAccountEmail, this.membership, this.memberships, this.storageUsage, this.activeInviteCode, this.settings, this.settingsRevision);
        }

        @Override
        public String toString() {
            return "WorldDetailsDto[" + "id=" + this.id + ", " + "slug=" + this.slug + ", " + "name=" + this.name + ", " + "ownerUuid=" + this.ownerUuid + ", " + "motd=" + this.motd + ", " + "customIconStorageKey=" + this.customIconStorageKey + ", " + "customIconDownload=" + this.customIconDownload + ", " + "memberCount=" + this.memberCount + ", " + "status=" + this.status + ", " + "lastSnapshotId=" + this.lastSnapshotId + ", " + "lastSnapshotAt=" + this.lastSnapshotAt + ", " + "activeHostUuid=" + this.activeHostUuid + ", " + "activeHostPlayerName=" + this.activeHostPlayerName + ", " + "activeJoinTarget=" + this.activeJoinTarget + ", " + "onlinePlayerCount=" + this.onlinePlayerCount + ", " + "onlinePlayerNames=" + this.onlinePlayerNames + ", " + "storageProvider=" + this.storageProvider + ", " + "storageLinked=" + this.storageLinked + ", " + "storageAccountEmail=" + this.storageAccountEmail + ", " + "membership=" + this.membership + ", " + "memberships=" + this.memberships + ", " + "storageUsage=" + this.storageUsage + ", " + "activeInviteCode=" + this.activeInviteCode + ", " + "settings=" + this.settings + ", " + "settingsRevision=" + this.settingsRevision + "]";
        }

        /** Pre-settings arity: callers without settings knowledge leave both fields null. */
        public WorldDetailsDto(
                String id,
                String slug,
                String name,
                String ownerUuid,
                String motd,
                String customIconStorageKey,
                SignedBlobUrlDto customIconDownload,
                int memberCount,
                String status,
                String lastSnapshotId,
                String lastSnapshotAt,
                String activeHostUuid,
                String activeHostPlayerName,
                String activeJoinTarget,
                int onlinePlayerCount,
                String[] onlinePlayerNames,
                String storageProvider,
                boolean storageLinked,
                String storageAccountEmail,
                WorldMembershipDto membership,
                WorldMembershipDto[] memberships,
                StorageUsageSummaryDto storageUsage,
                InviteCodeDto activeInviteCode
        ) {
            this(id, slug, name, ownerUuid, motd, customIconStorageKey, customIconDownload, memberCount, status,
                    lastSnapshotId, lastSnapshotAt, activeHostUuid, activeHostPlayerName, activeJoinTarget,
                    onlinePlayerCount, onlinePlayerNames, storageProvider, storageLinked, storageAccountEmail,
                    membership, memberships, storageUsage, activeInviteCode, null, null);
        }
    
    }

    public static final class CreateWorldResultDto {
        private final WorldDetailsDto world;
        private final HostAssignmentDto initialUploadAssignment;

        public CreateWorldResultDto(WorldDetailsDto world, HostAssignmentDto initialUploadAssignment) {
            this.world = world;
            this.initialUploadAssignment = initialUploadAssignment;
        }

        public WorldDetailsDto world() {
            return this.world;
        }

        public HostAssignmentDto initialUploadAssignment() {
            return this.initialUploadAssignment;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            CreateWorldResultDto other = (CreateWorldResultDto) o;
            return java.util.Objects.equals(this.world, other.world) && java.util.Objects.equals(this.initialUploadAssignment, other.initialUploadAssignment);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.world, this.initialUploadAssignment);
        }

        @Override
        public String toString() {
            return "CreateWorldResultDto[" + "world=" + this.world + ", " + "initialUploadAssignment=" + this.initialUploadAssignment + "]";
        }

    
    }

    /** Summary view of freshly fetched details, for screens that take the list row shape. */
    public static WorldSummaryDto summaryOf(WorldDetailsDto details) {
        return new WorldSummaryDto(
                details.id(),
                details.slug(),
                details.name(),
                details.ownerUuid(),
                details.motd(),
                details.customIconStorageKey(),
                details.customIconDownload(),
                details.memberCount(),
                details.status(),
                details.lastSnapshotId(),
                details.lastSnapshotAt(),
                details.activeHostUuid(),
                details.activeHostPlayerName(),
                details.activeJoinTarget(),
                details.onlinePlayerCount(),
                details.onlinePlayerNames(),
                details.storageProvider(),
                details.storageLinked(),
                details.storageAccountEmail(),
                null,
                null
        );
    }

    public static final class ImportedWorldSourceDto {
        private final String type;
        private final String id;
        private final String name;

        public ImportedWorldSourceDto(String type, String id, String name) {
            this.type = type;
            this.id = id;
            this.name = name;
        }

        public String type() {
            return this.type;
        }

        public String id() {
            return this.id;
        }

        public String name() {
            return this.name;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            ImportedWorldSourceDto other = (ImportedWorldSourceDto) o;
            return java.util.Objects.equals(this.type, other.type) && java.util.Objects.equals(this.id, other.id) && java.util.Objects.equals(this.name, other.name);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.type, this.id, this.name);
        }

        @Override
        public String toString() {
            return "ImportedWorldSourceDto[" + "type=" + this.type + ", " + "id=" + this.id + ", " + "name=" + this.name + "]";
        }

    
    }

    public static final class StorageLinkSessionDto {
        private final String id;
        private final String provider;
        private final String status;
        private final String authUrl;
        private final String expiresAt;
        private final String linkedAccountEmail;
        private final String errorMessage;

        public StorageLinkSessionDto(String id, String provider, String status, String authUrl, String expiresAt, String linkedAccountEmail, String errorMessage) {
            this.id = id;
            this.provider = provider;
            this.status = status;
            this.authUrl = authUrl;
            this.expiresAt = expiresAt;
            this.linkedAccountEmail = linkedAccountEmail;
            this.errorMessage = errorMessage;
        }

        public String id() {
            return this.id;
        }

        public String provider() {
            return this.provider;
        }

        public String status() {
            return this.status;
        }

        public String authUrl() {
            return this.authUrl;
        }

        public String expiresAt() {
            return this.expiresAt;
        }

        public String linkedAccountEmail() {
            return this.linkedAccountEmail;
        }

        public String errorMessage() {
            return this.errorMessage;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            StorageLinkSessionDto other = (StorageLinkSessionDto) o;
            return java.util.Objects.equals(this.id, other.id) && java.util.Objects.equals(this.provider, other.provider) && java.util.Objects.equals(this.status, other.status) && java.util.Objects.equals(this.authUrl, other.authUrl) && java.util.Objects.equals(this.expiresAt, other.expiresAt) && java.util.Objects.equals(this.linkedAccountEmail, other.linkedAccountEmail) && java.util.Objects.equals(this.errorMessage, other.errorMessage);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.id, this.provider, this.status, this.authUrl, this.expiresAt, this.linkedAccountEmail, this.errorMessage);
        }

        @Override
        public String toString() {
            return "StorageLinkSessionDto[" + "id=" + this.id + ", " + "provider=" + this.provider + ", " + "status=" + this.status + ", " + "authUrl=" + this.authUrl + ", " + "expiresAt=" + this.expiresAt + ", " + "linkedAccountEmail=" + this.linkedAccountEmail + ", " + "errorMessage=" + this.errorMessage + "]";
        }

    
    }

    /**
     * Owner-chosen world settings. Absent fields mean "no override". The
     * gamerule keys are the backend's version-independent ids (see
     * link.sharedworld.host.SharedWorldGameRule).
     */
    public static final class WorldSettingsDto {
        private final String difficulty;
        private final String defaultGameMode;
        private final java.util.Map<String, Boolean> gamerules;
        private final Integer maxBackups;

        public WorldSettingsDto(String difficulty, String defaultGameMode, java.util.Map<String, Boolean> gamerules, Integer maxBackups) {
            this.difficulty = difficulty;
            this.defaultGameMode = defaultGameMode;
            this.gamerules = gamerules;
            this.maxBackups = maxBackups;
        }

        public String difficulty() {
            return this.difficulty;
        }

        public String defaultGameMode() {
            return this.defaultGameMode;
        }

        public java.util.Map<String, Boolean> gamerules() {
            return this.gamerules;
        }

        public Integer maxBackups() {
            return this.maxBackups;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            WorldSettingsDto other = (WorldSettingsDto) o;
            return java.util.Objects.equals(this.difficulty, other.difficulty) && java.util.Objects.equals(this.defaultGameMode, other.defaultGameMode) && java.util.Objects.equals(this.gamerules, other.gamerules) && java.util.Objects.equals(this.maxBackups, other.maxBackups);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.difficulty, this.defaultGameMode, this.gamerules, this.maxBackups);
        }

        @Override
        public String toString() {
            return "WorldSettingsDto[" + "difficulty=" + this.difficulty + ", " + "defaultGameMode=" + this.defaultGameMode + ", " + "gamerules=" + this.gamerules + ", " + "maxBackups=" + this.maxBackups + "]";
        }

        /** Pre-0.4.2 shape (host gamerules sync and older payloads carry no cap). */
        public WorldSettingsDto(String difficulty, String defaultGameMode, java.util.Map<String, Boolean> gamerules) {
            this(difficulty, defaultGameMode, gamerules, null);
        }
    
    }

    /** The caller's reusable linked storage account (GET /storage/account). */
    public static final class StorageAccountSummaryDto {
        private final boolean linked;
        private final String provider;
        private final String email;
        private final boolean healthy;

        public StorageAccountSummaryDto(boolean linked, String provider, String email, boolean healthy) {
            this.linked = linked;
            this.provider = provider;
            this.email = email;
            this.healthy = healthy;
        }

        public boolean linked() {
            return this.linked;
        }

        public String provider() {
            return this.provider;
        }

        public String email() {
            return this.email;
        }

        public boolean healthy() {
            return this.healthy;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            StorageAccountSummaryDto other = (StorageAccountSummaryDto) o;
            return this.linked == other.linked && java.util.Objects.equals(this.provider, other.provider) && java.util.Objects.equals(this.email, other.email) && this.healthy == other.healthy;
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.linked, this.provider, this.email, this.healthy);
        }

        @Override
        public String toString() {
            return "StorageAccountSummaryDto[" + "linked=" + this.linked + ", " + "provider=" + this.provider + ", " + "email=" + this.email + ", " + "healthy=" + this.healthy + "]";
        }

    
    }

    /** One bounded step of DELETE /account; the client loops until done. */
    public static final class AccountDeleteStepDto {
        private final boolean done;
        private final String phase;
        private final long remaining;

        public AccountDeleteStepDto(boolean done, String phase, long remaining) {
            this.done = done;
            this.phase = phase;
            this.remaining = remaining;
        }

        public boolean done() {
            return this.done;
        }

        public String phase() {
            return this.phase;
        }

        public long remaining() {
            return this.remaining;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            AccountDeleteStepDto other = (AccountDeleteStepDto) o;
            return this.done == other.done && java.util.Objects.equals(this.phase, other.phase) && this.remaining == other.remaining;
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.done, this.phase, this.remaining);
        }

        @Override
        public String toString() {
            return "AccountDeleteStepDto[" + "done=" + this.done + ", " + "phase=" + this.phase + ", " + "remaining=" + this.remaining + "]";
        }

    
    }

    public static final class StorageUsageSummaryDto {
        private final String provider;
        private final boolean linked;
        private final long usedBytes;
        private final Long quotaUsedBytes;
        private final Long quotaTotalBytes;
        private final String accountEmail;

        public StorageUsageSummaryDto(String provider, boolean linked, long usedBytes, Long quotaUsedBytes, Long quotaTotalBytes, String accountEmail) {
            this.provider = provider;
            this.linked = linked;
            this.usedBytes = usedBytes;
            this.quotaUsedBytes = quotaUsedBytes;
            this.quotaTotalBytes = quotaTotalBytes;
            this.accountEmail = accountEmail;
        }

        public String provider() {
            return this.provider;
        }

        public boolean linked() {
            return this.linked;
        }

        public long usedBytes() {
            return this.usedBytes;
        }

        public Long quotaUsedBytes() {
            return this.quotaUsedBytes;
        }

        public Long quotaTotalBytes() {
            return this.quotaTotalBytes;
        }

        public String accountEmail() {
            return this.accountEmail;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            StorageUsageSummaryDto other = (StorageUsageSummaryDto) o;
            return java.util.Objects.equals(this.provider, other.provider) && this.linked == other.linked && this.usedBytes == other.usedBytes && java.util.Objects.equals(this.quotaUsedBytes, other.quotaUsedBytes) && java.util.Objects.equals(this.quotaTotalBytes, other.quotaTotalBytes) && java.util.Objects.equals(this.accountEmail, other.accountEmail);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.provider, this.linked, this.usedBytes, this.quotaUsedBytes, this.quotaTotalBytes, this.accountEmail);
        }

        @Override
        public String toString() {
            return "StorageUsageSummaryDto[" + "provider=" + this.provider + ", " + "linked=" + this.linked + ", " + "usedBytes=" + this.usedBytes + ", " + "quotaUsedBytes=" + this.quotaUsedBytes + ", " + "quotaTotalBytes=" + this.quotaTotalBytes + ", " + "accountEmail=" + this.accountEmail + "]";
        }

    
    }

    public static final class WorldSnapshotSummaryDto {
        private final String snapshotId;
        private final String createdAt;
        private final String createdByUuid;
        private final int fileCount;
        private final long totalSize;
        private final long totalCompressedSize;
        private final boolean isLatest;

        public WorldSnapshotSummaryDto(String snapshotId, String createdAt, String createdByUuid, int fileCount, long totalSize, long totalCompressedSize, boolean isLatest) {
            this.snapshotId = snapshotId;
            this.createdAt = createdAt;
            this.createdByUuid = createdByUuid;
            this.fileCount = fileCount;
            this.totalSize = totalSize;
            this.totalCompressedSize = totalCompressedSize;
            this.isLatest = isLatest;
        }

        public String snapshotId() {
            return this.snapshotId;
        }

        public String createdAt() {
            return this.createdAt;
        }

        public String createdByUuid() {
            return this.createdByUuid;
        }

        public int fileCount() {
            return this.fileCount;
        }

        public long totalSize() {
            return this.totalSize;
        }

        public long totalCompressedSize() {
            return this.totalCompressedSize;
        }

        public boolean isLatest() {
            return this.isLatest;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            WorldSnapshotSummaryDto other = (WorldSnapshotSummaryDto) o;
            return java.util.Objects.equals(this.snapshotId, other.snapshotId) && java.util.Objects.equals(this.createdAt, other.createdAt) && java.util.Objects.equals(this.createdByUuid, other.createdByUuid) && this.fileCount == other.fileCount && this.totalSize == other.totalSize && this.totalCompressedSize == other.totalCompressedSize && this.isLatest == other.isLatest;
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.snapshotId, this.createdAt, this.createdByUuid, this.fileCount, this.totalSize, this.totalCompressedSize, this.isLatest);
        }

        @Override
        public String toString() {
            return "WorldSnapshotSummaryDto[" + "snapshotId=" + this.snapshotId + ", " + "createdAt=" + this.createdAt + ", " + "createdByUuid=" + this.createdByUuid + ", " + "fileCount=" + this.fileCount + ", " + "totalSize=" + this.totalSize + ", " + "totalCompressedSize=" + this.totalCompressedSize + ", " + "isLatest=" + this.isLatest + "]";
        }

    
    }

    public static final class SnapshotActionResultDto {
        private final String worldId;
        private final String snapshotId;

        public SnapshotActionResultDto(String worldId, String snapshotId) {
            this.worldId = worldId;
            this.snapshotId = snapshotId;
        }

        public String worldId() {
            return this.worldId;
        }

        public String snapshotId() {
            return this.snapshotId;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            SnapshotActionResultDto other = (SnapshotActionResultDto) o;
            return java.util.Objects.equals(this.worldId, other.worldId) && java.util.Objects.equals(this.snapshotId, other.snapshotId);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.worldId, this.snapshotId);
        }

        @Override
        public String toString() {
            return "SnapshotActionResultDto[" + "worldId=" + this.worldId + ", " + "snapshotId=" + this.snapshotId + "]";
        }

    
    }

    public static final class DeleteSnapshotsResultDto {
        private final String worldId;
        private final java.util.List<String> deletedSnapshotIds;

        public DeleteSnapshotsResultDto(String worldId, java.util.List<String> deletedSnapshotIds) {
            this.worldId = worldId;
            this.deletedSnapshotIds = deletedSnapshotIds;
        }

        public String worldId() {
            return this.worldId;
        }

        public java.util.List<String> deletedSnapshotIds() {
            return this.deletedSnapshotIds;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            DeleteSnapshotsResultDto other = (DeleteSnapshotsResultDto) o;
            return java.util.Objects.equals(this.worldId, other.worldId) && java.util.Objects.equals(this.deletedSnapshotIds, other.deletedSnapshotIds);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.worldId, this.deletedSnapshotIds);
        }

        @Override
        public String toString() {
            return "DeleteSnapshotsResultDto[" + "worldId=" + this.worldId + ", " + "deletedSnapshotIds=" + this.deletedSnapshotIds + "]";
        }

    
    }

    public static final class ResetInviteResponseDto {
        private final String[] revokedInviteIds;
        private final InviteCodeDto invite;

        public ResetInviteResponseDto(String[] revokedInviteIds, InviteCodeDto invite) {
            this.revokedInviteIds = revokedInviteIds;
            this.invite = invite;
        }

        public String[] revokedInviteIds() {
            return this.revokedInviteIds;
        }

        public InviteCodeDto invite() {
            return this.invite;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            ResetInviteResponseDto other = (ResetInviteResponseDto) o;
            return java.util.Objects.equals(this.revokedInviteIds, other.revokedInviteIds) && java.util.Objects.equals(this.invite, other.invite);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.revokedInviteIds, this.invite);
        }

        @Override
        public String toString() {
            return "ResetInviteResponseDto[" + "revokedInviteIds=" + this.revokedInviteIds + ", " + "invite=" + this.invite + "]";
        }

    
    }

    public static final class InviteCodeDto {
        private final String id;
        private final String worldId;
        private final String code;
        private final String createdByUuid;
        private final String createdAt;
        private final String expiresAt;
        private final String status;

        public InviteCodeDto(String id, String worldId, String code, String createdByUuid, String createdAt, String expiresAt, String status) {
            this.id = id;
            this.worldId = worldId;
            this.code = code;
            this.createdByUuid = createdByUuid;
            this.createdAt = createdAt;
            this.expiresAt = expiresAt;
            this.status = status;
        }

        public String id() {
            return this.id;
        }

        public String worldId() {
            return this.worldId;
        }

        public String code() {
            return this.code;
        }

        public String createdByUuid() {
            return this.createdByUuid;
        }

        public String createdAt() {
            return this.createdAt;
        }

        public String expiresAt() {
            return this.expiresAt;
        }

        public String status() {
            return this.status;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            InviteCodeDto other = (InviteCodeDto) o;
            return java.util.Objects.equals(this.id, other.id) && java.util.Objects.equals(this.worldId, other.worldId) && java.util.Objects.equals(this.code, other.code) && java.util.Objects.equals(this.createdByUuid, other.createdByUuid) && java.util.Objects.equals(this.createdAt, other.createdAt) && java.util.Objects.equals(this.expiresAt, other.expiresAt) && java.util.Objects.equals(this.status, other.status);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.id, this.worldId, this.code, this.createdByUuid, this.createdAt, this.expiresAt, this.status);
        }

        @Override
        public String toString() {
            return "InviteCodeDto[" + "id=" + this.id + ", " + "worldId=" + this.worldId + ", " + "code=" + this.code + ", " + "createdByUuid=" + this.createdByUuid + ", " + "createdAt=" + this.createdAt + ", " + "expiresAt=" + this.expiresAt + ", " + "status=" + this.status + "]";
        }

    
    }

    public static final class FinalizationActionResultDto {
        private final String worldId;
        private final String nextHostUuid;
        private final String nextHostPlayerName;
        private final String status;

        public FinalizationActionResultDto(String worldId, String nextHostUuid, String nextHostPlayerName, String status) {
            this.worldId = worldId;
            this.nextHostUuid = nextHostUuid;
            this.nextHostPlayerName = nextHostPlayerName;
            this.status = status;
        }

        public String worldId() {
            return this.worldId;
        }

        public String nextHostUuid() {
            return this.nextHostUuid;
        }

        public String nextHostPlayerName() {
            return this.nextHostPlayerName;
        }

        public String status() {
            return this.status;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            FinalizationActionResultDto other = (FinalizationActionResultDto) o;
            return java.util.Objects.equals(this.worldId, other.worldId) && java.util.Objects.equals(this.nextHostUuid, other.nextHostUuid) && java.util.Objects.equals(this.nextHostPlayerName, other.nextHostPlayerName) && java.util.Objects.equals(this.status, other.status);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.worldId, this.nextHostUuid, this.nextHostPlayerName, this.status);
        }

        @Override
        public String toString() {
            return "FinalizationActionResultDto[" + "worldId=" + this.worldId + ", " + "nextHostUuid=" + this.nextHostUuid + ", " + "nextHostPlayerName=" + this.nextHostPlayerName + ", " + "status=" + this.status + "]";
        }

    
    }

    public static final class StartupProgressDto {
        private final String label;
        private final String mode;
        private final Double fraction;
        private final String updatedAt;

        public StartupProgressDto(String label, String mode, Double fraction, String updatedAt) {
            this.label = label;
            this.mode = mode;
            this.fraction = fraction;
            this.updatedAt = updatedAt;
        }

        public String label() {
            return this.label;
        }

        public String mode() {
            return this.mode;
        }

        public Double fraction() {
            return this.fraction;
        }

        public String updatedAt() {
            return this.updatedAt;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            StartupProgressDto other = (StartupProgressDto) o;
            return java.util.Objects.equals(this.label, other.label) && java.util.Objects.equals(this.mode, other.mode) && java.util.Objects.equals(this.fraction, other.fraction) && java.util.Objects.equals(this.updatedAt, other.updatedAt);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.label, this.mode, this.fraction, this.updatedAt);
        }

        @Override
        public String toString() {
            return "StartupProgressDto[" + "label=" + this.label + ", " + "mode=" + this.mode + ", " + "fraction=" + this.fraction + ", " + "updatedAt=" + this.updatedAt + "]";
        }

    
    }

    public static final class ManifestFileDto {
        private final String path;
        private final String hash;
        private final long size;
        private final long compressedSize;
        private final String storageKey;
        private final String contentType;
        private final String transferMode;
        private final String baseSnapshotId;
        private final String baseHash;
        private final Integer chainDepth;

        public ManifestFileDto(String path, String hash, long size, long compressedSize, String storageKey, String contentType, String transferMode, String baseSnapshotId, String baseHash, Integer chainDepth) {
            this.path = path;
            this.hash = hash;
            this.size = size;
            this.compressedSize = compressedSize;
            this.storageKey = storageKey;
            this.contentType = contentType;
            this.transferMode = transferMode;
            this.baseSnapshotId = baseSnapshotId;
            this.baseHash = baseHash;
            this.chainDepth = chainDepth;
        }

        public String path() {
            return this.path;
        }

        public String hash() {
            return this.hash;
        }

        public long size() {
            return this.size;
        }

        public long compressedSize() {
            return this.compressedSize;
        }

        public String storageKey() {
            return this.storageKey;
        }

        public String contentType() {
            return this.contentType;
        }

        public String transferMode() {
            return this.transferMode;
        }

        public String baseSnapshotId() {
            return this.baseSnapshotId;
        }

        public String baseHash() {
            return this.baseHash;
        }

        public Integer chainDepth() {
            return this.chainDepth;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            ManifestFileDto other = (ManifestFileDto) o;
            return java.util.Objects.equals(this.path, other.path) && java.util.Objects.equals(this.hash, other.hash) && this.size == other.size && this.compressedSize == other.compressedSize && java.util.Objects.equals(this.storageKey, other.storageKey) && java.util.Objects.equals(this.contentType, other.contentType) && java.util.Objects.equals(this.transferMode, other.transferMode) && java.util.Objects.equals(this.baseSnapshotId, other.baseSnapshotId) && java.util.Objects.equals(this.baseHash, other.baseHash) && java.util.Objects.equals(this.chainDepth, other.chainDepth);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.path, this.hash, this.size, this.compressedSize, this.storageKey, this.contentType, this.transferMode, this.baseSnapshotId, this.baseHash, this.chainDepth);
        }

        @Override
        public String toString() {
            return "ManifestFileDto[" + "path=" + this.path + ", " + "hash=" + this.hash + ", " + "size=" + this.size + ", " + "compressedSize=" + this.compressedSize + ", " + "storageKey=" + this.storageKey + ", " + "contentType=" + this.contentType + ", " + "transferMode=" + this.transferMode + ", " + "baseSnapshotId=" + this.baseSnapshotId + ", " + "baseHash=" + this.baseHash + ", " + "chainDepth=" + this.chainDepth + "]";
        }

    
    }

    public static final class PackedManifestFileDto {
        private final String path;
        private final String hash;
        private final long size;
        private final String contentType;

        public PackedManifestFileDto(String path, String hash, long size, String contentType) {
            this.path = path;
            this.hash = hash;
            this.size = size;
            this.contentType = contentType;
        }

        public String path() {
            return this.path;
        }

        public String hash() {
            return this.hash;
        }

        public long size() {
            return this.size;
        }

        public String contentType() {
            return this.contentType;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            PackedManifestFileDto other = (PackedManifestFileDto) o;
            return java.util.Objects.equals(this.path, other.path) && java.util.Objects.equals(this.hash, other.hash) && this.size == other.size && java.util.Objects.equals(this.contentType, other.contentType);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.path, this.hash, this.size, this.contentType);
        }

        @Override
        public String toString() {
            return "PackedManifestFileDto[" + "path=" + this.path + ", " + "hash=" + this.hash + ", " + "size=" + this.size + ", " + "contentType=" + this.contentType + "]";
        }

    
    }

    public static final class SnapshotPackDto {
        private final String packId;
        private final String hash;
        private final long size;
        private final String storageKey;
        private final String transferMode;
        private final String baseSnapshotId;
        private final String baseHash;
        private final Integer chainDepth;
        private final Integer deltaFormatVersion;
        private final Long deltaBlobSize;
        private final PackedManifestFileDto[] files;

        public SnapshotPackDto(String packId, String hash, long size, String storageKey, String transferMode, String baseSnapshotId, String baseHash, Integer chainDepth, Integer deltaFormatVersion, Long deltaBlobSize, PackedManifestFileDto[] files) {
            this.packId = packId;
            this.hash = hash;
            this.size = size;
            this.storageKey = storageKey;
            this.transferMode = transferMode;
            this.baseSnapshotId = baseSnapshotId;
            this.baseHash = baseHash;
            this.chainDepth = chainDepth;
            this.deltaFormatVersion = deltaFormatVersion;
            this.deltaBlobSize = deltaBlobSize;
            this.files = files;
        }

        public String packId() {
            return this.packId;
        }

        public String hash() {
            return this.hash;
        }

        public long size() {
            return this.size;
        }

        public String storageKey() {
            return this.storageKey;
        }

        public String transferMode() {
            return this.transferMode;
        }

        public String baseSnapshotId() {
            return this.baseSnapshotId;
        }

        public String baseHash() {
            return this.baseHash;
        }

        public Integer chainDepth() {
            return this.chainDepth;
        }

        public Integer deltaFormatVersion() {
            return this.deltaFormatVersion;
        }

        public Long deltaBlobSize() {
            return this.deltaBlobSize;
        }

        public PackedManifestFileDto[] files() {
            return this.files;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            SnapshotPackDto other = (SnapshotPackDto) o;
            return java.util.Objects.equals(this.packId, other.packId) && java.util.Objects.equals(this.hash, other.hash) && this.size == other.size && java.util.Objects.equals(this.storageKey, other.storageKey) && java.util.Objects.equals(this.transferMode, other.transferMode) && java.util.Objects.equals(this.baseSnapshotId, other.baseSnapshotId) && java.util.Objects.equals(this.baseHash, other.baseHash) && java.util.Objects.equals(this.chainDepth, other.chainDepth) && java.util.Objects.equals(this.deltaFormatVersion, other.deltaFormatVersion) && java.util.Objects.equals(this.deltaBlobSize, other.deltaBlobSize) && java.util.Objects.equals(this.files, other.files);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.packId, this.hash, this.size, this.storageKey, this.transferMode, this.baseSnapshotId, this.baseHash, this.chainDepth, this.deltaFormatVersion, this.deltaBlobSize, this.files);
        }

        @Override
        public String toString() {
            return "SnapshotPackDto[" + "packId=" + this.packId + ", " + "hash=" + this.hash + ", " + "size=" + this.size + ", " + "storageKey=" + this.storageKey + ", " + "transferMode=" + this.transferMode + ", " + "baseSnapshotId=" + this.baseSnapshotId + ", " + "baseHash=" + this.baseHash + ", " + "chainDepth=" + this.chainDepth + ", " + "deltaFormatVersion=" + this.deltaFormatVersion + ", " + "deltaBlobSize=" + this.deltaBlobSize + ", " + "files=" + this.files + "]";
        }

        /** Pre-delta-v2 arity (0.3.x call sites and stubs). */
        public SnapshotPackDto(
                String packId,
                String hash,
                long size,
                String storageKey,
                String transferMode,
                String baseSnapshotId,
                String baseHash,
                Integer chainDepth,
                PackedManifestFileDto[] files
        ) {
            this(packId, hash, size, storageKey, transferMode, baseSnapshotId, baseHash, chainDepth, null, null, files);
        }
    
    }

    public static final class SnapshotManifestDto {
        private final String worldId;
        private final String snapshotId;
        private final String createdAt;
        private final String createdByUuid;
        private final ManifestFileDto[] files;
        private final SnapshotPackDto[] packs;

        public SnapshotManifestDto(String worldId, String snapshotId, String createdAt, String createdByUuid, ManifestFileDto[] files, SnapshotPackDto[] packs) {
            this.worldId = worldId;
            this.snapshotId = snapshotId;
            this.createdAt = createdAt;
            this.createdByUuid = createdByUuid;
            this.files = files;
            this.packs = packs;
        }

        public String worldId() {
            return this.worldId;
        }

        public String snapshotId() {
            return this.snapshotId;
        }

        public String createdAt() {
            return this.createdAt;
        }

        public String createdByUuid() {
            return this.createdByUuid;
        }

        public ManifestFileDto[] files() {
            return this.files;
        }

        public SnapshotPackDto[] packs() {
            return this.packs;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            SnapshotManifestDto other = (SnapshotManifestDto) o;
            return java.util.Objects.equals(this.worldId, other.worldId) && java.util.Objects.equals(this.snapshotId, other.snapshotId) && java.util.Objects.equals(this.createdAt, other.createdAt) && java.util.Objects.equals(this.createdByUuid, other.createdByUuid) && java.util.Objects.equals(this.files, other.files) && java.util.Objects.equals(this.packs, other.packs);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.worldId, this.snapshotId, this.createdAt, this.createdByUuid, this.files, this.packs);
        }

        @Override
        public String toString() {
            return "SnapshotManifestDto[" + "worldId=" + this.worldId + ", " + "snapshotId=" + this.snapshotId + ", " + "createdAt=" + this.createdAt + ", " + "createdByUuid=" + this.createdByUuid + ", " + "files=" + this.files + ", " + "packs=" + this.packs + "]";
        }

    
    }

    public static final class LocalFileDescriptorDto {
        private final String path;
        private final String hash;
        private final long size;
        private final long compressedSize;
        private final String contentType;
        private final boolean deltaCapable;

        public LocalFileDescriptorDto(String path, String hash, long size, long compressedSize, String contentType, boolean deltaCapable) {
            this.path = path;
            this.hash = hash;
            this.size = size;
            this.compressedSize = compressedSize;
            this.contentType = contentType;
            this.deltaCapable = deltaCapable;
        }

        public String path() {
            return this.path;
        }

        public String hash() {
            return this.hash;
        }

        public long size() {
            return this.size;
        }

        public long compressedSize() {
            return this.compressedSize;
        }

        public String contentType() {
            return this.contentType;
        }

        public boolean deltaCapable() {
            return this.deltaCapable;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            LocalFileDescriptorDto other = (LocalFileDescriptorDto) o;
            return java.util.Objects.equals(this.path, other.path) && java.util.Objects.equals(this.hash, other.hash) && this.size == other.size && this.compressedSize == other.compressedSize && java.util.Objects.equals(this.contentType, other.contentType) && this.deltaCapable == other.deltaCapable;
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.path, this.hash, this.size, this.compressedSize, this.contentType, this.deltaCapable);
        }

        @Override
        public String toString() {
            return "LocalFileDescriptorDto[" + "path=" + this.path + ", " + "hash=" + this.hash + ", " + "size=" + this.size + ", " + "compressedSize=" + this.compressedSize + ", " + "contentType=" + this.contentType + ", " + "deltaCapable=" + this.deltaCapable + "]";
        }

    
    }

    public static final class LocalPackDescriptorDto {
        private final String packId;
        private final String hash;
        private final long size;
        private final int fileCount;
        private final PackedManifestFileDto[] files;

        public LocalPackDescriptorDto(String packId, String hash, long size, int fileCount, PackedManifestFileDto[] files) {
            this.packId = packId;
            this.hash = hash;
            this.size = size;
            this.fileCount = fileCount;
            this.files = files;
        }

        public String packId() {
            return this.packId;
        }

        public String hash() {
            return this.hash;
        }

        public long size() {
            return this.size;
        }

        public int fileCount() {
            return this.fileCount;
        }

        public PackedManifestFileDto[] files() {
            return this.files;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            LocalPackDescriptorDto other = (LocalPackDescriptorDto) o;
            return java.util.Objects.equals(this.packId, other.packId) && java.util.Objects.equals(this.hash, other.hash) && this.size == other.size && this.fileCount == other.fileCount && java.util.Objects.equals(this.files, other.files);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.packId, this.hash, this.size, this.fileCount, this.files);
        }

        @Override
        public String toString() {
            return "LocalPackDescriptorDto[" + "packId=" + this.packId + ", " + "hash=" + this.hash + ", " + "size=" + this.size + ", " + "fileCount=" + this.fileCount + ", " + "files=" + this.files + "]";
        }

    
    }

    public static final class SignedBlobUrlDto {
        private final String method;
        private final String url;
        private final Map<String, String> headers;
        private final String expiresAt;

        public SignedBlobUrlDto(String method, String url, Map<String, String> headers, String expiresAt) {
            this.method = method;
            this.url = url;
            this.headers = headers;
            this.expiresAt = expiresAt;
        }

        public String method() {
            return this.method;
        }

        public String url() {
            return this.url;
        }

        public Map<String, String> headers() {
            return this.headers;
        }

        public String expiresAt() {
            return this.expiresAt;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            SignedBlobUrlDto other = (SignedBlobUrlDto) o;
            return java.util.Objects.equals(this.method, other.method) && java.util.Objects.equals(this.url, other.url) && java.util.Objects.equals(this.headers, other.headers) && java.util.Objects.equals(this.expiresAt, other.expiresAt);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.method, this.url, this.headers, this.expiresAt);
        }

        @Override
        public String toString() {
            return "SignedBlobUrlDto[" + "method=" + this.method + ", " + "url=" + this.url + ", " + "headers=" + this.headers + ", " + "expiresAt=" + this.expiresAt + "]";
        }

    
    }

    public static final class UploadPlanEntryDto {
        private final LocalFileDescriptorDto file;
        private final boolean alreadyPresent;
        private final String storageKey;
        private final String transferMode;
        private final SignedBlobUrlDto upload;
        private final String fullStorageKey;
        private final SignedBlobUrlDto fullUpload;
        private final String deltaStorageKey;
        private final SignedBlobUrlDto deltaUpload;
        private final String baseSnapshotId;
        private final String baseHash;
        private final Integer baseChainDepth;

        public UploadPlanEntryDto(LocalFileDescriptorDto file, boolean alreadyPresent, String storageKey, String transferMode, SignedBlobUrlDto upload, String fullStorageKey, SignedBlobUrlDto fullUpload, String deltaStorageKey, SignedBlobUrlDto deltaUpload, String baseSnapshotId, String baseHash, Integer baseChainDepth) {
            this.file = file;
            this.alreadyPresent = alreadyPresent;
            this.storageKey = storageKey;
            this.transferMode = transferMode;
            this.upload = upload;
            this.fullStorageKey = fullStorageKey;
            this.fullUpload = fullUpload;
            this.deltaStorageKey = deltaStorageKey;
            this.deltaUpload = deltaUpload;
            this.baseSnapshotId = baseSnapshotId;
            this.baseHash = baseHash;
            this.baseChainDepth = baseChainDepth;
        }

        public LocalFileDescriptorDto file() {
            return this.file;
        }

        public boolean alreadyPresent() {
            return this.alreadyPresent;
        }

        public String storageKey() {
            return this.storageKey;
        }

        public String transferMode() {
            return this.transferMode;
        }

        public SignedBlobUrlDto upload() {
            return this.upload;
        }

        public String fullStorageKey() {
            return this.fullStorageKey;
        }

        public SignedBlobUrlDto fullUpload() {
            return this.fullUpload;
        }

        public String deltaStorageKey() {
            return this.deltaStorageKey;
        }

        public SignedBlobUrlDto deltaUpload() {
            return this.deltaUpload;
        }

        public String baseSnapshotId() {
            return this.baseSnapshotId;
        }

        public String baseHash() {
            return this.baseHash;
        }

        public Integer baseChainDepth() {
            return this.baseChainDepth;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            UploadPlanEntryDto other = (UploadPlanEntryDto) o;
            return java.util.Objects.equals(this.file, other.file) && this.alreadyPresent == other.alreadyPresent && java.util.Objects.equals(this.storageKey, other.storageKey) && java.util.Objects.equals(this.transferMode, other.transferMode) && java.util.Objects.equals(this.upload, other.upload) && java.util.Objects.equals(this.fullStorageKey, other.fullStorageKey) && java.util.Objects.equals(this.fullUpload, other.fullUpload) && java.util.Objects.equals(this.deltaStorageKey, other.deltaStorageKey) && java.util.Objects.equals(this.deltaUpload, other.deltaUpload) && java.util.Objects.equals(this.baseSnapshotId, other.baseSnapshotId) && java.util.Objects.equals(this.baseHash, other.baseHash) && java.util.Objects.equals(this.baseChainDepth, other.baseChainDepth);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.file, this.alreadyPresent, this.storageKey, this.transferMode, this.upload, this.fullStorageKey, this.fullUpload, this.deltaStorageKey, this.deltaUpload, this.baseSnapshotId, this.baseHash, this.baseChainDepth);
        }

        @Override
        public String toString() {
            return "UploadPlanEntryDto[" + "file=" + this.file + ", " + "alreadyPresent=" + this.alreadyPresent + ", " + "storageKey=" + this.storageKey + ", " + "transferMode=" + this.transferMode + ", " + "upload=" + this.upload + ", " + "fullStorageKey=" + this.fullStorageKey + ", " + "fullUpload=" + this.fullUpload + ", " + "deltaStorageKey=" + this.deltaStorageKey + ", " + "deltaUpload=" + this.deltaUpload + ", " + "baseSnapshotId=" + this.baseSnapshotId + ", " + "baseHash=" + this.baseHash + ", " + "baseChainDepth=" + this.baseChainDepth + "]";
        }

    
    }

    public static final class UploadPackPlanDto {
        private final LocalPackDescriptorDto pack;
        private final boolean alreadyPresent;
        private final String storageKey;
        private final String transferMode;
        private final SignedBlobUrlDto upload;
        private final String fullStorageKey;
        private final SignedBlobUrlDto fullUpload;
        private final String deltaStorageKey;
        private final SignedBlobUrlDto deltaUpload;
        private final String baseSnapshotId;
        private final String baseHash;
        private final Integer baseChainDepth;
        private final Integer deltaFormatVersion;

        public UploadPackPlanDto(LocalPackDescriptorDto pack, boolean alreadyPresent, String storageKey, String transferMode, SignedBlobUrlDto upload, String fullStorageKey, SignedBlobUrlDto fullUpload, String deltaStorageKey, SignedBlobUrlDto deltaUpload, String baseSnapshotId, String baseHash, Integer baseChainDepth, Integer deltaFormatVersion) {
            this.pack = pack;
            this.alreadyPresent = alreadyPresent;
            this.storageKey = storageKey;
            this.transferMode = transferMode;
            this.upload = upload;
            this.fullStorageKey = fullStorageKey;
            this.fullUpload = fullUpload;
            this.deltaStorageKey = deltaStorageKey;
            this.deltaUpload = deltaUpload;
            this.baseSnapshotId = baseSnapshotId;
            this.baseHash = baseHash;
            this.baseChainDepth = baseChainDepth;
            this.deltaFormatVersion = deltaFormatVersion;
        }

        public LocalPackDescriptorDto pack() {
            return this.pack;
        }

        public boolean alreadyPresent() {
            return this.alreadyPresent;
        }

        public String storageKey() {
            return this.storageKey;
        }

        public String transferMode() {
            return this.transferMode;
        }

        public SignedBlobUrlDto upload() {
            return this.upload;
        }

        public String fullStorageKey() {
            return this.fullStorageKey;
        }

        public SignedBlobUrlDto fullUpload() {
            return this.fullUpload;
        }

        public String deltaStorageKey() {
            return this.deltaStorageKey;
        }

        public SignedBlobUrlDto deltaUpload() {
            return this.deltaUpload;
        }

        public String baseSnapshotId() {
            return this.baseSnapshotId;
        }

        public String baseHash() {
            return this.baseHash;
        }

        public Integer baseChainDepth() {
            return this.baseChainDepth;
        }

        public Integer deltaFormatVersion() {
            return this.deltaFormatVersion;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            UploadPackPlanDto other = (UploadPackPlanDto) o;
            return java.util.Objects.equals(this.pack, other.pack) && this.alreadyPresent == other.alreadyPresent && java.util.Objects.equals(this.storageKey, other.storageKey) && java.util.Objects.equals(this.transferMode, other.transferMode) && java.util.Objects.equals(this.upload, other.upload) && java.util.Objects.equals(this.fullStorageKey, other.fullStorageKey) && java.util.Objects.equals(this.fullUpload, other.fullUpload) && java.util.Objects.equals(this.deltaStorageKey, other.deltaStorageKey) && java.util.Objects.equals(this.deltaUpload, other.deltaUpload) && java.util.Objects.equals(this.baseSnapshotId, other.baseSnapshotId) && java.util.Objects.equals(this.baseHash, other.baseHash) && java.util.Objects.equals(this.baseChainDepth, other.baseChainDepth) && java.util.Objects.equals(this.deltaFormatVersion, other.deltaFormatVersion);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.pack, this.alreadyPresent, this.storageKey, this.transferMode, this.upload, this.fullStorageKey, this.fullUpload, this.deltaStorageKey, this.deltaUpload, this.baseSnapshotId, this.baseHash, this.baseChainDepth, this.deltaFormatVersion);
        }

        @Override
        public String toString() {
            return "UploadPackPlanDto[" + "pack=" + this.pack + ", " + "alreadyPresent=" + this.alreadyPresent + ", " + "storageKey=" + this.storageKey + ", " + "transferMode=" + this.transferMode + ", " + "upload=" + this.upload + ", " + "fullStorageKey=" + this.fullStorageKey + ", " + "fullUpload=" + this.fullUpload + ", " + "deltaStorageKey=" + this.deltaStorageKey + ", " + "deltaUpload=" + this.deltaUpload + ", " + "baseSnapshotId=" + this.baseSnapshotId + ", " + "baseHash=" + this.baseHash + ", " + "baseChainDepth=" + this.baseChainDepth + ", " + "deltaFormatVersion=" + this.deltaFormatVersion + "]";
        }

        /** Pre-delta-v2 arity (0.3.x call sites and stubs). */
        public UploadPackPlanDto(
                LocalPackDescriptorDto pack,
                boolean alreadyPresent,
                String storageKey,
                String transferMode,
                SignedBlobUrlDto upload,
                String fullStorageKey,
                SignedBlobUrlDto fullUpload,
                String deltaStorageKey,
                SignedBlobUrlDto deltaUpload,
                String baseSnapshotId,
                String baseHash,
                Integer baseChainDepth
        ) {
            this(pack, alreadyPresent, storageKey, transferMode, upload, fullStorageKey, fullUpload,
                    deltaStorageKey, deltaUpload, baseSnapshotId, baseHash, baseChainDepth, null);
        }
    
    }

    public static final class UploadPlanDto {
        private final String worldId;
        private final String snapshotBaseId;
        private final UploadPlanEntryDto[] uploads;
        private final UploadPackPlanDto nonRegionPackUpload;
        private final UploadPackPlanDto[] regionBundleUploads;
        private final SyncPolicyDto syncPolicy;
        private final String[] latestPackIds;
        private final DirectUploadPolicyDto directUpload;

        public UploadPlanDto(String worldId, String snapshotBaseId, UploadPlanEntryDto[] uploads, UploadPackPlanDto nonRegionPackUpload, UploadPackPlanDto[] regionBundleUploads, SyncPolicyDto syncPolicy, String[] latestPackIds, DirectUploadPolicyDto directUpload) {
            this.worldId = worldId;
            this.snapshotBaseId = snapshotBaseId;
            this.uploads = uploads;
            this.nonRegionPackUpload = nonRegionPackUpload;
            this.regionBundleUploads = regionBundleUploads;
            this.syncPolicy = syncPolicy;
            this.latestPackIds = latestPackIds;
            this.directUpload = directUpload;
        }

        public String worldId() {
            return this.worldId;
        }

        public String snapshotBaseId() {
            return this.snapshotBaseId;
        }

        public UploadPlanEntryDto[] uploads() {
            return this.uploads;
        }

        public UploadPackPlanDto nonRegionPackUpload() {
            return this.nonRegionPackUpload;
        }

        public UploadPackPlanDto[] regionBundleUploads() {
            return this.regionBundleUploads;
        }

        public SyncPolicyDto syncPolicy() {
            return this.syncPolicy;
        }

        public String[] latestPackIds() {
            return this.latestPackIds;
        }

        public DirectUploadPolicyDto directUpload() {
            return this.directUpload;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            UploadPlanDto other = (UploadPlanDto) o;
            return java.util.Objects.equals(this.worldId, other.worldId) && java.util.Objects.equals(this.snapshotBaseId, other.snapshotBaseId) && java.util.Objects.equals(this.uploads, other.uploads) && java.util.Objects.equals(this.nonRegionPackUpload, other.nonRegionPackUpload) && java.util.Objects.equals(this.regionBundleUploads, other.regionBundleUploads) && java.util.Objects.equals(this.syncPolicy, other.syncPolicy) && java.util.Objects.equals(this.latestPackIds, other.latestPackIds) && java.util.Objects.equals(this.directUpload, other.directUpload);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.worldId, this.snapshotBaseId, this.uploads, this.nonRegionPackUpload, this.regionBundleUploads, this.syncPolicy, this.latestPackIds, this.directUpload);
        }

        @Override
        public String toString() {
            return "UploadPlanDto[" + "worldId=" + this.worldId + ", " + "snapshotBaseId=" + this.snapshotBaseId + ", " + "uploads=" + this.uploads + ", " + "nonRegionPackUpload=" + this.nonRegionPackUpload + ", " + "regionBundleUploads=" + this.regionBundleUploads + ", " + "syncPolicy=" + this.syncPolicy + ", " + "latestPackIds=" + this.latestPackIds + ", " + "directUpload=" + this.directUpload + "]";
        }

        /** Pre-skip arity: older stubs/backends without latestPackIds. */
        public UploadPlanDto(
                String worldId,
                String snapshotBaseId,
                UploadPlanEntryDto[] uploads,
                UploadPackPlanDto nonRegionPackUpload,
                UploadPackPlanDto[] regionBundleUploads,
                SyncPolicyDto syncPolicy
        ) {
            this(worldId, snapshotBaseId, uploads, nonRegionPackUpload, regionBundleUploads, syncPolicy, null, null);
        }

        /** Pre-direct-upload arity (0.3.x backends). */
        public UploadPlanDto(
                String worldId,
                String snapshotBaseId,
                UploadPlanEntryDto[] uploads,
                UploadPackPlanDto nonRegionPackUpload,
                UploadPackPlanDto[] regionBundleUploads,
                SyncPolicyDto syncPolicy,
                String[] latestPackIds
        ) {
            this(worldId, snapshotBaseId, uploads, nonRegionPackUpload, regionBundleUploads, syncPolicy, latestPackIds, null);
        }
    
    }

    public static final class DirectUploadPolicyDto {
        private final long chunkSizeBytes;
        private final Long maxUploadBytes;

        public DirectUploadPolicyDto(long chunkSizeBytes, Long maxUploadBytes) {
            this.chunkSizeBytes = chunkSizeBytes;
            this.maxUploadBytes = maxUploadBytes;
        }

        public long chunkSizeBytes() {
            return this.chunkSizeBytes;
        }

        public Long maxUploadBytes() {
            return this.maxUploadBytes;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            DirectUploadPolicyDto other = (DirectUploadPolicyDto) o;
            return this.chunkSizeBytes == other.chunkSizeBytes && java.util.Objects.equals(this.maxUploadBytes, other.maxUploadBytes);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.chunkSizeBytes, this.maxUploadBytes);
        }

        @Override
        public String toString() {
            return "DirectUploadPolicyDto[" + "chunkSizeBytes=" + this.chunkSizeBytes + ", " + "maxUploadBytes=" + this.maxUploadBytes + "]";
        }

    
    }

    public static final class CreateBlobSessionResponseDto {
        private final String uploadId;
        private final String sessionUrl;
        private final long chunkSizeBytes;
        private final String expiresAt;

        public CreateBlobSessionResponseDto(String uploadId, String sessionUrl, long chunkSizeBytes, String expiresAt) {
            this.uploadId = uploadId;
            this.sessionUrl = sessionUrl;
            this.chunkSizeBytes = chunkSizeBytes;
            this.expiresAt = expiresAt;
        }

        public String uploadId() {
            return this.uploadId;
        }

        public String sessionUrl() {
            return this.sessionUrl;
        }

        public long chunkSizeBytes() {
            return this.chunkSizeBytes;
        }

        public String expiresAt() {
            return this.expiresAt;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            CreateBlobSessionResponseDto other = (CreateBlobSessionResponseDto) o;
            return java.util.Objects.equals(this.uploadId, other.uploadId) && java.util.Objects.equals(this.sessionUrl, other.sessionUrl) && this.chunkSizeBytes == other.chunkSizeBytes && java.util.Objects.equals(this.expiresAt, other.expiresAt);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.uploadId, this.sessionUrl, this.chunkSizeBytes, this.expiresAt);
        }

        @Override
        public String toString() {
            return "CreateBlobSessionResponseDto[" + "uploadId=" + this.uploadId + ", " + "sessionUrl=" + this.sessionUrl + ", " + "chunkSizeBytes=" + this.chunkSizeBytes + ", " + "expiresAt=" + this.expiresAt + "]";
        }

    
    }

    public static final class CommitBlobSessionResponseDto {
        private final String storageKey;
        private final long size;

        public CommitBlobSessionResponseDto(String storageKey, long size) {
            this.storageKey = storageKey;
            this.size = size;
        }

        public String storageKey() {
            return this.storageKey;
        }

        public long size() {
            return this.size;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            CommitBlobSessionResponseDto other = (CommitBlobSessionResponseDto) o;
            return java.util.Objects.equals(this.storageKey, other.storageKey) && this.size == other.size;
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.storageKey, this.size);
        }

        @Override
        public String toString() {
            return "CommitBlobSessionResponseDto[" + "storageKey=" + this.storageKey + ", " + "size=" + this.size + "]";
        }

    
    }

    public static final class DownloadPlanStepDto {
        private final String transferMode;
        private final String storageKey;
        private final long artifactSize;
        private final String baseSnapshotId;
        private final String baseHash;
        private final Integer deltaFormatVersion;
        private final SignedBlobUrlDto download;

        public DownloadPlanStepDto(String transferMode, String storageKey, long artifactSize, String baseSnapshotId, String baseHash, Integer deltaFormatVersion, SignedBlobUrlDto download) {
            this.transferMode = transferMode;
            this.storageKey = storageKey;
            this.artifactSize = artifactSize;
            this.baseSnapshotId = baseSnapshotId;
            this.baseHash = baseHash;
            this.deltaFormatVersion = deltaFormatVersion;
            this.download = download;
        }

        public String transferMode() {
            return this.transferMode;
        }

        public String storageKey() {
            return this.storageKey;
        }

        public long artifactSize() {
            return this.artifactSize;
        }

        public String baseSnapshotId() {
            return this.baseSnapshotId;
        }

        public String baseHash() {
            return this.baseHash;
        }

        public Integer deltaFormatVersion() {
            return this.deltaFormatVersion;
        }

        public SignedBlobUrlDto download() {
            return this.download;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            DownloadPlanStepDto other = (DownloadPlanStepDto) o;
            return java.util.Objects.equals(this.transferMode, other.transferMode) && java.util.Objects.equals(this.storageKey, other.storageKey) && this.artifactSize == other.artifactSize && java.util.Objects.equals(this.baseSnapshotId, other.baseSnapshotId) && java.util.Objects.equals(this.baseHash, other.baseHash) && java.util.Objects.equals(this.deltaFormatVersion, other.deltaFormatVersion) && java.util.Objects.equals(this.download, other.download);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.transferMode, this.storageKey, this.artifactSize, this.baseSnapshotId, this.baseHash, this.deltaFormatVersion, this.download);
        }

        @Override
        public String toString() {
            return "DownloadPlanStepDto[" + "transferMode=" + this.transferMode + ", " + "storageKey=" + this.storageKey + ", " + "artifactSize=" + this.artifactSize + ", " + "baseSnapshotId=" + this.baseSnapshotId + ", " + "baseHash=" + this.baseHash + ", " + "deltaFormatVersion=" + this.deltaFormatVersion + ", " + "download=" + this.download + "]";
        }

        /** Pre-delta-v2 arity (0.3.x call sites and stubs). */
        public DownloadPlanStepDto(
                String transferMode,
                String storageKey,
                long artifactSize,
                String baseSnapshotId,
                String baseHash,
                SignedBlobUrlDto download
        ) {
            this(transferMode, storageKey, artifactSize, baseSnapshotId, baseHash, null, download);
        }
    
    }

    public static final class DownloadPlanEntryDto {
        private final String path;
        private final String hash;
        private final long size;
        private final String contentType;
        private final DownloadPlanStepDto[] steps;

        public DownloadPlanEntryDto(String path, String hash, long size, String contentType, DownloadPlanStepDto[] steps) {
            this.path = path;
            this.hash = hash;
            this.size = size;
            this.contentType = contentType;
            this.steps = steps;
        }

        public String path() {
            return this.path;
        }

        public String hash() {
            return this.hash;
        }

        public long size() {
            return this.size;
        }

        public String contentType() {
            return this.contentType;
        }

        public DownloadPlanStepDto[] steps() {
            return this.steps;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            DownloadPlanEntryDto other = (DownloadPlanEntryDto) o;
            return java.util.Objects.equals(this.path, other.path) && java.util.Objects.equals(this.hash, other.hash) && this.size == other.size && java.util.Objects.equals(this.contentType, other.contentType) && java.util.Objects.equals(this.steps, other.steps);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.path, this.hash, this.size, this.contentType, this.steps);
        }

        @Override
        public String toString() {
            return "DownloadPlanEntryDto[" + "path=" + this.path + ", " + "hash=" + this.hash + ", " + "size=" + this.size + ", " + "contentType=" + this.contentType + ", " + "steps=" + this.steps + "]";
        }

    
    }

    public static final class DownloadPackPlanDto {
        private final String packId;
        private final String hash;
        private final long size;
        private final PackedManifestFileDto[] files;
        private final DownloadPlanStepDto[] steps;

        public DownloadPackPlanDto(String packId, String hash, long size, PackedManifestFileDto[] files, DownloadPlanStepDto[] steps) {
            this.packId = packId;
            this.hash = hash;
            this.size = size;
            this.files = files;
            this.steps = steps;
        }

        public String packId() {
            return this.packId;
        }

        public String hash() {
            return this.hash;
        }

        public long size() {
            return this.size;
        }

        public PackedManifestFileDto[] files() {
            return this.files;
        }

        public DownloadPlanStepDto[] steps() {
            return this.steps;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            DownloadPackPlanDto other = (DownloadPackPlanDto) o;
            return java.util.Objects.equals(this.packId, other.packId) && java.util.Objects.equals(this.hash, other.hash) && this.size == other.size && java.util.Objects.equals(this.files, other.files) && java.util.Objects.equals(this.steps, other.steps);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.packId, this.hash, this.size, this.files, this.steps);
        }

        @Override
        public String toString() {
            return "DownloadPackPlanDto[" + "packId=" + this.packId + ", " + "hash=" + this.hash + ", " + "size=" + this.size + ", " + "files=" + this.files + ", " + "steps=" + this.steps + "]";
        }

    
    }

    public static final class DownloadPlanDto {
        private final String worldId;
        private final String snapshotId;
        private final DownloadPlanEntryDto[] downloads;
        private final DownloadPackPlanDto nonRegionPackDownload;
        private final DownloadPackPlanDto[] regionBundleDownloads;
        private final String[] retainedPaths;
        private final SyncPolicyDto syncPolicy;

        public DownloadPlanDto(String worldId, String snapshotId, DownloadPlanEntryDto[] downloads, DownloadPackPlanDto nonRegionPackDownload, DownloadPackPlanDto[] regionBundleDownloads, String[] retainedPaths, SyncPolicyDto syncPolicy) {
            this.worldId = worldId;
            this.snapshotId = snapshotId;
            this.downloads = downloads;
            this.nonRegionPackDownload = nonRegionPackDownload;
            this.regionBundleDownloads = regionBundleDownloads;
            this.retainedPaths = retainedPaths;
            this.syncPolicy = syncPolicy;
        }

        public String worldId() {
            return this.worldId;
        }

        public String snapshotId() {
            return this.snapshotId;
        }

        public DownloadPlanEntryDto[] downloads() {
            return this.downloads;
        }

        public DownloadPackPlanDto nonRegionPackDownload() {
            return this.nonRegionPackDownload;
        }

        public DownloadPackPlanDto[] regionBundleDownloads() {
            return this.regionBundleDownloads;
        }

        public String[] retainedPaths() {
            return this.retainedPaths;
        }

        public SyncPolicyDto syncPolicy() {
            return this.syncPolicy;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            DownloadPlanDto other = (DownloadPlanDto) o;
            return java.util.Objects.equals(this.worldId, other.worldId) && java.util.Objects.equals(this.snapshotId, other.snapshotId) && java.util.Objects.equals(this.downloads, other.downloads) && java.util.Objects.equals(this.nonRegionPackDownload, other.nonRegionPackDownload) && java.util.Objects.equals(this.regionBundleDownloads, other.regionBundleDownloads) && java.util.Objects.equals(this.retainedPaths, other.retainedPaths) && java.util.Objects.equals(this.syncPolicy, other.syncPolicy);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.worldId, this.snapshotId, this.downloads, this.nonRegionPackDownload, this.regionBundleDownloads, this.retainedPaths, this.syncPolicy);
        }

        @Override
        public String toString() {
            return "DownloadPlanDto[" + "worldId=" + this.worldId + ", " + "snapshotId=" + this.snapshotId + ", " + "downloads=" + this.downloads + ", " + "nonRegionPackDownload=" + this.nonRegionPackDownload + ", " + "regionBundleDownloads=" + this.regionBundleDownloads + ", " + "retainedPaths=" + this.retainedPaths + ", " + "syncPolicy=" + this.syncPolicy + "]";
        }

    
    }

    public static final class SyncPolicyDto {
        private final int maxParallelDownloads;
        private final int maxConcurrentUploadPreparations;
        private final int maxConcurrentUploads;
        private final int maxUploadStartsPerSecond;
        private final int retryBaseDelayMs;
        private final int retryMaxDelayMs;
        private final long maxUploadBodyBytes;

        public SyncPolicyDto(int maxParallelDownloads, int maxConcurrentUploadPreparations, int maxConcurrentUploads, int maxUploadStartsPerSecond, int retryBaseDelayMs, int retryMaxDelayMs, long maxUploadBodyBytes) {
            this.maxParallelDownloads = maxParallelDownloads;
            this.maxConcurrentUploadPreparations = maxConcurrentUploadPreparations;
            this.maxConcurrentUploads = maxConcurrentUploads;
            this.maxUploadStartsPerSecond = maxUploadStartsPerSecond;
            this.retryBaseDelayMs = retryBaseDelayMs;
            this.retryMaxDelayMs = retryMaxDelayMs;
            this.maxUploadBodyBytes = maxUploadBodyBytes;
        }

        public int maxParallelDownloads() {
            return this.maxParallelDownloads;
        }

        public int maxConcurrentUploadPreparations() {
            return this.maxConcurrentUploadPreparations;
        }

        public int maxConcurrentUploads() {
            return this.maxConcurrentUploads;
        }

        public int maxUploadStartsPerSecond() {
            return this.maxUploadStartsPerSecond;
        }

        public int retryBaseDelayMs() {
            return this.retryBaseDelayMs;
        }

        public int retryMaxDelayMs() {
            return this.retryMaxDelayMs;
        }

        public long maxUploadBodyBytes() {
            return this.maxUploadBodyBytes;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            SyncPolicyDto other = (SyncPolicyDto) o;
            return this.maxParallelDownloads == other.maxParallelDownloads && this.maxConcurrentUploadPreparations == other.maxConcurrentUploadPreparations && this.maxConcurrentUploads == other.maxConcurrentUploads && this.maxUploadStartsPerSecond == other.maxUploadStartsPerSecond && this.retryBaseDelayMs == other.retryBaseDelayMs && this.retryMaxDelayMs == other.retryMaxDelayMs && this.maxUploadBodyBytes == other.maxUploadBodyBytes;
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.maxParallelDownloads, this.maxConcurrentUploadPreparations, this.maxConcurrentUploads, this.maxUploadStartsPerSecond, this.retryBaseDelayMs, this.retryMaxDelayMs, this.maxUploadBodyBytes);
        }

        @Override
        public String toString() {
            return "SyncPolicyDto[" + "maxParallelDownloads=" + this.maxParallelDownloads + ", " + "maxConcurrentUploadPreparations=" + this.maxConcurrentUploadPreparations + ", " + "maxConcurrentUploads=" + this.maxConcurrentUploads + ", " + "maxUploadStartsPerSecond=" + this.maxUploadStartsPerSecond + ", " + "retryBaseDelayMs=" + this.retryBaseDelayMs + ", " + "retryMaxDelayMs=" + this.retryMaxDelayMs + ", " + "maxUploadBodyBytes=" + this.maxUploadBodyBytes + "]";
        }

    
    }

    public static final class UncleanShutdownWarningDto {
        private final String hostUuid;
        private final String hostPlayerName;
        private final String phase;
        private final long runtimeEpoch;
        private final String recordedAt;

        public UncleanShutdownWarningDto(String hostUuid, String hostPlayerName, String phase, long runtimeEpoch, String recordedAt) {
            this.hostUuid = hostUuid;
            this.hostPlayerName = hostPlayerName;
            this.phase = phase;
            this.runtimeEpoch = runtimeEpoch;
            this.recordedAt = recordedAt;
        }

        public String hostUuid() {
            return this.hostUuid;
        }

        public String hostPlayerName() {
            return this.hostPlayerName;
        }

        public String phase() {
            return this.phase;
        }

        public long runtimeEpoch() {
            return this.runtimeEpoch;
        }

        public String recordedAt() {
            return this.recordedAt;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            UncleanShutdownWarningDto other = (UncleanShutdownWarningDto) o;
            return java.util.Objects.equals(this.hostUuid, other.hostUuid) && java.util.Objects.equals(this.hostPlayerName, other.hostPlayerName) && java.util.Objects.equals(this.phase, other.phase) && this.runtimeEpoch == other.runtimeEpoch && java.util.Objects.equals(this.recordedAt, other.recordedAt);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.hostUuid, this.hostPlayerName, this.phase, this.runtimeEpoch, this.recordedAt);
        }

        @Override
        public String toString() {
            return "UncleanShutdownWarningDto[" + "hostUuid=" + this.hostUuid + ", " + "hostPlayerName=" + this.hostPlayerName + ", " + "phase=" + this.phase + ", " + "runtimeEpoch=" + this.runtimeEpoch + ", " + "recordedAt=" + this.recordedAt + "]";
        }

    
    }

    public static final class WorldRuntimeStatusDto {
        private final String worldId;
        private final String phase;
        private final long runtimeEpoch;
        private final String hostUuid;
        private final String hostPlayerName;
        private final String candidateUuid;
        private final String candidatePlayerName;
        private final String joinTarget;
        private final String startupDeadlineAt;
        private final String runtimeTokenIssuedAt;
        private final String lastProgressAt;
        private final String revokedAt;
        private final StartupProgressDto startupProgress;
        private final UncleanShutdownWarningDto uncleanShutdownWarning;
        private final String hostMinecraftVersion;
        private final Long suggestedPollIntervalMs;

        public WorldRuntimeStatusDto(String worldId, String phase, long runtimeEpoch, String hostUuid, String hostPlayerName, String candidateUuid, String candidatePlayerName, String joinTarget, String startupDeadlineAt, String runtimeTokenIssuedAt, String lastProgressAt, String revokedAt, StartupProgressDto startupProgress, UncleanShutdownWarningDto uncleanShutdownWarning, String hostMinecraftVersion, Long suggestedPollIntervalMs) {
            this.worldId = worldId;
            this.phase = phase;
            this.runtimeEpoch = runtimeEpoch;
            this.hostUuid = hostUuid;
            this.hostPlayerName = hostPlayerName;
            this.candidateUuid = candidateUuid;
            this.candidatePlayerName = candidatePlayerName;
            this.joinTarget = joinTarget;
            this.startupDeadlineAt = startupDeadlineAt;
            this.runtimeTokenIssuedAt = runtimeTokenIssuedAt;
            this.lastProgressAt = lastProgressAt;
            this.revokedAt = revokedAt;
            this.startupProgress = startupProgress;
            this.uncleanShutdownWarning = uncleanShutdownWarning;
            this.hostMinecraftVersion = hostMinecraftVersion;
            this.suggestedPollIntervalMs = suggestedPollIntervalMs;
        }

        public String worldId() {
            return this.worldId;
        }

        public String phase() {
            return this.phase;
        }

        public long runtimeEpoch() {
            return this.runtimeEpoch;
        }

        public String hostUuid() {
            return this.hostUuid;
        }

        public String hostPlayerName() {
            return this.hostPlayerName;
        }

        public String candidateUuid() {
            return this.candidateUuid;
        }

        public String candidatePlayerName() {
            return this.candidatePlayerName;
        }

        public String joinTarget() {
            return this.joinTarget;
        }

        public String startupDeadlineAt() {
            return this.startupDeadlineAt;
        }

        public String runtimeTokenIssuedAt() {
            return this.runtimeTokenIssuedAt;
        }

        public String lastProgressAt() {
            return this.lastProgressAt;
        }

        public String revokedAt() {
            return this.revokedAt;
        }

        public StartupProgressDto startupProgress() {
            return this.startupProgress;
        }

        public UncleanShutdownWarningDto uncleanShutdownWarning() {
            return this.uncleanShutdownWarning;
        }

        public String hostMinecraftVersion() {
            return this.hostMinecraftVersion;
        }

        public Long suggestedPollIntervalMs() {
            return this.suggestedPollIntervalMs;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            WorldRuntimeStatusDto other = (WorldRuntimeStatusDto) o;
            return java.util.Objects.equals(this.worldId, other.worldId) && java.util.Objects.equals(this.phase, other.phase) && this.runtimeEpoch == other.runtimeEpoch && java.util.Objects.equals(this.hostUuid, other.hostUuid) && java.util.Objects.equals(this.hostPlayerName, other.hostPlayerName) && java.util.Objects.equals(this.candidateUuid, other.candidateUuid) && java.util.Objects.equals(this.candidatePlayerName, other.candidatePlayerName) && java.util.Objects.equals(this.joinTarget, other.joinTarget) && java.util.Objects.equals(this.startupDeadlineAt, other.startupDeadlineAt) && java.util.Objects.equals(this.runtimeTokenIssuedAt, other.runtimeTokenIssuedAt) && java.util.Objects.equals(this.lastProgressAt, other.lastProgressAt) && java.util.Objects.equals(this.revokedAt, other.revokedAt) && java.util.Objects.equals(this.startupProgress, other.startupProgress) && java.util.Objects.equals(this.uncleanShutdownWarning, other.uncleanShutdownWarning) && java.util.Objects.equals(this.hostMinecraftVersion, other.hostMinecraftVersion) && java.util.Objects.equals(this.suggestedPollIntervalMs, other.suggestedPollIntervalMs);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.worldId, this.phase, this.runtimeEpoch, this.hostUuid, this.hostPlayerName, this.candidateUuid, this.candidatePlayerName, this.joinTarget, this.startupDeadlineAt, this.runtimeTokenIssuedAt, this.lastProgressAt, this.revokedAt, this.startupProgress, this.uncleanShutdownWarning, this.hostMinecraftVersion, this.suggestedPollIntervalMs);
        }

        @Override
        public String toString() {
            return "WorldRuntimeStatusDto[" + "worldId=" + this.worldId + ", " + "phase=" + this.phase + ", " + "runtimeEpoch=" + this.runtimeEpoch + ", " + "hostUuid=" + this.hostUuid + ", " + "hostPlayerName=" + this.hostPlayerName + ", " + "candidateUuid=" + this.candidateUuid + ", " + "candidatePlayerName=" + this.candidatePlayerName + ", " + "joinTarget=" + this.joinTarget + ", " + "startupDeadlineAt=" + this.startupDeadlineAt + ", " + "runtimeTokenIssuedAt=" + this.runtimeTokenIssuedAt + ", " + "lastProgressAt=" + this.lastProgressAt + ", " + "revokedAt=" + this.revokedAt + ", " + "startupProgress=" + this.startupProgress + ", " + "uncleanShutdownWarning=" + this.uncleanShutdownWarning + ", " + "hostMinecraftVersion=" + this.hostMinecraftVersion + ", " + "suggestedPollIntervalMs=" + this.suggestedPollIntervalMs + "]";
        }

        /** Pre-pacing arity: servers without pacing suggestions leave the field null. */
        public WorldRuntimeStatusDto(
                String worldId,
                String phase,
                long runtimeEpoch,
                String hostUuid,
                String hostPlayerName,
                String candidateUuid,
                String candidatePlayerName,
                String joinTarget,
                String startupDeadlineAt,
                String runtimeTokenIssuedAt,
                String lastProgressAt,
                String revokedAt,
                StartupProgressDto startupProgress,
                UncleanShutdownWarningDto uncleanShutdownWarning,
                String hostMinecraftVersion
        ) {
            this(
                    worldId,
                    phase,
                    runtimeEpoch,
                    hostUuid,
                    hostPlayerName,
                    candidateUuid,
                    candidatePlayerName,
                    joinTarget,
                    startupDeadlineAt,
                    runtimeTokenIssuedAt,
                    lastProgressAt,
                    revokedAt,
                    startupProgress,
                    uncleanShutdownWarning,
                    hostMinecraftVersion,
                    null
            );
        }

        public WorldRuntimeStatusDto(
                String worldId,
                String phase,
                long runtimeEpoch,
                String hostUuid,
                String hostPlayerName,
                String candidateUuid,
                String candidatePlayerName,
                String joinTarget,
                String startupDeadlineAt,
                String runtimeTokenIssuedAt,
                String lastProgressAt,
                StartupProgressDto startupProgress
        ) {
            this(
                    worldId,
                    phase,
                    runtimeEpoch,
                    hostUuid,
                    hostPlayerName,
                    candidateUuid,
                    candidatePlayerName,
                    joinTarget,
                    startupDeadlineAt,
                    runtimeTokenIssuedAt,
                    lastProgressAt,
                    null,
                    startupProgress,
                    null,
                    null
            );
        }
    
    }

    public static final class HostAssignmentDto {
        private final String worldId;
        private final String playerUuid;
        private final String playerName;
        private final long runtimeEpoch;
        private final String hostToken;
        private final String startupDeadlineAt;

        public HostAssignmentDto(String worldId, String playerUuid, String playerName, long runtimeEpoch, String hostToken, String startupDeadlineAt) {
            this.worldId = worldId;
            this.playerUuid = playerUuid;
            this.playerName = playerName;
            this.runtimeEpoch = runtimeEpoch;
            this.hostToken = hostToken;
            this.startupDeadlineAt = startupDeadlineAt;
        }

        public String worldId() {
            return this.worldId;
        }

        public String playerUuid() {
            return this.playerUuid;
        }

        public String playerName() {
            return this.playerName;
        }

        public long runtimeEpoch() {
            return this.runtimeEpoch;
        }

        public String hostToken() {
            return this.hostToken;
        }

        public String startupDeadlineAt() {
            return this.startupDeadlineAt;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            HostAssignmentDto other = (HostAssignmentDto) o;
            return java.util.Objects.equals(this.worldId, other.worldId) && java.util.Objects.equals(this.playerUuid, other.playerUuid) && java.util.Objects.equals(this.playerName, other.playerName) && this.runtimeEpoch == other.runtimeEpoch && java.util.Objects.equals(this.hostToken, other.hostToken) && java.util.Objects.equals(this.startupDeadlineAt, other.startupDeadlineAt);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.worldId, this.playerUuid, this.playerName, this.runtimeEpoch, this.hostToken, this.startupDeadlineAt);
        }

        @Override
        public String toString() {
            return "HostAssignmentDto[" + "worldId=" + this.worldId + ", " + "playerUuid=" + this.playerUuid + ", " + "playerName=" + this.playerName + ", " + "runtimeEpoch=" + this.runtimeEpoch + ", " + "hostToken=" + this.hostToken + ", " + "startupDeadlineAt=" + this.startupDeadlineAt + "]";
        }

    
    }

    public static final class HostHeartbeatMembershipDto {
        private final String playerUuid;
        private final String playerName;
        private final boolean canUseCommands;

        public HostHeartbeatMembershipDto(String playerUuid, String playerName, boolean canUseCommands) {
            this.playerUuid = playerUuid;
            this.playerName = playerName;
            this.canUseCommands = canUseCommands;
        }

        public String playerUuid() {
            return this.playerUuid;
        }

        public String playerName() {
            return this.playerName;
        }

        public boolean canUseCommands() {
            return this.canUseCommands;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            HostHeartbeatMembershipDto other = (HostHeartbeatMembershipDto) o;
            return java.util.Objects.equals(this.playerUuid, other.playerUuid) && java.util.Objects.equals(this.playerName, other.playerName) && this.canUseCommands == other.canUseCommands;
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.playerUuid, this.playerName, this.canUseCommands);
        }

        @Override
        public String toString() {
            return "HostHeartbeatMembershipDto[" + "playerUuid=" + this.playerUuid + ", " + "playerName=" + this.playerName + ", " + "canUseCommands=" + this.canUseCommands + "]";
        }

    
    }

    /**
     * Response to a host gamerule report (POST /worlds/:id/host-gamerules):
     * the stored settings after the merge plus the new revision, so the host
     * can record the revision as applied without re-applying its own values.
     */
    public static final class HostGameRulesReportResponseDto {
        private final WorldSettingsDto settings;
        private final Long settingsRevision;

        public HostGameRulesReportResponseDto(WorldSettingsDto settings, Long settingsRevision) {
            this.settings = settings;
            this.settingsRevision = settingsRevision;
        }

        public WorldSettingsDto settings() {
            return this.settings;
        }

        public Long settingsRevision() {
            return this.settingsRevision;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            HostGameRulesReportResponseDto other = (HostGameRulesReportResponseDto) o;
            return java.util.Objects.equals(this.settings, other.settings) && java.util.Objects.equals(this.settingsRevision, other.settingsRevision);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.settings, this.settingsRevision);
        }

        @Override
        public String toString() {
            return "HostGameRulesReportResponseDto[" + "settings=" + this.settings + ", " + "settingsRevision=" + this.settingsRevision + "]";
        }

    
    }

    /** A player on the hosted server, as carried by realtime presence frames. */
    public static final class RoomPlayerDto {
        private final String playerUuid;
        private final String playerName;

        public RoomPlayerDto(String playerUuid, String playerName) {
            this.playerUuid = playerUuid;
            this.playerName = playerName;
        }

        public String playerUuid() {
            return this.playerUuid;
        }

        public String playerName() {
            return this.playerName;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            RoomPlayerDto other = (RoomPlayerDto) o;
            return java.util.Objects.equals(this.playerUuid, other.playerUuid) && java.util.Objects.equals(this.playerName, other.playerName);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.playerUuid, this.playerName);
        }

        @Override
        public String toString() {
            return "RoomPlayerDto[" + "playerUuid=" + this.playerUuid + ", " + "playerName=" + this.playerName + "]";
        }

    
    }

    /**
     * One pushed change notification from the realtime channel (0.3.0 wire,
     * protocol v1). {@code runtime} rides along on runtime-changed so hot
     * paths need no follow-up fetch; other kinds are invalidations answered
     * by the existing HTTP reads.
     */
    public static final class RealtimeEventDto {
        private final String worldId;
        private final String kind;
        private final WorldRuntimeStatusDto runtime;
        private final List<RoomPlayerDto> roomPlayers;

        public RealtimeEventDto(String worldId, String kind, WorldRuntimeStatusDto runtime, List<RoomPlayerDto> roomPlayers) {
            this.worldId = worldId;
            this.kind = kind;
            this.runtime = runtime;
            this.roomPlayers = roomPlayers;
        }

        public String worldId() {
            return this.worldId;
        }

        public String kind() {
            return this.kind;
        }

        public WorldRuntimeStatusDto runtime() {
            return this.runtime;
        }

        public List<RoomPlayerDto> roomPlayers() {
            return this.roomPlayers;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            RealtimeEventDto other = (RealtimeEventDto) o;
            return java.util.Objects.equals(this.worldId, other.worldId) && java.util.Objects.equals(this.kind, other.kind) && java.util.Objects.equals(this.runtime, other.runtime) && java.util.Objects.equals(this.roomPlayers, other.roomPlayers);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.worldId, this.kind, this.runtime, this.roomPlayers);
        }

        @Override
        public String toString() {
            return "RealtimeEventDto[" + "worldId=" + this.worldId + ", " + "kind=" + this.kind + ", " + "runtime=" + this.runtime + ", " + "roomPlayers=" + this.roomPlayers + "]";
        }

    
    }

    /** Envelope for server frames on the realtime WebSocket. */
    public static final class RealtimeFrameDto {
        private final Integer v;
        private final String type;
        private final RealtimeEventDto event;

        public RealtimeFrameDto(Integer v, String type, RealtimeEventDto event) {
            this.v = v;
            this.type = type;
            this.event = event;
        }

        public Integer v() {
            return this.v;
        }

        public String type() {
            return this.type;
        }

        public RealtimeEventDto event() {
            return this.event;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            RealtimeFrameDto other = (RealtimeFrameDto) o;
            return java.util.Objects.equals(this.v, other.v) && java.util.Objects.equals(this.type, other.type) && java.util.Objects.equals(this.event, other.event);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.v, this.type, this.event);
        }

        @Override
        public String toString() {
            return "RealtimeFrameDto[" + "v=" + this.v + ", " + "type=" + this.type + ", " + "event=" + this.event + "]";
        }

    
    }

    /**
     * The heartbeat response body is a flat superset of {@link WorldRuntimeStatusDto}:
     * the same runtime fields at the top level plus the world's active membership
     * list. Older clients bind the identical body to WorldRuntimeStatusDto and
     * ignore the extra field, so this record must mirror it field-for-field.
     */
    public static final class HostHeartbeatResponseDto {
        private final String worldId;
        private final String phase;
        private final long runtimeEpoch;
        private final String hostUuid;
        private final String hostPlayerName;
        private final String candidateUuid;
        private final String candidatePlayerName;
        private final String joinTarget;
        private final String startupDeadlineAt;
        private final String runtimeTokenIssuedAt;
        private final String lastProgressAt;
        private final String revokedAt;
        private final StartupProgressDto startupProgress;
        private final UncleanShutdownWarningDto uncleanShutdownWarning;
        private final String hostMinecraftVersion;
        private final HostHeartbeatMembershipDto[] memberships;
        private final WorldSettingsDto settings;
        private final Long settingsRevision;
        private final Long suggestedHeartbeatIntervalMs;
        private final Long suggestedAutosaveIntervalMs;

        public HostHeartbeatResponseDto(String worldId, String phase, long runtimeEpoch, String hostUuid, String hostPlayerName, String candidateUuid, String candidatePlayerName, String joinTarget, String startupDeadlineAt, String runtimeTokenIssuedAt, String lastProgressAt, String revokedAt, StartupProgressDto startupProgress, UncleanShutdownWarningDto uncleanShutdownWarning, String hostMinecraftVersion, HostHeartbeatMembershipDto[] memberships, WorldSettingsDto settings, Long settingsRevision, Long suggestedHeartbeatIntervalMs, Long suggestedAutosaveIntervalMs) {
            this.worldId = worldId;
            this.phase = phase;
            this.runtimeEpoch = runtimeEpoch;
            this.hostUuid = hostUuid;
            this.hostPlayerName = hostPlayerName;
            this.candidateUuid = candidateUuid;
            this.candidatePlayerName = candidatePlayerName;
            this.joinTarget = joinTarget;
            this.startupDeadlineAt = startupDeadlineAt;
            this.runtimeTokenIssuedAt = runtimeTokenIssuedAt;
            this.lastProgressAt = lastProgressAt;
            this.revokedAt = revokedAt;
            this.startupProgress = startupProgress;
            this.uncleanShutdownWarning = uncleanShutdownWarning;
            this.hostMinecraftVersion = hostMinecraftVersion;
            this.memberships = memberships;
            this.settings = settings;
            this.settingsRevision = settingsRevision;
            this.suggestedHeartbeatIntervalMs = suggestedHeartbeatIntervalMs;
            this.suggestedAutosaveIntervalMs = suggestedAutosaveIntervalMs;
        }

        public String worldId() {
            return this.worldId;
        }

        public String phase() {
            return this.phase;
        }

        public long runtimeEpoch() {
            return this.runtimeEpoch;
        }

        public String hostUuid() {
            return this.hostUuid;
        }

        public String hostPlayerName() {
            return this.hostPlayerName;
        }

        public String candidateUuid() {
            return this.candidateUuid;
        }

        public String candidatePlayerName() {
            return this.candidatePlayerName;
        }

        public String joinTarget() {
            return this.joinTarget;
        }

        public String startupDeadlineAt() {
            return this.startupDeadlineAt;
        }

        public String runtimeTokenIssuedAt() {
            return this.runtimeTokenIssuedAt;
        }

        public String lastProgressAt() {
            return this.lastProgressAt;
        }

        public String revokedAt() {
            return this.revokedAt;
        }

        public StartupProgressDto startupProgress() {
            return this.startupProgress;
        }

        public UncleanShutdownWarningDto uncleanShutdownWarning() {
            return this.uncleanShutdownWarning;
        }

        public String hostMinecraftVersion() {
            return this.hostMinecraftVersion;
        }

        public HostHeartbeatMembershipDto[] memberships() {
            return this.memberships;
        }

        public WorldSettingsDto settings() {
            return this.settings;
        }

        public Long settingsRevision() {
            return this.settingsRevision;
        }

        public Long suggestedHeartbeatIntervalMs() {
            return this.suggestedHeartbeatIntervalMs;
        }

        public Long suggestedAutosaveIntervalMs() {
            return this.suggestedAutosaveIntervalMs;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            HostHeartbeatResponseDto other = (HostHeartbeatResponseDto) o;
            return java.util.Objects.equals(this.worldId, other.worldId) && java.util.Objects.equals(this.phase, other.phase) && this.runtimeEpoch == other.runtimeEpoch && java.util.Objects.equals(this.hostUuid, other.hostUuid) && java.util.Objects.equals(this.hostPlayerName, other.hostPlayerName) && java.util.Objects.equals(this.candidateUuid, other.candidateUuid) && java.util.Objects.equals(this.candidatePlayerName, other.candidatePlayerName) && java.util.Objects.equals(this.joinTarget, other.joinTarget) && java.util.Objects.equals(this.startupDeadlineAt, other.startupDeadlineAt) && java.util.Objects.equals(this.runtimeTokenIssuedAt, other.runtimeTokenIssuedAt) && java.util.Objects.equals(this.lastProgressAt, other.lastProgressAt) && java.util.Objects.equals(this.revokedAt, other.revokedAt) && java.util.Objects.equals(this.startupProgress, other.startupProgress) && java.util.Objects.equals(this.uncleanShutdownWarning, other.uncleanShutdownWarning) && java.util.Objects.equals(this.hostMinecraftVersion, other.hostMinecraftVersion) && java.util.Objects.equals(this.memberships, other.memberships) && java.util.Objects.equals(this.settings, other.settings) && java.util.Objects.equals(this.settingsRevision, other.settingsRevision) && java.util.Objects.equals(this.suggestedHeartbeatIntervalMs, other.suggestedHeartbeatIntervalMs) && java.util.Objects.equals(this.suggestedAutosaveIntervalMs, other.suggestedAutosaveIntervalMs);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.worldId, this.phase, this.runtimeEpoch, this.hostUuid, this.hostPlayerName, this.candidateUuid, this.candidatePlayerName, this.joinTarget, this.startupDeadlineAt, this.runtimeTokenIssuedAt, this.lastProgressAt, this.revokedAt, this.startupProgress, this.uncleanShutdownWarning, this.hostMinecraftVersion, this.memberships, this.settings, this.settingsRevision, this.suggestedHeartbeatIntervalMs, this.suggestedAutosaveIntervalMs);
        }

        @Override
        public String toString() {
            return "HostHeartbeatResponseDto[" + "worldId=" + this.worldId + ", " + "phase=" + this.phase + ", " + "runtimeEpoch=" + this.runtimeEpoch + ", " + "hostUuid=" + this.hostUuid + ", " + "hostPlayerName=" + this.hostPlayerName + ", " + "candidateUuid=" + this.candidateUuid + ", " + "candidatePlayerName=" + this.candidatePlayerName + ", " + "joinTarget=" + this.joinTarget + ", " + "startupDeadlineAt=" + this.startupDeadlineAt + ", " + "runtimeTokenIssuedAt=" + this.runtimeTokenIssuedAt + ", " + "lastProgressAt=" + this.lastProgressAt + ", " + "revokedAt=" + this.revokedAt + ", " + "startupProgress=" + this.startupProgress + ", " + "uncleanShutdownWarning=" + this.uncleanShutdownWarning + ", " + "hostMinecraftVersion=" + this.hostMinecraftVersion + ", " + "memberships=" + this.memberships + ", " + "settings=" + this.settings + ", " + "settingsRevision=" + this.settingsRevision + ", " + "suggestedHeartbeatIntervalMs=" + this.suggestedHeartbeatIntervalMs + ", " + "suggestedAutosaveIntervalMs=" + this.suggestedAutosaveIntervalMs + "]";
        }

        public WorldRuntimeStatusDto toRuntimeStatus() {
            return new WorldRuntimeStatusDto(
                    worldId,
                    phase,
                    runtimeEpoch,
                    hostUuid,
                    hostPlayerName,
                    candidateUuid,
                    candidatePlayerName,
                    joinTarget,
                    startupDeadlineAt,
                    runtimeTokenIssuedAt,
                    lastProgressAt,
                    revokedAt,
                    startupProgress,
                    uncleanShutdownWarning,
                    hostMinecraftVersion
            );
        }
    
    }

    public static final class EnterSessionResponseDto {
        private final String action;
        private final WorldSummaryDto world;
        private final SnapshotManifestDto latestManifest;
        private final WorldRuntimeStatusDto runtime;
        private final HostAssignmentDto assignment;
        private final String waiterSessionId;
        private final HostModDto[] lastSnapshotHostMods;

        public EnterSessionResponseDto(String action, WorldSummaryDto world, SnapshotManifestDto latestManifest, WorldRuntimeStatusDto runtime, HostAssignmentDto assignment, String waiterSessionId, HostModDto[] lastSnapshotHostMods) {
            this.action = action;
            this.world = world;
            this.latestManifest = latestManifest;
            this.runtime = runtime;
            this.assignment = assignment;
            this.waiterSessionId = waiterSessionId;
            this.lastSnapshotHostMods = lastSnapshotHostMods;
        }

        public String action() {
            return this.action;
        }

        public WorldSummaryDto world() {
            return this.world;
        }

        public SnapshotManifestDto latestManifest() {
            return this.latestManifest;
        }

        public WorldRuntimeStatusDto runtime() {
            return this.runtime;
        }

        public HostAssignmentDto assignment() {
            return this.assignment;
        }

        public String waiterSessionId() {
            return this.waiterSessionId;
        }

        public HostModDto[] lastSnapshotHostMods() {
            return this.lastSnapshotHostMods;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            EnterSessionResponseDto other = (EnterSessionResponseDto) o;
            return java.util.Objects.equals(this.action, other.action) && java.util.Objects.equals(this.world, other.world) && java.util.Objects.equals(this.latestManifest, other.latestManifest) && java.util.Objects.equals(this.runtime, other.runtime) && java.util.Objects.equals(this.assignment, other.assignment) && java.util.Objects.equals(this.waiterSessionId, other.waiterSessionId) && java.util.Objects.equals(this.lastSnapshotHostMods, other.lastSnapshotHostMods);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.action, this.world, this.latestManifest, this.runtime, this.assignment, this.waiterSessionId, this.lastSnapshotHostMods);
        }

        @Override
        public String toString() {
            return "EnterSessionResponseDto[" + "action=" + this.action + ", " + "world=" + this.world + ", " + "latestManifest=" + this.latestManifest + ", " + "runtime=" + this.runtime + ", " + "assignment=" + this.assignment + ", " + "waiterSessionId=" + this.waiterSessionId + ", " + "lastSnapshotHostMods=" + this.lastSnapshotHostMods + "]";
        }

    
    }

    /** One gameplay mod a host had installed; name is the display name when the loader has one. */
    public static final class HostModDto {
        private final String id;
        private final String name;

        public HostModDto(String id, String name) {
            this.id = id;
            this.name = name;
        }

        public String id() {
            return this.id;
        }

        public String name() {
            return this.name;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            HostModDto other = (HostModDto) o;
            return java.util.Objects.equals(this.id, other.id) && java.util.Objects.equals(this.name, other.name);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.id, this.name);
        }

        @Override
        public String toString() {
            return "HostModDto[" + "id=" + this.id + ", " + "name=" + this.name + "]";
        }

    
    }

    public static final class ObserveWaitingResponseDto {
        private final String action;
        private final WorldRuntimeStatusDto runtime;
        private final HostAssignmentDto assignment;
        private final String waiterSessionId;

        public ObserveWaitingResponseDto(String action, WorldRuntimeStatusDto runtime, HostAssignmentDto assignment, String waiterSessionId) {
            this.action = action;
            this.runtime = runtime;
            this.assignment = assignment;
            this.waiterSessionId = waiterSessionId;
        }

        public String action() {
            return this.action;
        }

        public WorldRuntimeStatusDto runtime() {
            return this.runtime;
        }

        public HostAssignmentDto assignment() {
            return this.assignment;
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
            ObserveWaitingResponseDto other = (ObserveWaitingResponseDto) o;
            return java.util.Objects.equals(this.action, other.action) && java.util.Objects.equals(this.runtime, other.runtime) && java.util.Objects.equals(this.assignment, other.assignment) && java.util.Objects.equals(this.waiterSessionId, other.waiterSessionId);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.action, this.runtime, this.assignment, this.waiterSessionId);
        }

        @Override
        public String toString() {
            return "ObserveWaitingResponseDto[" + "action=" + this.action + ", " + "runtime=" + this.runtime + ", " + "assignment=" + this.assignment + ", " + "waiterSessionId=" + this.waiterSessionId + "]";
        }

    
    }

    /**
     * reason refines codes that cover more than one situation (host_not_active:
     * "lease_expired" vs "replaced"); null from older backends.
     */
    public static final class ErrorDto {
        private final String error;
        private final String message;
        private final int status;
        private final String reason;

        public ErrorDto(String error, String message, int status, String reason) {
            this.error = error;
            this.message = message;
            this.status = status;
            this.reason = reason;
        }

        public String error() {
            return this.error;
        }

        public String message() {
            return this.message;
        }

        public int status() {
            return this.status;
        }

        public String reason() {
            return this.reason;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            ErrorDto other = (ErrorDto) o;
            return java.util.Objects.equals(this.error, other.error) && java.util.Objects.equals(this.message, other.message) && this.status == other.status && java.util.Objects.equals(this.reason, other.reason);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.error, this.message, this.status, this.reason);
        }

        @Override
        public String toString() {
            return "ErrorDto[" + "error=" + this.error + ", " + "message=" + this.message + ", " + "status=" + this.status + ", " + "reason=" + this.reason + "]";
        }

        public ErrorDto(String error, String message, int status) {
            this(error, message, status, null);
        }
    
    }

    /**
     * The merged guest beat (0.4.1 backend): a FLAT superset of the presence
     * ack carrying the resolved runtime status (minus its updatedAt; the
     * presence ack owns that name) plus the latest snapshot id. One call
     * replaces the old runtime poll, presence beat, and snapshot-id check;
     * used only for reconnect resync, push-triggered probes, and the
     * disconnected fallback lane.
     */
    public static final class GuestHeartbeatResponseDto {
        private final String worldId;
        private final boolean present;
        private final String updatedAt;
        private final String expiresAt;
        private final Long suggestedIntervalMs;
        private final String phase;
        private final long runtimeEpoch;
        private final String hostUuid;
        private final String hostPlayerName;
        private final String candidateUuid;
        private final String candidatePlayerName;
        private final String joinTarget;
        private final String startupDeadlineAt;
        private final String runtimeTokenIssuedAt;
        private final String lastProgressAt;
        private final String revokedAt;
        private final StartupProgressDto startupProgress;
        private final UncleanShutdownWarningDto uncleanShutdownWarning;
        private final String hostMinecraftVersion;
        private final String lastSnapshotId;

        public GuestHeartbeatResponseDto(String worldId, boolean present, String updatedAt, String expiresAt, Long suggestedIntervalMs, String phase, long runtimeEpoch, String hostUuid, String hostPlayerName, String candidateUuid, String candidatePlayerName, String joinTarget, String startupDeadlineAt, String runtimeTokenIssuedAt, String lastProgressAt, String revokedAt, StartupProgressDto startupProgress, UncleanShutdownWarningDto uncleanShutdownWarning, String hostMinecraftVersion, String lastSnapshotId) {
            this.worldId = worldId;
            this.present = present;
            this.updatedAt = updatedAt;
            this.expiresAt = expiresAt;
            this.suggestedIntervalMs = suggestedIntervalMs;
            this.phase = phase;
            this.runtimeEpoch = runtimeEpoch;
            this.hostUuid = hostUuid;
            this.hostPlayerName = hostPlayerName;
            this.candidateUuid = candidateUuid;
            this.candidatePlayerName = candidatePlayerName;
            this.joinTarget = joinTarget;
            this.startupDeadlineAt = startupDeadlineAt;
            this.runtimeTokenIssuedAt = runtimeTokenIssuedAt;
            this.lastProgressAt = lastProgressAt;
            this.revokedAt = revokedAt;
            this.startupProgress = startupProgress;
            this.uncleanShutdownWarning = uncleanShutdownWarning;
            this.hostMinecraftVersion = hostMinecraftVersion;
            this.lastSnapshotId = lastSnapshotId;
        }

        public String worldId() {
            return this.worldId;
        }

        public boolean present() {
            return this.present;
        }

        public String updatedAt() {
            return this.updatedAt;
        }

        public String expiresAt() {
            return this.expiresAt;
        }

        public Long suggestedIntervalMs() {
            return this.suggestedIntervalMs;
        }

        public String phase() {
            return this.phase;
        }

        public long runtimeEpoch() {
            return this.runtimeEpoch;
        }

        public String hostUuid() {
            return this.hostUuid;
        }

        public String hostPlayerName() {
            return this.hostPlayerName;
        }

        public String candidateUuid() {
            return this.candidateUuid;
        }

        public String candidatePlayerName() {
            return this.candidatePlayerName;
        }

        public String joinTarget() {
            return this.joinTarget;
        }

        public String startupDeadlineAt() {
            return this.startupDeadlineAt;
        }

        public String runtimeTokenIssuedAt() {
            return this.runtimeTokenIssuedAt;
        }

        public String lastProgressAt() {
            return this.lastProgressAt;
        }

        public String revokedAt() {
            return this.revokedAt;
        }

        public StartupProgressDto startupProgress() {
            return this.startupProgress;
        }

        public UncleanShutdownWarningDto uncleanShutdownWarning() {
            return this.uncleanShutdownWarning;
        }

        public String hostMinecraftVersion() {
            return this.hostMinecraftVersion;
        }

        public String lastSnapshotId() {
            return this.lastSnapshotId;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            GuestHeartbeatResponseDto other = (GuestHeartbeatResponseDto) o;
            return java.util.Objects.equals(this.worldId, other.worldId) && this.present == other.present && java.util.Objects.equals(this.updatedAt, other.updatedAt) && java.util.Objects.equals(this.expiresAt, other.expiresAt) && java.util.Objects.equals(this.suggestedIntervalMs, other.suggestedIntervalMs) && java.util.Objects.equals(this.phase, other.phase) && this.runtimeEpoch == other.runtimeEpoch && java.util.Objects.equals(this.hostUuid, other.hostUuid) && java.util.Objects.equals(this.hostPlayerName, other.hostPlayerName) && java.util.Objects.equals(this.candidateUuid, other.candidateUuid) && java.util.Objects.equals(this.candidatePlayerName, other.candidatePlayerName) && java.util.Objects.equals(this.joinTarget, other.joinTarget) && java.util.Objects.equals(this.startupDeadlineAt, other.startupDeadlineAt) && java.util.Objects.equals(this.runtimeTokenIssuedAt, other.runtimeTokenIssuedAt) && java.util.Objects.equals(this.lastProgressAt, other.lastProgressAt) && java.util.Objects.equals(this.revokedAt, other.revokedAt) && java.util.Objects.equals(this.startupProgress, other.startupProgress) && java.util.Objects.equals(this.uncleanShutdownWarning, other.uncleanShutdownWarning) && java.util.Objects.equals(this.hostMinecraftVersion, other.hostMinecraftVersion) && java.util.Objects.equals(this.lastSnapshotId, other.lastSnapshotId);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.worldId, this.present, this.updatedAt, this.expiresAt, this.suggestedIntervalMs, this.phase, this.runtimeEpoch, this.hostUuid, this.hostPlayerName, this.candidateUuid, this.candidatePlayerName, this.joinTarget, this.startupDeadlineAt, this.runtimeTokenIssuedAt, this.lastProgressAt, this.revokedAt, this.startupProgress, this.uncleanShutdownWarning, this.hostMinecraftVersion, this.lastSnapshotId);
        }

        @Override
        public String toString() {
            return "GuestHeartbeatResponseDto[" + "worldId=" + this.worldId + ", " + "present=" + this.present + ", " + "updatedAt=" + this.updatedAt + ", " + "expiresAt=" + this.expiresAt + ", " + "suggestedIntervalMs=" + this.suggestedIntervalMs + ", " + "phase=" + this.phase + ", " + "runtimeEpoch=" + this.runtimeEpoch + ", " + "hostUuid=" + this.hostUuid + ", " + "hostPlayerName=" + this.hostPlayerName + ", " + "candidateUuid=" + this.candidateUuid + ", " + "candidatePlayerName=" + this.candidatePlayerName + ", " + "joinTarget=" + this.joinTarget + ", " + "startupDeadlineAt=" + this.startupDeadlineAt + ", " + "runtimeTokenIssuedAt=" + this.runtimeTokenIssuedAt + ", " + "lastProgressAt=" + this.lastProgressAt + ", " + "revokedAt=" + this.revokedAt + ", " + "startupProgress=" + this.startupProgress + ", " + "uncleanShutdownWarning=" + this.uncleanShutdownWarning + ", " + "hostMinecraftVersion=" + this.hostMinecraftVersion + ", " + "lastSnapshotId=" + this.lastSnapshotId + "]";
        }

        /** The runtime slice, shaped for the existing watcher/verdict logic. */
        public WorldRuntimeStatusDto toRuntimeStatus() {
            return new WorldRuntimeStatusDto(
                    worldId,
                    phase,
                    runtimeEpoch,
                    hostUuid,
                    hostPlayerName,
                    candidateUuid,
                    candidatePlayerName,
                    joinTarget,
                    startupDeadlineAt,
                    runtimeTokenIssuedAt,
                    lastProgressAt,
                    revokedAt,
                    startupProgress,
                    uncleanShutdownWarning,
                    hostMinecraftVersion,
                    suggestedIntervalMs
            );
        }
    
    }
}
