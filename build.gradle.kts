
plugins {
    id("com.gtnewhorizons.gtnhconvention")
}

// Backport version reported in mcmod.info/Tags/snapshots and in the x-sharedworld-version header.
// Keep the "<upstream>+retro-<backport>-<mc>" shape so the backend treats this build as the
// SharedWorld release it is based on (0.5.4) rather than an unknown legacy client.
version = "0.1.0-1.7.10"
ext["modVersion"] = "0.1.0-1.7.10"
