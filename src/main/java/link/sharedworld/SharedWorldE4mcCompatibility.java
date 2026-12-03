package link.sharedworld;

import link.sharedworld.host.SharedWorldHostPermissionPolicy;
import link.sharedworld.platform.SharedWorldPlatform;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** e4all (legacy 1.12.2 build, an e4mc-retro fork) detection and diagnostics. */
public final class SharedWorldE4mcCompatibility {
    /** Mod id of the e4all legacy build for 1.12.2 (https://github.com/Synquox/e4all, legacy/mc1.12). */
    public static final String E4ALL_MOD_ID = "e4all_legacy";

    private static final Logger LOGGER = LogManager.getLogger("sharedworld/e4mc-compat");

    private SharedWorldE4mcCompatibility() {
    }

    public static boolean isE4mcPresent() {
        return SharedWorldPlatform.get().isModLoaded(E4ALL_MOD_ID);
    }

    public static String detectedE4mcVersionOrMissing() {
        java.util.Optional<String> version = SharedWorldPlatform.get().modVersion(E4ALL_MOD_ID);
        return version.isPresent() ? version.get() : "missing";
    }

    /** phase is "init-start" or "init-complete"; support greps for both tags. */
    public static void logClientInitPhase(String phase) {
        LOGGER.info("SharedWorld e4all diagnostics [{}]: detectedVersion={}", phase, detectedE4mcVersionOrMissing());
    }

    public static void logDomainCaptureHookFired(String joinTarget) {
        LOGGER.info("SharedWorld e4all diagnostics [domain-capture]: joinTarget={}", joinTarget);
    }

    public static boolean shouldTreatPlayerAsSharedWorldOwnerForE4mc(String playerUuid) {
        return SharedWorldHostPermissionPolicy.hasSharedWorldOwnerPermissions(
                SharedWorldDevSessionBridge.isHostingSharedWorld(),
                playerUuid,
                SharedWorldDevSessionBridge.hostingSharedWorldOwnerUuid()
        );
    }
}
