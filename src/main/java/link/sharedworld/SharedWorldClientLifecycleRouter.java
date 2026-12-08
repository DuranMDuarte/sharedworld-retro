package link.sharedworld;


import link.sharedworld.util.J8;import link.sharedworld.host.SharedWorldReleaseCoordinator;
import link.sharedworld.host.SharedWorldTerminalReasonKind;
import link.sharedworld.screen.SharedWorldErrorScreen;
import link.sharedworld.screen.SharedWorldSavingScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiMultiplayer;
import link.sharedworld.text.Component;
import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.LogManager;

public final class SharedWorldClientLifecycleRouter {
    private static final Logger LOGGER = LogManager.getLogger("sharedworld-retro-release");

    private SharedWorldClientLifecycleRouter() {
    }

    /**
     * Renders coordinator-owned lifecycle state as screens (blocking save/forced-exit
     * screens, non-blocking terminal notices). Never invents or advances transitions.
     */
    static boolean ensureLifecycleScreenVisible(Minecraft client, SharedWorldReleaseCoordinator releaseCoordinator) {
        SharedWorldReleaseCoordinator.ReleaseView view = releaseCoordinator.view();
        if (view == null) {
            return false;
        }
        if (autoAcknowledgeCompletedReleaseAtMenu(releaseCoordinator, client.theWorld != null, client.isIntegratedServerRunning())) {
            LOGGER.info("SharedWorld Retro release diagnostics [router]: auto-acknowledged COMPLETE release state at menu.");
            return false;
        }
        GuiScreen currentScreen = link.sharedworld.versioned.ClientCompat.currentScreen(client);
        boolean onLifecycleScreen = currentScreen instanceof SharedWorldSavingScreen
                || currentScreen instanceof SharedWorldErrorScreen
                || currentScreen instanceof link.sharedworld.screen.ReleaseDriveReconnectScreen;
        if (!shouldForceLifecycleScreen(
                client.theWorld != null,
                client.isIntegratedServerRunning(),
                onLifecycleScreen,
                link.sharedworld.versioned.ClientCompat.isWorldEntryScreen(currentScreen))) {
            return false;
        }
        link.sharedworld.versioned.ClientCompat.setScreen(screenForLifecycleView(releaseCoordinator, defaultParent()));
        return true;
    }

    /**
     * The "no level open" window also covers vanilla world creation/loading (the moments between
     * clicking Create New World and the integrated server attaching); forcing a lifecycle screen
     * there would clobber the player's world-entry flow.
     */
    static boolean shouldForceLifecycleScreen(
            boolean hasLevel,
            boolean hasSingleplayerServer,
            boolean onLifecycleScreen,
            boolean onWorldEntryScreen
    ) {
        return !hasLevel && !hasSingleplayerServer && !onLifecycleScreen && !onWorldEntryScreen;
    }

    static boolean autoAcknowledgeCompletedReleaseAtMenu(
            SharedWorldReleaseCoordinator releaseCoordinator,
            boolean hasLevel,
            boolean hasSingleplayerServer
    ) {
        SharedWorldReleaseCoordinator.ReleaseView view = releaseCoordinator.view();
        if (view == null
                || hasLevel
                || hasSingleplayerServer
                || view.phase() != link.sharedworld.host.SharedWorldReleasePhase.COMPLETE) {
            return false;
        }
        releaseCoordinator.acknowledgeTerminal();
        return true;
    }

    public static GuiScreen screenForLifecycleView(SharedWorldReleaseCoordinator releaseCoordinator, GuiScreen parent) {
        SharedWorldReleaseCoordinator.ReleaseView view = releaseCoordinator.view();
        if (view == null || view.blocking()) {
            return defaultSavingScreen(releaseCoordinator.activeWorldName());
        }
        if (view.needsDriveReconnect()) {
            // A dead Drive grant can only be repaired via the OAuth reconnect
            // flow, and this parked screen is the only UI the router lets the
            // player reach, so the flow lives on the screen itself.
            return new link.sharedworld.screen.ReleaseDriveReconnectScreen(parent, titleFor(view), Component.literal(detailFor(view)));
        }
        // A parked recoverable failure (full Drive, dead link) must not trap the
        // host: next to Retry they can keep the changes on this machine and leave.
        boolean canAbandon = view.canRetry() && view.canDiscardLocalState();
        return new SharedWorldErrorScreen(
                parent,
                titleFor(view),
                Component.literal(detailFor(view)),
                actionLabelFor(view),
                () -> handleTerminalAction(releaseCoordinator, view, parent),
                null,
                canAbandon ? Component.translatable("screen.sharedworld.release_keep_changes_and_leave") : null,
                canAbandon ? () -> abandonParkedRelease(releaseCoordinator, parent) : null
        );
    }

    public static void abandonParkedRelease(SharedWorldReleaseCoordinator releaseCoordinator, GuiScreen parent) {
        releaseCoordinator.abandonParkedRelease(() -> SharedWorldClient.openMainScreen(parent));
    }

    public static GuiScreen defaultSavingScreen(String worldName) {
        return savingScreen(defaultParent(), worldName);
    }

    static GuiScreen savingScreen(GuiScreen parent, String worldName) {
        return new SharedWorldSavingScreen(parent, worldName);
    }

    private static GuiScreen defaultParent() {
        return new GuiMultiplayer(new GuiMainMenu());
    }

    static Component titleFor(SharedWorldReleaseCoordinator.ReleaseView view) {
        switch (view.errorKind()) {
            case TERMINATED_DELETED: return Component.translatable("screen.sharedworld.deleted_title");
            case TERMINATED_REVOKED: return Component.translatable("screen.sharedworld.revoked_title");
            // Not error_host_title: these screens appear while QUITTING a world,
            // and "Could Not Start Shared World" read as the wrong direction.
            default: return Component.translatable("screen.sharedworld.release_error_title");
        }
    }

    static String detailFor(SharedWorldReleaseCoordinator.ReleaseView view) {
        if (view.errorMessage() != null && !J8.isBlank(view.errorMessage())) {
            return view.errorMessage();
        }
        switch (view.errorKind()) {
            case TERMINATED_DELETED: return Component.translatable("screen.sharedworld.deleted_detail").getString();
            case TERMINATED_REVOKED: return Component.translatable("screen.sharedworld.revoked_detail").getString();
            case AUTHORITATIVE_LOSS: return Component.translatable("screen.sharedworld.lifecycle_authoritative_loss").getString();
            case OBSOLETE_LOCAL_STATE: return Component.translatable("screen.sharedworld.lifecycle_obsolete_local_state").getString();
            case UNEXPECTED_LOCAL_INVARIANT_BREACH: return Component.translatable("screen.sharedworld.lifecycle_unexpected_local_invariant").getString();
            default: return Component.translatable("screen.sharedworld.finalization_error_detail").getString();
        }
    }

    private static Component actionLabelFor(SharedWorldReleaseCoordinator.ReleaseView view) {
        if (view.canRetry()) {
            return Component.translatable("screen.sharedworld.retry_finalization");
        }
        if (view.canDiscardLocalState()) {
            return Component.translatable("screen.sharedworld.return_to_sharedworld");
        }
        return Component.translatable("gui.back");
    }

    private static void handleTerminalAction(SharedWorldReleaseCoordinator releaseCoordinator, SharedWorldReleaseCoordinator.ReleaseView view, GuiScreen parent) {
        if (view.canRetry() && releaseCoordinator.retry()) {
            link.sharedworld.versioned.ClientCompat.setScreen(savingScreen(parent, releaseCoordinator.activeWorldName()));
            return;
        }
        if (view.canDiscardLocalState()) {
            if (releaseCoordinator.discardLocalReleaseState()) {
                SharedWorldClient.openMainScreen(parent);
            }
            return;
        }
        releaseCoordinator.acknowledgeTerminal();
        SharedWorldClient.openMainScreen(parent);
    }
}
