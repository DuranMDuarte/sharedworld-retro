
plugins {
    id("com.gtnewhorizons.gtnhconvention")
}

// Backport version reported in mcmod.info/Tags/snapshots and in the x-sharedworld-version header.
// Upstream SharedWorld version plus a letter for port updates (0.5.5a, 0.5.5b...).
version = "0.5.5a"
ext["modVersion"] = "0.5.5a"

// Same jar naming as the 1.12.2 branch: sharedworld-retro-<version>-<minecraft>.jar
afterEvaluate {
    tasks.withType<Jar>().configureEach {
        archiveBaseName.set("sharedworld-retro")
        archiveVersion.set("0.5.5a-1.7.10")
    }
}
