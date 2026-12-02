package link.sharedworld.host;

import link.sharedworld.api.SharedWorldModels.WorldRuntimeStatusDto;

final class ReleaseRuntimeReconciliation {
    private ReleaseRuntimeReconciliation() {
    }

    static Outcome reconcile(
            SharedWorldReleaseStore.ReleaseRecord record,
            WorldRuntimeStatusDto runtime,
            boolean localWorldStillPresent
    ) {
        SharedWorldReleasePolicy.ResumeDecision decision = SharedWorldReleasePolicy.reconcile(record, runtime);
        SharedWorldReleaseStore.ReleaseRecord updated = record.copy();
        updated.backendFinalizationStarted = decision.backendFinalizationStarted();
        updated.backendFinalizationCompleted = decision.backendFinalizationCompleted();
        if (!updated.localDisconnectObserved && !localWorldStillPresent) {
            updated.localDisconnectObserved = true;
        }
        if (decision.clearBecauseObsoleteRecord()) {
            return Outcome.clearPersisted(decision.obsoleteRecordMessage());
        }
        if (decision.recoverableError() != null) {
            updated.phase = SharedWorldReleasePhase.ERROR_RECOVERABLE;
            return Outcome.recoverable(
                    updated,
                    decision.recoverableError(),
                    decision.errorKind(),
                    decision.authorityLossStage()
            );
        }
        if (updated.pendingTerminalPhase != null && updated.localDisconnectObserved) {
            updated.phase = SharedWorldReleasePolicy.shouldTransitionDirectlyToTerminal(updated)
                    ? updated.pendingTerminalPhase
                    : SharedWorldReleasePhase.UPLOADING_FINAL_SNAPSHOT;
            return Outcome.persist(updated);
        }
        if (updated.backendFinalizationCompleted) {
            updated.phase = updated.pendingTerminalPhase == null
                    ? SharedWorldReleasePhase.COMPLETE
                    : updated.pendingTerminalPhase;
        } else if (updated.finalUploadCompleted) {
            updated.phase = SharedWorldReleasePhase.COMPLETING_BACKEND_FINALIZATION;
        } else if (updated.backendFinalizationStarted) {
            updated.phase = updated.localDisconnectObserved
                    ? SharedWorldReleasePhase.UPLOADING_FINAL_SNAPSHOT
                    : SharedWorldReleasePolicy.disconnectPhaseFor(updated);
        } else {
            updated.phase = SharedWorldReleasePhase.BEGINNING_BACKEND_FINALIZATION;
        }
        return Outcome.persist(updated);
    }

    static final class Outcome {
        private final SharedWorldReleaseStore.ReleaseRecord updatedRecord;
        private final boolean clearPersistedRecord;
        private final String obsoleteRecordMessage;
        private final String recoverableError;
        private final SharedWorldTerminalReasonKind errorKind;
        private final SharedWorldReleasePolicy.ReleaseAuthorityLossStage authorityLossStage;
        private final boolean clearHostedSession;

        public Outcome(SharedWorldReleaseStore.ReleaseRecord updatedRecord, boolean clearPersistedRecord, String obsoleteRecordMessage, String recoverableError, SharedWorldTerminalReasonKind errorKind, SharedWorldReleasePolicy.ReleaseAuthorityLossStage authorityLossStage, boolean clearHostedSession) {
            this.updatedRecord = updatedRecord;
            this.clearPersistedRecord = clearPersistedRecord;
            this.obsoleteRecordMessage = obsoleteRecordMessage;
            this.recoverableError = recoverableError;
            this.errorKind = errorKind;
            this.authorityLossStage = authorityLossStage;
            this.clearHostedSession = clearHostedSession;
        }

        public SharedWorldReleaseStore.ReleaseRecord updatedRecord() {
            return this.updatedRecord;
        }

        public boolean clearPersistedRecord() {
            return this.clearPersistedRecord;
        }

        public String obsoleteRecordMessage() {
            return this.obsoleteRecordMessage;
        }

        public String recoverableError() {
            return this.recoverableError;
        }

        public SharedWorldTerminalReasonKind errorKind() {
            return this.errorKind;
        }

        public SharedWorldReleasePolicy.ReleaseAuthorityLossStage authorityLossStage() {
            return this.authorityLossStage;
        }

        public boolean clearHostedSession() {
            return this.clearHostedSession;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            Outcome other = (Outcome) o;
            return java.util.Objects.equals(this.updatedRecord, other.updatedRecord) && this.clearPersistedRecord == other.clearPersistedRecord && java.util.Objects.equals(this.obsoleteRecordMessage, other.obsoleteRecordMessage) && java.util.Objects.equals(this.recoverableError, other.recoverableError) && java.util.Objects.equals(this.errorKind, other.errorKind) && java.util.Objects.equals(this.authorityLossStage, other.authorityLossStage) && this.clearHostedSession == other.clearHostedSession;
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.updatedRecord, this.clearPersistedRecord, this.obsoleteRecordMessage, this.recoverableError, this.errorKind, this.authorityLossStage, this.clearHostedSession);
        }

        @Override
        public String toString() {
            return "Outcome[" + "updatedRecord=" + this.updatedRecord + ", " + "clearPersistedRecord=" + this.clearPersistedRecord + ", " + "obsoleteRecordMessage=" + this.obsoleteRecordMessage + ", " + "recoverableError=" + this.recoverableError + ", " + "errorKind=" + this.errorKind + ", " + "authorityLossStage=" + this.authorityLossStage + ", " + "clearHostedSession=" + this.clearHostedSession + "]";
        }

        private static Outcome clearPersisted(String obsoleteRecordMessage) {
            return new Outcome(null, true, obsoleteRecordMessage, null, null, null, false);
        }

        private static Outcome persist(SharedWorldReleaseStore.ReleaseRecord updatedRecord) {
            return new Outcome(
                    updatedRecord,
                    false,
                    null,
                    null,
                    null,
                    null,
                    SharedWorldReleasePolicy.isClosedTerminal(updatedRecord.phase)
            );
        }

        private static Outcome recoverable(
                SharedWorldReleaseStore.ReleaseRecord updatedRecord,
                String recoverableError,
                SharedWorldTerminalReasonKind errorKind,
                SharedWorldReleasePolicy.ReleaseAuthorityLossStage authorityLossStage
        ) {
            return new Outcome(updatedRecord, false, null, recoverableError, errorKind, authorityLossStage, false);
        }
    
    }
}
