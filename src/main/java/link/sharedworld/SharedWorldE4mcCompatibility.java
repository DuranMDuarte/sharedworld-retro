package link.sharedworld;

import link.sharedworld.host.SharedWorldHostPermissionPolicy;
import link.sharedworld.platform.SharedWorldPlatform;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** e4mc-retro (Forge 1.12.2 fork of e4mc) detection and diagnostics. */
public final class SharedWorldE4mcCompatibility {
    /** Mod id of https://github.com/xhyrom/e4mc-retro (branch 1.9-1.12.x). */
    public static final String E4MC_RETRO_MOD_ID = "e4mc_retro_minecraft";

    private static final Logger LOGGER = LogManager.getLogger("sharedworld-retro/e4mc-compat");

    private SharedWorldE4mcCompatibility() {
    }

    public static boolean isE4mcPresent() {
        return SharedWorldPlatform.get().isModLoaded(E4MC_RETRO_MOD_ID);
    }

    public static String detectedE4mcVersionOrMissing() {
        java.util.Optional<String> version = SharedWorldPlatform.get().modVersion(E4MC_RETRO_MOD_ID);
        return version.isPresent() ? version.get() : "missing";
    }

    /** phase is "init-start" or "init-complete"; support greps for both tags. */
    public static void logClientInitPhase(String phase) {
        LOGGER.info("SharedWorld Retro e4mc diagnostics [{}]: detectedVersion={}", phase, detectedE4mcVersionOrMissing());
    }

    public static void logDomainCaptureHookFired(String joinTarget) {
        LOGGER.info("SharedWorld Retro e4mc diagnostics [domain-capture]: joinTarget={}", joinTarget);
    }

    public static boolean shouldTreatPlayerAsSharedWorldOwnerForE4mc(String playerUuid) {
        return SharedWorldHostPermissionPolicy.hasSharedWorldOwnerPermissions(
                SharedWorldDevSessionBridge.isHostingSharedWorld(),
                playerUuid,
                SharedWorldDevSessionBridge.hostingSharedWorldOwnerUuid()
        );
    }
}
