package link.sharedworld.host;

import link.sharedworld.progress.SharedWorldProgressState;
import link.sharedworld.text.Component;

/** Progress states for the hosting manager; every phase key has exactly one label translation. */
final class HostProgressStateFactory {
    private static final String STARTING_TITLE = "screen.sharedworld.starting_title";
    private static final String SAVING_TITLE = "screen.sharedworld.saving_title";

    private HostProgressStateFactory() {
    }

    static SharedWorldProgressState startupIndeterminate(String phase, SharedWorldProgressState previousState) {
        return indeterminate(STARTING_TITLE, phase, previousState);
    }

    static SharedWorldProgressState startupDeterminate(String phase, double targetFraction, SharedWorldProgressState previousState, Long bytesDone, Long bytesTotal) {
        return determinate(STARTING_TITLE, phase, targetFraction, previousState, bytesDone, bytesTotal);
    }

    static SharedWorldProgressState savingIndeterminate(String phase, SharedWorldProgressState previousState) {
        return indeterminate(SAVING_TITLE, phase, previousState);
    }

    static SharedWorldProgressState savingDeterminate(String phase, double targetFraction, SharedWorldProgressState previousState, Long bytesDone, Long bytesTotal) {
        return determinate(SAVING_TITLE, phase, targetFraction, previousState, bytesDone, bytesTotal);
    }

    static SharedWorldProgressState releasingState(boolean backendFinalizationStarted, SharedWorldProgressState previousState) {
        return savingIndeterminate(backendFinalizationStarted ? "finishing_up" : "leaving_world", previousState);
    }

    private static SharedWorldProgressState indeterminate(String titleKey, String phase, SharedWorldProgressState previousState) {
        return SharedWorldProgressState.indeterminate(Component.translatable(titleKey), label(phase), phase, previousState);
    }

    private static SharedWorldProgressState determinate(String titleKey, String phase, double targetFraction, SharedWorldProgressState previousState, Long bytesDone, Long bytesTotal) {
        return SharedWorldProgressState.determinate(Component.translatable(titleKey), label(phase), phase, targetFraction, previousState, bytesDone, bytesTotal);
    }

    private static Component label(String phase) {
        // Spelled out in full so the localization parity test sees every key.
        final String key;
        switch (phase) {
            case "preparing_world": key = "screen.sharedworld.progress.preparing_world"; break;
            case "finishing_up": key = "screen.sharedworld.progress.finishing_up"; break;
            case "becoming_host": key = "screen.sharedworld.progress.becoming_host"; break;
            case "connecting": key = "screen.sharedworld.progress.connecting"; break;
            case "saving_world": key = "screen.sharedworld.progress.saving_world"; break;
            case "leaving_world": key = "screen.sharedworld.progress.leaving_world"; break;
            case "syncing_world": key = "screen.sharedworld.progress.syncing_world"; break;
            case "recovering_local_world": key = "screen.sharedworld.progress.recovering_local_world"; break;
            case "uploading_local_changes": key = "screen.sharedworld.progress.uploading_local_changes"; break;
            default: throw new IllegalArgumentException("Unknown host progress phase: " + phase);
        }
        return Component.translatable(key);
    }
}
