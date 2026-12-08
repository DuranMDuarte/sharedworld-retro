package link.sharedworld;

import link.sharedworld.host.SharedWorldHostPermissionPolicy;
import link.sharedworld.platform.SharedWorldPlatform;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Tunnel mod detection and diagnostics. Two tunnels are supported on 1.12.2: e4all (legacy build,
 * Synquox) and e4mc-retro (xhyrom); e4mc-retro is the one published on CurseForge.
 */
public final class SharedWorldE4mcCompatibility {
    /** Mod id of the e4all legacy build for 1.12.2 (https://github.com/Synquox/e4all, legacy/mc1.12). */
    public static final String E4ALL_MOD_ID = "e4all_legacy";
    /** Mod id of https://github.com/xhyrom/e4mc-retro (branch 1.9-1.12.x). */
    public static final String E4MC_RETRO_MOD_ID = "e4mc_retro_minecraft";

    private static final Logger LOGGER = LogManager.getLogger("sharedworld-retro/e4mc-compat");

    private SharedWorldE4mcCompatibility() {
    }

    public static boolean isE4mcPresent() {
        return SharedWorldPlatform.get().isModLoaded(E4ALL_MOD_ID)
                || SharedWorldPlatform.get().isModLoaded(E4MC_RETRO_MOD_ID);
    }

    /** True when e4all and e4mc-retro are both installed: they overlap and flood the log with errors. */
    public static boolean bothTunnelsInstalled() {
        return SharedWorldPlatform.get().isModLoaded(E4ALL_MOD_ID)
                && SharedWorldPlatform.get().isModLoaded(E4MC_RETRO_MOD_ID);
    }

    public static String detectedE4mcVersionOrMissing() {
        for (String modId : new String[] {E4ALL_MOD_ID, E4MC_RETRO_MOD_ID}) {
            java.util.Optional<String> version = SharedWorldPlatform.get().modVersion(modId);
            if (version.isPresent()) {
                return modId + " " + version.get();
            }
        }
        return "missing";
    }

    /** phase is "init-start" or "init-complete"; support greps for both tags. */
    public static void logClientInitPhase(String phase) {
        LOGGER.info("SharedWorld Retro tunnel diagnostics [{}]: detectedVersion={}", phase, detectedE4mcVersionOrMissing());
    }

    public static void logDomainCaptureHookFired(String joinTarget) {
        LOGGER.info("SharedWorld Retro tunnel diagnostics [domain-capture]: joinTarget={}", joinTarget);
    }

    public static boolean shouldTreatPlayerAsSharedWorldOwnerForE4mc(String playerUuid) {
        return SharedWorldHostPermissionPolicy.hasSharedWorldOwnerPermissions(
                SharedWorldDevSessionBridge.isHostingSharedWorld(),
                playerUuid,
                SharedWorldDevSessionBridge.hostingSharedWorldOwnerUuid()
        );
    }
}
