package link.sharedworld.host;

import link.sharedworld.SharedWorldText;
import link.sharedworld.api.SharedWorldModels.WorldRuntimeStatusDto;
import link.sharedworld.progress.SharedWorldProgressState;
import link.sharedworld.text.Component;

final class SharedWorldReleasePolicy {
    private SharedWorldReleasePolicy() {
    }

    static SharedWorldReleasePhase resumePhaseForRetry(SharedWorldReleaseStore.ReleaseRecord record) {
        if (record.pendingTerminalPhase != null && record.localDisconnectObserved && shouldTransitionDirectlyToTerminal(record)) {
            return record.pendingTerminalPhase;
        }
        if (record.backendFinalizationCompleted) {
            return record.pendingTerminalPhase == null
                    ? SharedWorldReleasePhase.COMPLETE
                    : record.pendingTerminalPhase;
        }
        if (record.finalUploadCompleted) {
            return SharedWorldReleasePhase.COMPLETING_BACKEND_FINALIZATION;
        }
        if (record.backendFinalizationStarted) {
            return record.localDisconnectObserved
                    ? SharedWorldReleasePhase.UPLOADING_FINAL_SNAPSHOT
                    : disconnectPhaseFor(record);
        }
        return SharedWorldReleasePhase.BEGINNING_BACKEND_FINALIZATION;
    }

    static boolean shouldTransitionDirectlyToTerminal(SharedWorldReleaseStore.ReleaseRecord record) {
        return record.pendingTerminalPhase != SharedWorldReleasePhase.TERMINATED_REVOKED
                || !record.backendFinalizationStarted;
    }

    static ResumeDecision reconcile(SharedWorldReleaseStore.ReleaseRecord record, WorldRuntimeStatusDto runtime) {
        boolean backendStarted = record.backendFinalizationStarted;
        boolean backendCompleted = record.backendFinalizationCompleted;
        if (runtime == null) {
            return new ResumeDecision(backendStarted, backendCompleted, SharedWorldText.string("screen.sharedworld.release_runtime_status_unavailable"), SharedWorldTerminalReasonKind.UNEXPECTED_LOCAL_INVARIANT_BREACH, null, false, null);
        }
        boolean sameEpoch = runtime.runtimeEpoch() == record.runtimeEpoch;
        if ("host-finalizing".equals(runtime.phase()) && sameEpoch) {
            return new ResumeDecision(true, false, null, null, null, false, null);
        }
        if (("host-live".equals(runtime.phase()) || "host-starting".equals(runtime.phase())) && sameEpoch) {
            return new ResumeDecision(false, false, null, null, null, false, null);
        }
        if (!record.backendFinalizationStarted
                && ("handoff-waiting".equals(runtime.phase()) || "idle".equals(runtime.phase()) || !sameEpoch)) {
            return new ResumeDecision(false, false, null, null, null, true, SharedWorldText.string("screen.sharedworld.release_cleared_stale_state"));
        }
        if (record.backendFinalizationStarted && ("handoff-waiting".equals(runtime.phase()) || "idle".equals(runtime.phase()) || !sameEpoch)) {
            if (record.finalUploadCompleted) {
                return new ResumeDecision(true, true, null, null, null, false, null);
            }
            return new ResumeDecision(true, false, authorityLossMessage(record), SharedWorldTerminalReasonKind.AUTHORITATIVE_LOSS, authorityLossStage(record), false, null);
        }
        return new ResumeDecision(backendStarted, backendCompleted, SharedWorldText.string("screen.sharedworld.release_runtime_state_mismatch"), SharedWorldTerminalReasonKind.UNEXPECTED_LOCAL_INVARIANT_BREACH, null, false, null);
    }

    static SharedWorldProgressState progressFor(SharedWorldReleasePhase phase, SharedWorldProgressState previous) {
        switch (phase) {
            case BEGINNING_BACKEND_FINALIZATION:
            case BACKEND_FINALIZING:
            case WAITING_FOR_VANILLA_DISCONNECT:
            case DISCONNECTING_LOCAL_WORLD:
            case FORCED_DISCONNECTING:
            case UPLOADING_FINAL_SNAPSHOT: return progress("screen.sharedworld.progress.uploading_world", "release_preparing", previous);
            case COMPLETING_BACKEND_FINALIZATION: return progress("screen.sharedworld.progress.uploading_world", "release_finishing", previous);
            default: return progress("screen.sharedworld.progress.uploading_world", "release_preparing", previous);
        }
    }

    static SharedWorldProgressState blockingProgress(Component label) {
        return blockingProgress(label, "release_preparing");
    }

    static SharedWorldProgressState blockingProgress(Component label, String phase) {
        return SharedWorldProgressState.indeterminate(
                Component.translatable("screen.sharedworld.saving_title"),
                label,
                phase,
                null
        );
    }

    static SharedWorldProgressState waitingForSaveProgress() {
        return progress("screen.sharedworld.progress.uploading_world", "release_preparing", null);
    }

    static boolean isClosedTerminal(SharedWorldReleasePhase phase) {
        return phase == SharedWorldReleasePhase.COMPLETE
                || phase == SharedWorldReleasePhase.TERMINATED_DELETED
                || phase == SharedWorldReleasePhase.TERMINATED_REVOKED;
    }

    static SharedWorldReleasePhase disconnectPhaseFor(SharedWorldReleaseStore.ReleaseRecord record) {
        return record.vanillaDisconnectExpected
                ? SharedWorldReleasePhase.WAITING_FOR_VANILLA_DISCONNECT
                : SharedWorldReleasePhase.DISCONNECTING_LOCAL_WORLD;
    }

    private static SharedWorldProgressState progress(String labelKey, String phase, SharedWorldProgressState previous) {
        return SharedWorldProgressState.indeterminate(
                Component.translatable("screen.sharedworld.saving_title"),
                Component.translatable(labelKey),
                phase,
                previous
        );
    }

    private static ReleaseAuthorityLossStage authorityLossStage(SharedWorldReleaseStore.ReleaseRecord record) {
        if (!record.backendFinalizationStarted) {
            return ReleaseAuthorityLossStage.BEFORE_FINALIZATION;
        }
        if (!record.localDisconnectObserved) {
            return ReleaseAuthorityLossStage.AFTER_FINALIZATION_BEFORE_UPLOAD;
        }
        if (!record.finalUploadCompleted) {
            return ReleaseAuthorityLossStage.DURING_UPLOAD;
        }
        return ReleaseAuthorityLossStage.AFTER_UPLOAD_BEFORE_COMPLETE;
    }

    private static String authorityLossMessage(SharedWorldReleaseStore.ReleaseRecord record) {
        switch (authorityLossStage(record)) {
            case BEFORE_FINALIZATION: return SharedWorldText.string("screen.sharedworld.release_lost_authority_begin");
            case AFTER_FINALIZATION_BEFORE_UPLOAD: return SharedWorldText.string("screen.sharedworld.release_lost_authority_pre_upload");
            case DURING_UPLOAD: return SharedWorldText.string("screen.sharedworld.release_lost_authority_upload");
            case AFTER_UPLOAD_BEFORE_COMPLETE: return SharedWorldText.string("screen.sharedworld.release_lost_authority_complete");
        }
        throw new IllegalStateException("unreachable");
    }

    static final class ResumeDecision {
        private final boolean backendFinalizationStarted;
        private final boolean backendFinalizationCompleted;
        private final String recoverableError;
        private final SharedWorldTerminalReasonKind errorKind;
        private final ReleaseAuthorityLossStage authorityLossStage;
        private final boolean clearBecauseObsoleteRecord;
        private final String obsoleteRecordMessage;

        public ResumeDecision(boolean backendFinalizationStarted, boolean backendFinalizationCompleted, String recoverableError, SharedWorldTerminalReasonKind errorKind, ReleaseAuthorityLossStage authorityLossStage, boolean clearBecauseObsoleteRecord, String obsoleteRecordMessage) {
            this.backendFinalizationStarted = backendFinalizationStarted;
            this.backendFinalizationCompleted = backendFinalizationCompleted;
            this.recoverableError = recoverableError;
            this.errorKind = errorKind;
            this.authorityLossStage = authorityLossStage;
            this.clearBecauseObsoleteRecord = clearBecauseObsoleteRecord;
            this.obsoleteRecordMessage = obsoleteRecordMessage;
        }

        public boolean backendFinalizationStarted() {
            return this.backendFinalizationStarted;
        }

        public boolean backendFinalizationCompleted() {
            return this.backendFinalizationCompleted;
        }

        public String recoverableError() {
            return this.recoverableError;
        }

        public SharedWorldTerminalReasonKind errorKind() {
            return this.errorKind;
        }

        public ReleaseAuthorityLossStage authorityLossStage() {
            return this.authorityLossStage;
        }

        public boolean clearBecauseObsoleteRecord() {
            return this.clearBecauseObsoleteRecord;
        }

        public String obsoleteRecordMessage() {
            return this.obsoleteRecordMessage;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            ResumeDecision other = (ResumeDecision) o;
            return this.backendFinalizationStarted == other.backendFinalizationStarted && this.backendFinalizationCompleted == other.backendFinalizationCompleted && java.util.Objects.equals(this.recoverableError, other.recoverableError) && java.util.Objects.equals(this.errorKind, other.errorKind) && java.util.Objects.equals(this.authorityLossStage, other.authorityLossStage) && this.clearBecauseObsoleteRecord == other.clearBecauseObsoleteRecord && java.util.Objects.equals(this.obsoleteRecordMessage, other.obsoleteRecordMessage);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.backendFinalizationStarted, this.backendFinalizationCompleted, this.recoverableError, this.errorKind, this.authorityLossStage, this.clearBecauseObsoleteRecord, this.obsoleteRecordMessage);
        }

        @Override
        public String toString() {
            return "ResumeDecision[" + "backendFinalizationStarted=" + this.backendFinalizationStarted + ", " + "backendFinalizationCompleted=" + this.backendFinalizationCompleted + ", " + "recoverableError=" + this.recoverableError + ", " + "errorKind=" + this.errorKind + ", " + "authorityLossStage=" + this.authorityLossStage + ", " + "clearBecauseObsoleteRecord=" + this.clearBecauseObsoleteRecord + ", " + "obsoleteRecordMessage=" + this.obsoleteRecordMessage + "]";
        }

    
    }

    enum ReleaseAuthorityLossStage {
        BEFORE_FINALIZATION,
        AFTER_FINALIZATION_BEFORE_UPLOAD,
        DURING_UPLOAD,
        AFTER_UPLOAD_BEFORE_COMPLETE
    }
}
