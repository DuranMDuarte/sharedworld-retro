package link.sharedworld;


import link.sharedworld.util.J8;import link.sharedworld.api.SharedWorldModels.ObserveWaitingResponseDto;
import link.sharedworld.api.SharedWorldModels.WorldRuntimeStatusDto;
import link.sharedworld.text.Component;

final class SharedWorldWaitingFlowLogic {
    private SharedWorldWaitingFlowLogic() {
    }

    static PollDecision evaluateObservation(boolean hostChangeFlow, ObserveWaitingResponseDto observation) {
        if (observation == null || observation.action() == null) {
            return PollDecision.error(Component.translatable("screen.sharedworld.waiting_error_missing_action").getString());
        }
        WorldRuntimeStatusDto runtime = observation.runtime();
        switch (observation.action()) {
            case "connect": {
                String target = runtime == null ? null : runtime.joinTarget();
                if (target == null || J8.isBlank(target)) {
                    return PollDecision.error(Component.translatable("screen.sharedworld.waiting_error_missing_join_target").getString());
                }
                return PollDecision.connect(target, runtime.runtimeEpoch());
            }
            case "host": return PollDecision.error(Component.translatable("screen.sharedworld.waiting_error_unexpected_host").getString());
            case "restart": return PollDecision.restart();
            case "wait": {
                String waiterSessionId = observation.waiterSessionId();
                if (waiterSessionId == null || J8.isBlank(waiterSessionId)) {
                    return PollDecision.error(Component.translatable("screen.sharedworld.waiting_error_missing_waiter_session").getString());
                }
                return PollDecision.waiting(
                        waiterSessionId,
                        runtime,
                        statusMessageFor(hostChangeFlow, runtime),
                        progressLabelFor(runtime)
                );
            }
            default: return PollDecision.error(Component.translatable("screen.sharedworld.waiting_error_unknown_action").getString());
        }
    }

    static boolean samePlayerUuid(String left, String right) {
        return left != null && right != null && left.replace("-", "").equalsIgnoreCase(right.replace("-", ""));
    }

    private static Component progressLabelFor(WorldRuntimeStatusDto runtime) {
        if (runtime != null && runtime.startupProgress() != null) {
            return Component.literal(runtime.startupProgress().label());
        }
        if (runtime != null && "host-finalizing".equals(runtime.phase())) {
            return Component.translatable("screen.sharedworld.progress.finalizing_previous_host");
        }
        return Component.translatable("screen.sharedworld.progress.waiting_for_host");
    }

    private static String statusMessageFor(boolean hostChangeFlow, WorldRuntimeStatusDto runtime) {
        if (runtime == null) {
            return Component.translatable("screen.sharedworld.waiting").getString();
        }
        if (runtime.candidatePlayerName() != null) {
            return Component.translatable(hostChangeFlow
                    ? "screen.sharedworld.host_change_to_player"
                    : "screen.sharedworld.joining_waiting_for", runtime.candidatePlayerName()).getString();
        }
        if ("host-finalizing".equals(runtime.phase())) {
            return Component.translatable(hostChangeFlow
                    ? "screen.sharedworld.host_change_finalizing"
                    : "screen.sharedworld.joining_finalizing").getString();
        }
        return Component.translatable(hostChangeFlow
                ? "screen.sharedworld.host_change_waiting_start"
                : "screen.sharedworld.joining_waiting_start").getString();
    }

    static final class PollDecision {
        private final Outcome outcome;
        private final String connectTarget;
        private final long runtimeEpoch;
        private final String waiterSessionId;
        private final WorldRuntimeStatusDto runtimeStatus;
        private final String statusMessage;
        private final Component progressLabel;
        private final String errorMessage;

        public PollDecision(Outcome outcome, String connectTarget, long runtimeEpoch, String waiterSessionId, WorldRuntimeStatusDto runtimeStatus, String statusMessage, Component progressLabel, String errorMessage) {
            this.outcome = outcome;
            this.connectTarget = connectTarget;
            this.runtimeEpoch = runtimeEpoch;
            this.waiterSessionId = waiterSessionId;
            this.runtimeStatus = runtimeStatus;
            this.statusMessage = statusMessage;
            this.progressLabel = progressLabel;
            this.errorMessage = errorMessage;
        }

        public Outcome outcome() {
            return this.outcome;
        }

        public String connectTarget() {
            return this.connectTarget;
        }

        public long runtimeEpoch() {
            return this.runtimeEpoch;
        }

        public String waiterSessionId() {
            return this.waiterSessionId;
        }

        public WorldRuntimeStatusDto runtimeStatus() {
            return this.runtimeStatus;
        }

        public String statusMessage() {
            return this.statusMessage;
        }

        public Component progressLabel() {
            return this.progressLabel;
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
            PollDecision other = (PollDecision) o;
            return java.util.Objects.equals(this.outcome, other.outcome) && java.util.Objects.equals(this.connectTarget, other.connectTarget) && this.runtimeEpoch == other.runtimeEpoch && java.util.Objects.equals(this.waiterSessionId, other.waiterSessionId) && java.util.Objects.equals(this.runtimeStatus, other.runtimeStatus) && java.util.Objects.equals(this.statusMessage, other.statusMessage) && java.util.Objects.equals(this.progressLabel, other.progressLabel) && java.util.Objects.equals(this.errorMessage, other.errorMessage);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.outcome, this.connectTarget, this.runtimeEpoch, this.waiterSessionId, this.runtimeStatus, this.statusMessage, this.progressLabel, this.errorMessage);
        }

        @Override
        public String toString() {
            return "PollDecision[" + "outcome=" + this.outcome + ", " + "connectTarget=" + this.connectTarget + ", " + "runtimeEpoch=" + this.runtimeEpoch + ", " + "waiterSessionId=" + this.waiterSessionId + ", " + "runtimeStatus=" + this.runtimeStatus + ", " + "statusMessage=" + this.statusMessage + ", " + "progressLabel=" + this.progressLabel + ", " + "errorMessage=" + this.errorMessage + "]";
        }

        static PollDecision connect(String target, long runtimeEpoch) {
            return new PollDecision(Outcome.CONNECT, target, runtimeEpoch, null, null, null, null, null);
        }

        static PollDecision restart() {
            return new PollDecision(Outcome.RESTART, null, 0L, null, null, null, null, null);
        }

        static PollDecision waiting(String waiterSessionId, WorldRuntimeStatusDto runtimeStatus, String statusMessage, Component progressLabel) {
            return new PollDecision(Outcome.STAY_WAITING, null, 0L, waiterSessionId, runtimeStatus, statusMessage, progressLabel, null);
        }

        static PollDecision error(String errorMessage) {
            return new PollDecision(Outcome.ERROR, null, 0L, null, null, null, null, errorMessage);
        }
    
    }

    enum Outcome {
        CONNECT,
        RESTART,
        STAY_WAITING,
        ERROR
    }
}
