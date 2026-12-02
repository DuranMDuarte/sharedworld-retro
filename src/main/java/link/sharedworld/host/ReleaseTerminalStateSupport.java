package link.sharedworld.host;


import link.sharedworld.util.J8;import link.sharedworld.SharedWorldText;
import link.sharedworld.api.SharedWorldModels.WorldRuntimeStatusDto;

final class ReleaseTerminalStateSupport {
    private ReleaseTerminalStateSupport() {
    }

    static boolean isRuntimeStillOwnedByHost(String currentPlayerUuid, long expectedRuntimeEpoch, WorldRuntimeStatusDto runtime) {
        if (runtime == null) {
            return false;
        }
        if (runtime.runtimeEpoch() != expectedRuntimeEpoch) {
            return false;
        }
        if (runtime.hostUuid() == null || J8.isBlank(runtime.hostUuid())) {
            return false;
        }
        return runtime.hostUuid().equalsIgnoreCase(currentPlayerUuid)
                && ("host-starting".equals(runtime.phase())
                || "host-live".equals(runtime.phase())
                || "host-finalizing".equals(runtime.phase()));
    }

    static Resolution resolutionFor(SharedWorldReleaseCoordinator.ForcedExitReason reason, String message) {
        switch (reason) {
            case WORLD_DELETED: return new Resolution(
                    SharedWorldTerminalReasonKind.TERMINATED_DELETED,
                    message == null || J8.isBlank(message)
                            ? SharedWorldText.string("screen.sharedworld.deleted_detail")
                            : message
            );
            case MEMBERSHIP_REVOKED: return new Resolution(
                    SharedWorldTerminalReasonKind.TERMINATED_REVOKED,
                    message == null || J8.isBlank(message)
                            ? SharedWorldText.string("screen.sharedworld.revoked_detail")
                            : message
            );
            case OBSOLETE_LOCAL_STATE: return new Resolution(
                    SharedWorldTerminalReasonKind.OBSOLETE_LOCAL_STATE,
                    message
            );
            default: return new Resolution(
                    SharedWorldTerminalReasonKind.RECOVERABLE_REMOTE_FAILURE,
                    message
            );
        }
    }

    static SharedWorldReleasePhase phaseFor(SharedWorldTerminalReasonKind reasonKind) {
        switch (reasonKind) {
            case TERMINATED_DELETED: return SharedWorldReleasePhase.TERMINATED_DELETED;
            case TERMINATED_REVOKED: return SharedWorldReleasePhase.TERMINATED_REVOKED;
            default: return SharedWorldReleasePhase.ERROR_RECOVERABLE;
        }
    }

    /**
     * Must never return null: a release view's errorKind feeds screen routing
     * directly, and a persisted ERROR_RECOVERABLE record restored after a client
     * restart has no in-memory kind to fall back on. Absent specifics, an
     * interrupted release IS a recoverable remote failure.
     */
    static SharedWorldTerminalReasonKind reasonKindForPhase(SharedWorldReleasePhase phase) {
        switch (phase) {
            case TERMINATED_DELETED: return SharedWorldTerminalReasonKind.TERMINATED_DELETED;
            case TERMINATED_REVOKED: return SharedWorldTerminalReasonKind.TERMINATED_REVOKED;
            default: return SharedWorldTerminalReasonKind.RECOVERABLE_REMOTE_FAILURE;
        }
    }

    static final class Resolution {
        private final SharedWorldTerminalReasonKind reasonKind;
        private final String message;

        public Resolution(SharedWorldTerminalReasonKind reasonKind, String message) {
            this.reasonKind = reasonKind;
            this.message = message;
        }

        public SharedWorldTerminalReasonKind reasonKind() {
            return this.reasonKind;
        }

        public String message() {
            return this.message;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            Resolution other = (Resolution) o;
            return java.util.Objects.equals(this.reasonKind, other.reasonKind) && java.util.Objects.equals(this.message, other.message);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.reasonKind, this.message);
        }

        @Override
        public String toString() {
            return "Resolution[" + "reasonKind=" + this.reasonKind + ", " + "message=" + this.message + "]";
        }

    
    }
}
