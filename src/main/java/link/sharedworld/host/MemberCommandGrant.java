package link.sharedworld.host;

/**
 * A member's command-permission state while this client hosts their shared world,
 * keyed in the bridge by {@link SharedWorldHostPermissionPolicy#commandGrantKey}.
 * The canonical (hyphenated) UUID and player name ride along so in-game commands
 * can resolve members by name, including offline ones, and address the backend.
 */
public final class MemberCommandGrant {
    private final String playerUuid;
    private final String playerName;
    private final boolean canUseCommands;

    public MemberCommandGrant(String playerUuid, String playerName, boolean canUseCommands) {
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
        MemberCommandGrant other = (MemberCommandGrant) o;
        return java.util.Objects.equals(this.playerUuid, other.playerUuid) && java.util.Objects.equals(this.playerName, other.playerName) && this.canUseCommands == other.canUseCommands;
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(this.playerUuid, this.playerName, this.canUseCommands);
    }

    @Override
    public String toString() {
        return "MemberCommandGrant[" + "playerUuid=" + this.playerUuid + ", " + "playerName=" + this.playerName + ", " + "canUseCommands=" + this.canUseCommands + "]";
    }


}
