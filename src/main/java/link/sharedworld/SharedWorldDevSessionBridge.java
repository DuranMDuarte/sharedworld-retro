package link.sharedworld;


import link.sharedworld.util.J8;import java.util.Map;

import link.sharedworld.host.MemberCommandGrant;

public final class SharedWorldDevSessionBridge {
    private static volatile State state = new State(false, false, false, null, J8.mapOf());

    private SharedWorldDevSessionBridge() {
    }

    public static void updateAuthenticatedSession(boolean currentSessionIsDev, boolean backendAllowsInsecureE4mc) {
        State current = state;
        state = new State(
                currentSessionIsDev,
                backendAllowsInsecureE4mc,
                current.hostingSharedWorld(),
                current.hostingSharedWorldOwnerUuid(),
                current.hostedMemberGrants()
        );
    }

    public static void setHostingSharedWorld(boolean hostingSharedWorld) {
        setHostingSharedWorld(hostingSharedWorld, null);
    }

    public static void setHostingSharedWorld(boolean hostingSharedWorld, String ownerUuid) {
        State current = state;
        state = new State(
                current.currentSessionIsDev(),
                current.backendAllowsInsecureE4mc(),
                hostingSharedWorld,
                normalizeOwnerUuid(hostingSharedWorld ? ownerUuid : null),
                hostingSharedWorld ? current.hostedMemberGrants() : J8.mapOf()
        );
    }

    /**
     * Replace the hosted world's member command grants. Keys must already be
     * {@link link.sharedworld.host.SharedWorldHostPermissionPolicy#commandGrantKey}
     * lookup keys. Ignored (cleared) while not hosting.
     */
    public static void setHostedMemberGrants(Map<String, MemberCommandGrant> grants) {
        State current = state;
        state = new State(
                current.currentSessionIsDev(),
                current.backendAllowsInsecureE4mc(),
                current.hostingSharedWorld(),
                current.hostingSharedWorldOwnerUuid(),
                current.hostingSharedWorld() && grants != null ? J8.mapCopyOf(grants) : J8.mapOf()
        );
    }

    public static boolean isCurrentSessionDev() {
        return state.currentSessionIsDev();
    }

    public static boolean backendAllowsInsecureE4mc() {
        return state.backendAllowsInsecureE4mc();
    }

    public static boolean isHostingSharedWorld() {
        return state.hostingSharedWorld();
    }

    public static String hostingSharedWorldOwnerUuid() {
        return state.hostingSharedWorldOwnerUuid();
    }

    public static Map<String, MemberCommandGrant> hostedMemberGrants() {
        return state.hostedMemberGrants();
    }

    public static boolean isInsecureDialtoneBypassAllowed() {
        State current = state;
        return current.currentSessionIsDev()
                && current.backendAllowsInsecureE4mc()
                && current.hostingSharedWorld();
    }

    /**
     * Ends the hosting session (flag, owner, member grants) while keeping the
     * auth-scoped flags. The bridge holds two lifetimes: hosting-session state
     * ends on world/host teardown, but {@code currentSessionIsDev} and
     * {@code backendAllowsInsecureE4mc} belong to the authenticated backend
     * session and survive until re-auth ({@link #clear()}).
     */
    public static void clearHostingSession() {
        State current = state;
        state = new State(
                current.currentSessionIsDev(),
                current.backendAllowsInsecureE4mc(),
                false,
                null,
                J8.mapOf()
        );
    }

    /** Full reset: auth teardown (session invalidation / re-auth) and client shutdown. */
    public static void clear() {
        state = new State(false, false, false, null, J8.mapOf());
    }

    private static String normalizeOwnerUuid(String ownerUuid) {
        if (ownerUuid == null || J8.isBlank(ownerUuid)) {
            return null;
        }
        return CanonicalPlayerIdentity.normalizeUuidWithHyphens(ownerUuid, "shared world owner UUID");
    }

    public static final class State {
        private final boolean currentSessionIsDev;
        private final boolean backendAllowsInsecureE4mc;
        private final boolean hostingSharedWorld;
        private final String hostingSharedWorldOwnerUuid;
        private final Map<String, MemberCommandGrant> hostedMemberGrants;

        public State(boolean currentSessionIsDev, boolean backendAllowsInsecureE4mc, boolean hostingSharedWorld, String hostingSharedWorldOwnerUuid, Map<String, MemberCommandGrant> hostedMemberGrants) {
            this.currentSessionIsDev = currentSessionIsDev;
            this.backendAllowsInsecureE4mc = backendAllowsInsecureE4mc;
            this.hostingSharedWorld = hostingSharedWorld;
            this.hostingSharedWorldOwnerUuid = hostingSharedWorldOwnerUuid;
            this.hostedMemberGrants = hostedMemberGrants;
        }

        public boolean currentSessionIsDev() {
            return this.currentSessionIsDev;
        }

        public boolean backendAllowsInsecureE4mc() {
            return this.backendAllowsInsecureE4mc;
        }

        public boolean hostingSharedWorld() {
            return this.hostingSharedWorld;
        }

        public String hostingSharedWorldOwnerUuid() {
            return this.hostingSharedWorldOwnerUuid;
        }

        public Map<String, MemberCommandGrant> hostedMemberGrants() {
            return this.hostedMemberGrants;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            State other = (State) o;
            return this.currentSessionIsDev == other.currentSessionIsDev && this.backendAllowsInsecureE4mc == other.backendAllowsInsecureE4mc && this.hostingSharedWorld == other.hostingSharedWorld && java.util.Objects.equals(this.hostingSharedWorldOwnerUuid, other.hostingSharedWorldOwnerUuid) && java.util.Objects.equals(this.hostedMemberGrants, other.hostedMemberGrants);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.currentSessionIsDev, this.backendAllowsInsecureE4mc, this.hostingSharedWorld, this.hostingSharedWorldOwnerUuid, this.hostedMemberGrants);
        }

        @Override
        public String toString() {
            return "State[" + "currentSessionIsDev=" + this.currentSessionIsDev + ", " + "backendAllowsInsecureE4mc=" + this.backendAllowsInsecureE4mc + ", " + "hostingSharedWorld=" + this.hostingSharedWorld + ", " + "hostingSharedWorldOwnerUuid=" + this.hostingSharedWorldOwnerUuid + ", " + "hostedMemberGrants=" + this.hostedMemberGrants + "]";
        }

    
    }
}
