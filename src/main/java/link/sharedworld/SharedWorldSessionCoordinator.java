package link.sharedworld;


import link.sharedworld.util.J8;import link.sharedworld.api.SharedWorldApiClient;
import link.sharedworld.api.SharedWorldModels.EnterSessionResponseDto;
import link.sharedworld.api.SharedWorldModels.ObserveWaitingResponseDto;
import link.sharedworld.api.SharedWorldModels.WorldRuntimeStatusDto;
import link.sharedworld.api.SharedWorldModels.WorldSummaryDto;
import link.sharedworld.progress.SharedWorldProgressState;
import link.sharedworld.screen.HandoffWaitingScreen;
import link.sharedworld.screen.HostAcquiredScreen;
import link.sharedworld.screen.SharedWorldErrorScreen;
import link.sharedworld.host.SharedWorldHostingManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import link.sharedworld.text.Component;

public final class SharedWorldSessionCoordinator {
    private static final org.apache.logging.log4j.Logger LOGGER = org.apache.logging.log4j.LogManager.getLogger(SharedWorldSessionCoordinator.class);

    /**
     * Two-stage observe cadence: snappy for the first moments of a waiting
     * flow (connect handoffs resolve in seconds), then relaxed; pushed
     * runtime-changed events collapse the wait to an immediate observe via
     * refreshWaitingNow() anyway.
     */
    private static final long INITIAL_POLL_INTERVAL_MS = 1_000L;
    private static final long INITIAL_POLL_WINDOW_MS = 10_000L;
    private static final long SETTLED_POLL_INTERVAL_MS = 5_000L;
    private static final int WAITING_FAILURES_BEFORE_NOTICE = 3;

    private final SessionBackend backend;
    private final RecoveryPersistence recoveryStore;
    private final SharedWorldCoordinatorSupport.AsyncBridge asyncBridge;
    private final SharedWorldCoordinatorSupport.Clock clock;
    private final SharedWorldCoordinatorSupport.ClientShell clientShell;
    private final SharedWorldCoordinatorSupport.PlayerIdentity playerIdentity;
    private final HostStartupOwner hostStartupOwner;
    private final SessionUi sessionUi;
    private WaitingFlowState waitingState;
    private RecoveryFingerprint suppressedRecoveryFingerprint;
    private RecoveryFingerprint pendingRecoveredConnectFingerprint;
    private boolean autoResumeChecked;
    private long joinAttemptCounter;
    private PendingJoinAttempt pendingJoinAttempt;

    public SharedWorldSessionCoordinator(SharedWorldApiClient apiClient) {
        this(
                new SessionBackend() {
                    @Override
                    public EnterSessionResponseDto enterSession(String worldId, String waiterSessionId, boolean acknowledgeUncleanShutdown) throws Exception {
                        return apiClient.enterSession(worldId, waiterSessionId, acknowledgeUncleanShutdown);
                    }

                    @Override
                    public ObserveWaitingResponseDto observeWaiting(String worldId, String waiterSessionId) throws Exception {
                        return apiClient.observeWaiting(worldId, waiterSessionId);
                    }

                    @Override
                    public WorldRuntimeStatusDto cancelWaiting(String worldId, String waiterSessionId) throws Exception {
                        return apiClient.cancelWaiting(worldId, waiterSessionId);
                    }

                    @Override
                    public void releaseHost(String worldId, boolean graceful, long runtimeEpoch, String hostToken) throws Exception {
                        apiClient.releaseHost(worldId, graceful, runtimeEpoch, hostToken);
                    }
                },
                new SharedWorldRecoveryStore(),
                SharedWorldCoordinatorSupport.asyncBridge(SharedWorldClient.ioExecutor(), runnable -> link.sharedworld.versioned.ClientCompat.runOnClientThread(runnable)),
                SharedWorldCoordinatorSupport.systemClock(),
                SharedWorldCoordinatorSupport.liveClientShell(),
                SharedWorldCoordinatorSupport.currentPlayerIdentity(),
                (parent, result, startupMode) -> SharedWorldClient.hostingManager().beginHosting(parent, result.world(), result.assignment(), startupMode),
                new SessionUi() {
                    @Override
                    public GuiScreen joinError(GuiScreen parent, Throwable error) {
                        return new SharedWorldErrorScreen(
                                parent,
                                Component.translatable("screen.sharedworld.error_join_title"),
                                Component.literal(SharedWorldText.errorMessageOrDefault(SharedWorldApiClient.friendlyErrorMessage(error)))
                        );
                    }

                    @Override
                    public GuiScreen hostAcquired(GuiScreen parent, EnterSessionResponseDto result) {
                        return new HostAcquiredScreen(parent);
                    }

                    @Override
                    public GuiScreen waiting(GuiScreen parent, String worldId, String worldName, String ownerUuid) {
                        return new HandoffWaitingScreen(parent, worldId, worldName, ownerUuid);
                    }

                    @Override
                    public GuiScreen deleted(GuiScreen parent) {
                        return new SharedWorldErrorScreen(
                                parent,
                                Component.translatable("screen.sharedworld.deleted_title"),
                                Component.translatable("screen.sharedworld.deleted_detail")
                        );
                    }

                    @Override
                    public GuiScreen uncleanShutdownWarning(GuiScreen parent, String worldId, String worldName, WorldRuntimeStatusDto runtimeStatus) {
                        return new link.sharedworld.screen.UncleanShutdownWarningScreen(parent, worldId, worldName, runtimeStatus);
                    }

                    @Override
                    public GuiScreen confirmTakeover(GuiScreen parent, String worldName, Runnable accept, Runnable decline) {
                        return new link.sharedworld.screen.ConfirmHostTakeoverScreen(parent, worldName, accept, decline);
                    }
                }
        );
    }

    public SharedWorldSessionCoordinator(
            SessionBackend backend,
            RecoveryPersistence recoveryStore,
            SharedWorldCoordinatorSupport.AsyncBridge asyncBridge,
            SharedWorldCoordinatorSupport.Clock clock,
            SharedWorldCoordinatorSupport.ClientShell clientShell,
            SharedWorldCoordinatorSupport.PlayerIdentity playerIdentity,
            HostStartupOwner hostStartupOwner,
            SessionUi sessionUi
    ) {
        this.backend = backend;
        this.recoveryStore = recoveryStore;
        this.asyncBridge = asyncBridge;
        this.clock = clock;
        this.clientShell = clientShell;
        this.playerIdentity = playerIdentity;
        this.hostStartupOwner = hostStartupOwner;
        this.sessionUi = sessionUi;
    }

    /**
     * Start a fresh join attempt and hand off the result to the waiting/host/connect flow.
     * Preconditions: The caller selected a world and the coordinator is free to begin a new session
     * entry.
     * Postconditions: The client either connects immediately, enters the waiting flow, or opens
     * host startup.
     * Stale-work rule: The backend decides connect/wait/host; the client never infers host
     * eligibility locally.
     * Authority source: The backend enter-session response.
     */
    public void beginJoin(GuiScreen parent, WorldSummaryDto world) {
        // A double-activated Join button must not send a second enterSession:
        // the backend would see two entries (a wasted waiter or host churn)
        // even though the stale response is dropped client-side.
        if (this.pendingJoinAttempt != null && this.pendingJoinAttempt.worldId.equals(world.id())) {
            return;
        }
        beginJoinAttempt(parent, world.id(), SharedWorldText.displayWorldName(world), world.ownerUuid(), null, false, false, false, null, SharedWorldHostingManager.StartupMode.NORMAL);
    }

    public void acknowledgeUncleanShutdown(GuiScreen parent, String worldId, String worldName) {
        beginJoinAttempt(parent, worldId, worldName, null, null, false, false, true, null, SharedWorldHostingManager.StartupMode.ACKNOWLEDGED_UNCLEAN_SHUTDOWN);
    }

    /**
     * Start a fresh backend-owned session entry attempt, including restarts from waiting recovery.
     * Preconditions: The caller already chose the world and wants the backend to resolve connect /
     * wait / host.
     * Postconditions: Exactly one of connect, host-acquired, waiting, or explicit error occurs for
     * this attempt.
     * Stale-work rule: Only the newest pending join attempt may update coordinator state or UI.
     * Authority source: The backend enter-session response.
     */
    private void beginJoinAttempt(GuiScreen parent, String worldId, String worldName, String ownerUuid, String previousJoinTarget, boolean hostChangeFlow, boolean returnToSharedWorldMenu, boolean acknowledgeUncleanShutdown, RecoveryFingerprint resumedRecoveryFingerprint, SharedWorldHostingManager.StartupMode startupMode) {
        beginJoinAttempt(parent, worldId, worldName, ownerUuid, previousJoinTarget, hostChangeFlow, returnToSharedWorldMenu, acknowledgeUncleanShutdown, resumedRecoveryFingerprint, startupMode, false);
    }

    private void beginJoinAttempt(GuiScreen parent, String worldId, String worldName, String ownerUuid, String previousJoinTarget, boolean hostChangeFlow, boolean returnToSharedWorldMenu, boolean acknowledgeUncleanShutdown, RecoveryFingerprint resumedRecoveryFingerprint, SharedWorldHostingManager.StartupMode startupMode, boolean automaticTakeover) {
        PendingJoinAttempt attempt = new PendingJoinAttempt(
                ++this.joinAttemptCounter,
                worldId,
                resumedRecoveryFingerprint,
                startupMode == null ? SharedWorldHostingManager.StartupMode.NORMAL : startupMode,
                automaticTakeover
        );
        this.pendingJoinAttempt = attempt;
        this.asyncBridge.supply(
                () -> this.backend.enterSession(worldId, null, acknowledgeUncleanShutdown),
                (result, error) -> {
                    if (!matchesPendingJoinAttempt(attempt)) {
                        return;
                    }
                    this.pendingJoinAttempt = null;
                    if (this.clientShell.hasLevel() || this.clientShell.isIntegratedServerRunning()) {
                        // The menu state this attempt was started from is gone: the player entered a
                        // world (e.g. vanilla world creation) while the enter-session request was in
                        // flight. Acting now would open screens or worlds over theirs. Drop the
                        // completion; a recovery-flavored attempt re-arms the menu auto-resume so the
                        // persisted record retries at the next genuine menu tick.
                        if (attempt.recoveryFingerprint() != null) {
                            this.autoResumeChecked = false;
                            this.suppressedRecoveryFingerprint = null;
                        }
                        return;
                    }
                    if (error != null) {
                        if (SharedWorldApiClient.isDeletedWorldError(error)) {
                            clearPersistedRecoveryIfMatches(attempt.recoveryFingerprint());
                            this.clientShell.setScreen(this.sessionUi.deleted(parent));
                            return;
                        }
                        if (SharedWorldApiClient.isMembershipRevokedError(error)) {
                            clearPersistedRecoveryIfMatches(attempt.recoveryFingerprint());
                            this.clientShell.openMembershipRevokedScreen(parent);
                            return;
                        }
                        if (parent != null) {
                        }
                        this.clientShell.setScreen(this.sessionUi.joinError(parent, error));
                        return;
                    }
                    this.handleEnterSession(parent, ownerUuid, worldName, previousJoinTarget, result, hostChangeFlow, returnToSharedWorldMenu, attempt.recoveryFingerprint(), attempt.startupMode(), attempt.automaticTakeover());
                }
        );
    }

    /**
     * Drive the waiting flow poll loop and recovery auto-resume.
     * Preconditions: Waiting state, if present, is the sole active join/wait coordinator state.
     * Postconditions: Runtime observations either keep waiting, connect, or escalate to
     * assigned-host claim.
     * Stale-work rule: Poll results are ignored once the waiting state changed or transitioned.
     * Authority source: The backend runtime status and waiting heartbeat response.
     */
    public void tick(Minecraft client) {
        if (!this.autoResumeChecked && !this.clientShell.hasLevel() && !this.clientShell.isIntegratedServerRunning()) {
            this.autoResumeChecked = true;
            maybeResumePersistedRecovery();
        }
        WaitingFlowState state = this.waitingState;
        if (state == null || state.requestInFlight || state.cancelInFlight) {
            return;
        }
        long now = this.clock.nowMillis();
        long interval = now - state.waitingStartedAt < INITIAL_POLL_WINDOW_MS
                ? INITIAL_POLL_INTERVAL_MS
                : SETTLED_POLL_INTERVAL_MS;
        if (now - state.lastPollAt >= interval) {
            poll(state, now);
        }
    }

    /** Pushed runtime-changed for the waited world: observe immediately. */
    public void onWaitingWorldRuntimeChanged(String worldId) {
        WaitingFlowState state = this.waitingState;
        if (state != null && state.worldId.equals(worldId)) {
            refreshWaitingNow();
        }
    }

    public WaitingView waitingView() {
        WaitingFlowState state = this.waitingState;
        if (state == null) {
            return null;
        }
        return new WaitingView(
                state.worldId,
                state.worldName,
                state.ownerUuid,
                state.hostChangeFlow,
                state.returnToSharedWorldMenu,
                state.statusMessage,
                state.progressState,
                state.lastRuntimeStatus,
                state.cancelInFlight,
                state.parent
        );
    }

    public void cancelWaiting() {
        WaitingFlowState state = this.waitingState;
        if (state == null || state.cancelInFlight) {
            return;
        }
        state.cancelInFlight = true;
        state.statusMessage = Component.translatable(state.hostChangeFlow
                ? "screen.sharedworld.host_change_canceling"
                : "screen.sharedworld.joining_canceling").getString();
        state.progressState = progress(state.hostChangeFlow, Component.translatable("screen.sharedworld.progress.finishing_up"), state.progressState);
        if (state.waiterSessionId == null || J8.isBlank(state.waiterSessionId)) {
            exitWaitingFlowToParent(state);
            return;
        }
        this.asyncBridge.run(() -> {
            this.backend.cancelWaiting(state.worldId, state.waiterSessionId);
        }, error -> {
            if (this.waitingState != state) {
                return;
            }
            if (error != null) {
                // Cancel is best-effort by protocol design: the waiter entry
                // expires server-side and election recomputes without it
                // ([P3]/[P4]), so an unreachable backend must never trap the
                // player on the waiting screen. Leave anyway.
                LOGGER.warn(
                        "SharedWorld Retro waiting cancel did not reach the backend for {}; leaving anyway (the waiter entry expires on its own)",
                        state.worldId,
                        error
                );
            }
            exitWaitingFlowToParent(state);
        });
    }

    private void exitWaitingFlowToParent(WaitingFlowState state) {
        this.waitingState = null;
        clearPersistedRecovery();
        this.clientShell.clearPlaySession();
        if (state.returnToSharedWorldMenu) {
            this.clientShell.openMainScreen(state.parent);
        } else {
            this.clientShell.setScreen(state.parent);
        }
    }

    public void resumeAfterHostStartupCancel() {
        WaitingFlowState state = this.waitingState;
        if (state == null) {
            return;
        }
        state.requestInFlight = false;
        state.statusMessage = Component.translatable("screen.sharedworld.waiting").getString();
        state.progressState = progress(state.hostChangeFlow, Component.translatable("screen.sharedworld.progress.waiting_for_host"), state.progressState);
        state.lastPollAt = 0L;
    }

    /** Forces the next tick to poll the waited world immediately. */
    public void refreshWaitingNow() {
        WaitingFlowState state = this.waitingState;
        if (state != null) {
            state.lastPollAt = 0L;
        }
    }

    public void onUnexpectedGuestDisconnect(SharedWorldPlaySessionTracker.RecoverySession recovery) {
        if (recovery == null) {
            return;
        }
        try {
            savePersistedRecovery(new SharedWorldRecoveryStore.RecoveryRecord(
                    recovery.worldId(),
                    recovery.worldName(),
                    recovery.runtimeEpoch(),
                    "disconnect-recovery",
                    recovery.previousJoinTarget(),
                    null
            ));
        } catch (Exception exception) {
            // The crash-recovery path finds nothing if this write is lost;
            // control flow is unchanged, but the loss must be visible.
            LOGGER.warn("SharedWorld Retro could not persist the disconnect-recovery record for {}", recovery.worldId(), exception);
        }
    }

    /**
     * Exit the current guest play session once the backend says its hosting runtime is over, then
     * immediately re-enter the backend-owned join flow (wait / connect / host).
     * Preconditions: The guest runtime watcher observed an authoritative non-live runtime for the
     * connected world.
     * Postconditions: The client leaves the dead server proactively (no vanilla timeout) and the
     * normal enter-session flow owns what happens next.
     * Stale-work rule: An already-active waiting flow or pending join attempt keeps ownership; this
     * becomes a no-op.
     * Authority source: The backend runtime status observation that triggered the departure.
     */
    public boolean beginHostDepartureRejoin(GuiScreen parent, String worldId, String worldName, String previousJoinTarget) {
        if (worldId == null || J8.isBlank(worldId)) {
            return false;
        }
        if (this.waitingState != null || this.pendingJoinAttempt != null) {
            return false;
        }
        // A departure rejoin only makes sense for a player who is INSIDE the
        // departed world right now. Without this, a stale observation (zombie
        // session, deferred push) yanked players off whatever screen they
        // were on, and could convert straight into hosting.
        SharedWorldPlaySessionTracker.ActiveWorldSession current = this.clientShell.currentPlaySession();
        if (current == null
                || current.role() != SharedWorldPlaySessionTracker.SessionRole.GUEST
                || !worldId.equals(current.worldId())
                || !this.clientShell.hasLevel()) {
            return false;
        }
        this.clientShell.disconnectFromWorld();
        this.clientShell.clearPlaySession();
        this.clientShell.setScreen(this.sessionUi.waiting(parent, worldId, worldName, null));
        // No takeover confirmation on this path: the player was IN the world
        // seconds ago and is now on the visible (cancellable) waiting screen;
        // continuity is the feature. The guards above are what prevent the
        // auto-host-from-the-menu bug; the confirmation is reserved for
        // crash-RESUMED waits, where the intent may be days old.
        beginJoinAttempt(
                parent,
                worldId,
                worldName,
                null,
                previousJoinTarget,
                true,
                true,
                false,
                null,
                SharedWorldHostingManager.StartupMode.NORMAL,
                false
        );
        return true;
    }

    /** A kicked/banned guest must not resume; drop the persisted disconnect-recovery record. */
    public void clearPersistedGuestRecovery() {
        this.recoveryStore.clear();
    }

    public boolean openRecoveryScreenIfPresent(GuiScreen fallbackParent) {
        SharedWorldRecoveryStore.RecoveryRecord record = this.recoveryStore.load();
        if (record == null || isRecoverySuppressed(record)) {
            return false;
        }
        resumePersistedRecovery(record, fallbackParent);
        return true;
    }

    public void onGuestSessionJoined(SharedWorldPlaySessionTracker.ActiveWorldSession session) {
        if (session == null || session.role() != SharedWorldPlaySessionTracker.SessionRole.GUEST) {
            return;
        }
        RecoveryFingerprint fingerprint = this.pendingRecoveredConnectFingerprint;
        if (fingerprint == null || !fingerprint.worldId().equals(session.worldId())) {
            return;
        }
        clearPersistedRecoveryIfMatches(fingerprint);
    }

    private void maybeResumePersistedRecovery() {
        SharedWorldRecoveryStore.RecoveryRecord record = this.recoveryStore.load();
        if (record == null || this.waitingState != null) {
            return;
        }
        resumePersistedRecovery(record, null);
    }

    private void resumePersistedRecovery(SharedWorldRecoveryStore.RecoveryRecord record, GuiScreen parent) {
        RecoveryFingerprint fingerprint = fingerprint(record);
        this.suppressedRecoveryFingerprint = fingerprint;
        if (!resumesThroughWaiting(record)) {
            beginJoinAttempt(
                    parent,
                    record.worldId(),
                    record.worldName(),
                    null,
                    record.previousJoinTarget(),
                    true,
                    true,
                    false,
                    fingerprint,
                    SharedWorldHostingManager.StartupMode.NORMAL
            );
            return;
        }
        startWaitingFlow(
                parent,
                record.worldId(),
                record.worldName(),
                null,
                record.previousJoinTarget(),
                record.waiterSessionId(),
                true,
                true,
                // A crash-resumed WAITING flow was never a user decision to
                // host; keep the takeover confirmation in front of it.
                true
        );
    }

    private boolean resumesThroughWaiting(SharedWorldRecoveryStore.RecoveryRecord record) {
        String flowKind = normalizeRecoveryValue(record.flowKind());
        if ("waiting".equals(flowKind)) {
            return true;
        }
        if ("disconnect-recovery".equals(flowKind)) {
            return false;
        }
        return record.waiterSessionId() != null && !J8.isBlank(record.waiterSessionId());
    }

    /**
     * Interpret an enter-session result without mixing it with the waiting flow poll logic.
     * Preconditions: The result came from the backend and belongs to the current user request.
     * Postconditions: Exactly one of connect, host-acquired, or waiting flow activation occurs.
     * Stale-work rule: Runtime data is only used to connect immediately when the backend already
     * exposed a join target.
     * Authority source: The backend enter-session response.
     */
    private void handleEnterSession(GuiScreen parent, String ownerUuid, String worldName, String previousJoinTarget, EnterSessionResponseDto result, boolean hostChangeFlow, boolean returnToSharedWorldMenu, RecoveryFingerprint resumedRecoveryFingerprint, SharedWorldHostingManager.StartupMode startupMode, boolean automaticTakeover) {
        if ("connect".equals(result.action())) {
            String target = result.runtime() != null ? result.runtime().joinTarget() : null;
            if (target != null && !J8.isBlank(target)) {
                String hostVersion = result.runtime().hostMinecraftVersion();
                String localVersion = link.sharedworld.versioned.ClientCompat.currentMinecraftVersion();
                if (link.sharedworld.host.WorldVersionGatePolicy.decideGuestJoin(hostVersion, localVersion)
                        == link.sharedworld.host.WorldVersionGatePolicy.GuestDecision.BLOCK_VERSION_MISMATCH) {
                    this.clientShell.setScreen(this.sessionUi.joinError(
                            parent,
                            new IllegalStateException(SharedWorldText.string(
                                    "screen.sharedworld.error_host_version_mismatch", hostVersion, localVersion))
                    ));
                    return;
                }
                beginConnectHandoff(parent, result.world().id(), worldName, result.runtime().runtimeEpoch(), target, resumedRecoveryFingerprint);
                return;
            }
        }
        if ("host".equals(result.action()) && result.assignment() != null) {
            clearPersistedRecoveryIfMatches(resumedRecoveryFingerprint);
            if (automaticTakeover) {
                // The player never asked to host; they were pulled here by a
                // host-departure rejoin. The backend has already assigned the
                // lease, so this is a real decision: host, or hand the lease
                // back (gracefully, so the next waiter is elected).
                this.clientShell.setScreen(this.sessionUi.confirmTakeover(
                        parent,
                        worldName,
                        () -> hostAfterEnvironmentCheck(parent, result, worldName, startupMode),
                        () -> declineTakeover(parent, result)
                ));
                return;
            }
            hostAfterEnvironmentCheck(parent, result, worldName, startupMode);
            return;
        }
        if ("warn-host".equals(result.action())) {
            clearPersistedRecoveryIfMatches(resumedRecoveryFingerprint);
            this.clientShell.setScreen(this.sessionUi.uncleanShutdownWarning(parent, result.world().id(), worldName, result.runtime()));
            return;
        }
        if (!"wait".equals(result.action()) || result.waiterSessionId() == null || J8.isBlank(result.waiterSessionId())) {
            this.clientShell.setScreen(this.sessionUi.joinError(
                    parent,
                    new IllegalStateException(SharedWorldText.string("screen.sharedworld.waiting_error_invalid_response"))
            ));
            return;
        }
        startWaitingFlow(parent, result.world().id(), worldName, ownerUuid, previousJoinTarget, result.waiterSessionId(), hostChangeFlow, returnToSharedWorldMenu, automaticTakeover);
    }

    /**
     * Last gate before hosting: when this client differs from the one that wrote the latest
     * snapshot in ways that change the world for good (another Minecraft version, missing
     * mods), the player confirms first. A warning, never a block. It runs before any download or world open, so declining is the
     * same clean lease hand-back as declining a takeover.
     */
    private void hostAfterEnvironmentCheck(GuiScreen parent, EnterSessionResponseDto result, String worldName, SharedWorldHostingManager.StartupMode startupMode) {
        Runnable host = () -> {
            this.hostStartupOwner.beginHosting(parent, result, startupMode);
            this.clientShell.setScreen(this.sessionUi.hostAcquired(parent, result));
        };
        link.sharedworld.host.HostEnvironmentCheck.Changes changes = link.sharedworld.host.HostEnvironmentCheck.compare(
                result.world().lastSnapshotDataVersion(),
                result.world().lastSnapshotMinecraftVersion(),
                result.lastSnapshotHostMods(),
                link.sharedworld.versioned.ClientCompat.currentDataVersion(),
                link.sharedworld.versioned.ClientCompat.currentMinecraftVersion(),
                result.lastSnapshotHostMods() == null ? java.util.Collections.emptyList() : link.sharedworld.platform.SharedWorldPlatform.get().gameplayMods()
        );
        if (changes.isEmpty()) {
            host.run();
            return;
        }
        this.clientShell.setScreen(this.sessionUi.hostEnvironmentWarning(parent, worldName, changes, host, () -> declineTakeover(parent, result)));
    }

    /**
     * Declining an automatic takeover or the environment warning hands the
     * freshly-assigned lease back gracefully (electing the next waiter, if any)
     * and returns to the menu.
     */
    private void declineTakeover(GuiScreen parent, EnterSessionResponseDto result) {
        String worldId = result.world().id();
        long runtimeEpoch = result.assignment().runtimeEpoch();
        String hostToken = result.assignment().hostToken();
        this.asyncBridge.run(
                () -> this.backend.releaseHost(worldId, true, runtimeEpoch, hostToken),
                (error) -> {
                    if (error != null) {
                        LOGGER.warn("SharedWorld Retro declined-takeover release failed for {}", worldId, error);
                    }
                    this.clientShell.openMainScreen(parent);
                }
        );
    }

    private void startWaitingFlow(GuiScreen parent, String worldId, String worldName, String ownerUuid, String previousJoinTarget, String waiterSessionId, boolean hostChangeFlow, boolean returnToSharedWorldMenu, boolean automaticTakeover) {
        this.waitingState = new WaitingFlowState(++this.joinAttemptCounter, parent, worldId, worldName, ownerUuid, previousJoinTarget, waiterSessionId, hostChangeFlow, returnToSharedWorldMenu, automaticTakeover);
        this.waitingState.waitingStartedAt = this.clock.nowMillis();
        this.waitingState.progressState = progress(hostChangeFlow, Component.translatable("screen.sharedworld.progress.waiting_for_host"), null);
        if (waiterSessionId != null && !J8.isBlank(waiterSessionId)) {
            try {
                savePersistedRecovery(new SharedWorldRecoveryStore.RecoveryRecord(
                        worldId,
                        worldName,
                        0L,
                        "waiting",
                        previousJoinTarget,
                        waiterSessionId
                ));
            } catch (Exception exception) {
                LOGGER.warn("SharedWorld Retro could not persist the waiting recovery record for {}", worldId, exception);
            }
        }
        this.clientShell.setScreen(this.sessionUi.waiting(parent, worldId, worldName, ownerUuid));
    }

    /**
     * Observe the authoritative waiting/runtime state and decide whether to keep waiting, connect,
     * or claim an assigned host slot.
     * Preconditions: The provided state is still the active waiting flow owned by this coordinator.
     * Postconditions: The waiting UI is updated, or the flow transitions to connect /
     * host-acquired.
     * Stale-work rule: Async completions are ignored once waitingState no longer points at this
     * flow.
     * Authority source: The backend waiting heartbeat or runtime status response.
     */
    private void poll(WaitingFlowState state, long now) {
        if (state.waiterSessionId == null || J8.isBlank(state.waiterSessionId)) {
            restartWaitingAttempt(state);
            return;
        }
        state.requestInFlight = true;
        state.lastPollAt = now;
        final long attemptId = state.attemptId;
        this.asyncBridge.supply(() -> this.backend.observeWaiting(state.worldId, state.waiterSessionId), (observation, error) -> {
            if (this.waitingState != state || state.attemptId != attemptId) {
                return;
            }
            state.requestInFlight = false;
            if (error != null) {
                if (SharedWorldApiClient.isDeletedWorldError(error)) {
                    this.waitingState = null;
                    clearPersistedRecovery();
                    this.clientShell.setScreen(this.sessionUi.deleted(state.parent));
                    return;
                }
                if (SharedWorldApiClient.isMembershipRevokedError(error)) {
                    this.waitingState = null;
                    clearPersistedRecovery();
                    this.clientShell.openMembershipRevokedScreen(state.parent);
                    return;
                }
                // Transient failures never end the wait (the host may still
                // return), but the player must see that reaching SharedWorld
                // is the current problem instead of a frozen waiting label.
                state.consecutivePollFailures += 1;
                if (state.consecutivePollFailures >= WAITING_FAILURES_BEFORE_NOTICE) {
                    state.progressState = progress(
                            state.hostChangeFlow,
                            Component.translatable("screen.sharedworld.waiting_backend_retrying"),
                            state.progressState
                    );
                }
                return;
            }
            state.consecutivePollFailures = 0;
            SharedWorldWaitingFlowLogic.PollDecision decision = SharedWorldWaitingFlowLogic.evaluateObservation(state.hostChangeFlow, observation);
            applyPollDecision(state, decision);
        });
    }

    private void applyPollDecision(WaitingFlowState state, SharedWorldWaitingFlowLogic.PollDecision decision) {
        if (this.clientShell.hasLevel() || this.clientShell.isIntegratedServerRunning()) {
            // A world is open even though the waiting flow assumes the client sits on the waiting
            // screen: never connect, restart, or swap screens over the player's world. Keep the
            // flow as-is; the next poll re-evaluates once the client is back at a menu.
            return;
        }
        switch (decision.outcome()) {
            case CONNECT: {
                this.waitingState = null;
                clearPersistedRecovery();
                beginConnectHandoff(state.parent, state.worldId, state.worldName, decision.runtimeEpoch(), decision.connectTarget(), null);
            }
                break;
            case RESTART: restartWaitingAttempt(state);
                break;
            case STAY_WAITING: {
                state.waiterSessionId = decision.waiterSessionId();
                state.lastRuntimeStatus = decision.runtimeStatus();
                state.statusMessage = decision.statusMessage();
                state.progressState = progress(state.hostChangeFlow, decision.progressLabel(), state.progressState);
                persistWaitingRecovery(state);
            }
                break;
            case ERROR: {
                this.waitingState = null;
                clearPersistedRecovery();
                this.clientShell.setScreen(this.sessionUi.joinError(
                        state.parent,
                        new IllegalStateException(decision.errorMessage())
                ));
            }
                break;
        }
    }

    private void restartWaitingAttempt(WaitingFlowState state) {
        if (this.waitingState != state) {
            return;
        }
        this.waitingState = null;
        clearPersistedRecovery();
        beginJoinAttempt(
                state.parent,
                state.worldId,
                state.worldName,
                state.ownerUuid,
                state.previousJoinTarget,
                state.hostChangeFlow,
                state.returnToSharedWorldMenu,
                false,
                null,
                SharedWorldHostingManager.StartupMode.NORMAL,
                state.automaticTakeover
        );
    }

    private void persistWaitingRecovery(WaitingFlowState state) {
        if (state.waiterSessionId == null || J8.isBlank(state.waiterSessionId)) {
            clearPersistedRecovery();
            return;
        }
        try {
            savePersistedRecovery(new SharedWorldRecoveryStore.RecoveryRecord(
                    state.worldId,
                    state.worldName,
                    0L,
                    "waiting",
                    state.previousJoinTarget,
                    state.waiterSessionId
            ));
        } catch (Exception exception) {
            LOGGER.warn("SharedWorld Retro could not persist the waiting recovery record for {}", state.worldId, exception);
        }
    }

    private void savePersistedRecovery(SharedWorldRecoveryStore.RecoveryRecord record) throws Exception {
        this.recoveryStore.save(record);
        this.suppressedRecoveryFingerprint = null;
        this.pendingRecoveredConnectFingerprint = null;
    }

    private void clearPersistedRecovery() {
        this.recoveryStore.clear();
        this.suppressedRecoveryFingerprint = null;
        this.pendingRecoveredConnectFingerprint = null;
    }

    private void clearPersistedRecoveryIfMatches(RecoveryFingerprint fingerprint) {
        if (fingerprint == null) {
            return;
        }
        SharedWorldRecoveryStore.RecoveryRecord current = this.recoveryStore.load();
        if (current != null && fingerprint.equals(fingerprint(current))) {
            clearPersistedRecovery();
            return;
        }
        if (fingerprint.equals(this.suppressedRecoveryFingerprint)) {
            this.suppressedRecoveryFingerprint = null;
        }
        if (fingerprint.equals(this.pendingRecoveredConnectFingerprint)) {
            this.pendingRecoveredConnectFingerprint = null;
        }
    }

    private boolean isRecoverySuppressed(SharedWorldRecoveryStore.RecoveryRecord record) {
        return this.suppressedRecoveryFingerprint != null
                && this.suppressedRecoveryFingerprint.equals(fingerprint(record));
    }

    private static RecoveryFingerprint fingerprint(SharedWorldRecoveryStore.RecoveryRecord record) {
        return new RecoveryFingerprint(
                record.worldId(),
                record.worldName(),
                record.runtimeEpoch(),
                normalizeRecoveryValue(record.flowKind()),
                normalizeRecoveryValue(record.previousJoinTarget()),
                normalizeRecoveryValue(record.waiterSessionId())
        );
    }

    private static String normalizeRecoveryValue(String value) {
        return value == null ? "" : value;
    }

    private static SharedWorldProgressState progress(boolean hostChangeFlow, Component label, SharedWorldProgressState previous) {
        return SharedWorldProgressState.indeterminate(
                Component.translatable(hostChangeFlow ? "screen.sharedworld.host_change" : "screen.sharedworld.joining_title"),
                label,
                "handoff_wait",
                previous
        );
    }

    private void beginConnectHandoff(GuiScreen parent, String worldId, String worldName, long runtimeEpoch, String joinTarget, RecoveryFingerprint resumedRecoveryFingerprint) {
        this.pendingRecoveredConnectFingerprint = resumedRecoveryFingerprint;
        this.clientShell.connect(parent, joinTarget, worldId, worldName, runtimeEpoch, error -> handleConnectHandoffFailure(parent, worldId, resumedRecoveryFingerprint, error));
    }

    private void handleConnectHandoffFailure(GuiScreen parent, String worldId, RecoveryFingerprint resumedRecoveryFingerprint, Throwable error) {
        if (resumedRecoveryFingerprint != null && resumedRecoveryFingerprint.equals(this.pendingRecoveredConnectFingerprint)) {
            this.pendingRecoveredConnectFingerprint = null;
        }
        // The connector armed a pending guest session before the connection
        // attempt; left in place it would bind to whatever server the player
        // joins next, including plain vanilla ones.
        this.clientShell.clearPlaySession();
        if (parent != null) {
        }
        this.clientShell.setScreen(this.sessionUi.joinError(
                parent,
                new IllegalStateException(SharedWorldText.string("screen.sharedworld.join_connect_failed"))
        ));
    }

    private boolean matchesPendingJoinAttempt(PendingJoinAttempt attempt) {
        return this.pendingJoinAttempt != null
                && this.pendingJoinAttempt.attemptId == attempt.attemptId
                && this.pendingJoinAttempt.worldId.equals(attempt.worldId);
    }

    public static final class WaitingView {
        private final String worldId;
        private final String worldName;
        private final String ownerUuid;
        private final boolean hostChangeFlow;
        private final boolean returnToSharedWorldMenu;
        private final String statusMessage;
        private final SharedWorldProgressState progressState;
        private final WorldRuntimeStatusDto runtimeStatus;
        private final boolean cancelInFlight;
        private final GuiScreen parent;

        public WaitingView(String worldId, String worldName, String ownerUuid, boolean hostChangeFlow, boolean returnToSharedWorldMenu, String statusMessage, SharedWorldProgressState progressState, WorldRuntimeStatusDto runtimeStatus, boolean cancelInFlight, GuiScreen parent) {
            this.worldId = worldId;
            this.worldName = worldName;
            this.ownerUuid = ownerUuid;
            this.hostChangeFlow = hostChangeFlow;
            this.returnToSharedWorldMenu = returnToSharedWorldMenu;
            this.statusMessage = statusMessage;
            this.progressState = progressState;
            this.runtimeStatus = runtimeStatus;
            this.cancelInFlight = cancelInFlight;
            this.parent = parent;
        }

        public String worldId() {
            return this.worldId;
        }

        public String worldName() {
            return this.worldName;
        }

        public String ownerUuid() {
            return this.ownerUuid;
        }

        public boolean hostChangeFlow() {
            return this.hostChangeFlow;
        }

        public boolean returnToSharedWorldMenu() {
            return this.returnToSharedWorldMenu;
        }

        public String statusMessage() {
            return this.statusMessage;
        }

        public SharedWorldProgressState progressState() {
            return this.progressState;
        }

        public WorldRuntimeStatusDto runtimeStatus() {
            return this.runtimeStatus;
        }

        public boolean cancelInFlight() {
            return this.cancelInFlight;
        }

        public GuiScreen parent() {
            return this.parent;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            WaitingView other = (WaitingView) o;
            return java.util.Objects.equals(this.worldId, other.worldId) && java.util.Objects.equals(this.worldName, other.worldName) && java.util.Objects.equals(this.ownerUuid, other.ownerUuid) && this.hostChangeFlow == other.hostChangeFlow && this.returnToSharedWorldMenu == other.returnToSharedWorldMenu && java.util.Objects.equals(this.statusMessage, other.statusMessage) && java.util.Objects.equals(this.progressState, other.progressState) && java.util.Objects.equals(this.runtimeStatus, other.runtimeStatus) && this.cancelInFlight == other.cancelInFlight && java.util.Objects.equals(this.parent, other.parent);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.worldId, this.worldName, this.ownerUuid, this.hostChangeFlow, this.returnToSharedWorldMenu, this.statusMessage, this.progressState, this.runtimeStatus, this.cancelInFlight, this.parent);
        }

        @Override
        public String toString() {
            return "WaitingView[" + "worldId=" + this.worldId + ", " + "worldName=" + this.worldName + ", " + "ownerUuid=" + this.ownerUuid + ", " + "hostChangeFlow=" + this.hostChangeFlow + ", " + "returnToSharedWorldMenu=" + this.returnToSharedWorldMenu + ", " + "statusMessage=" + this.statusMessage + ", " + "progressState=" + this.progressState + ", " + "runtimeStatus=" + this.runtimeStatus + ", " + "cancelInFlight=" + this.cancelInFlight + ", " + "parent=" + this.parent + "]";
        }

    
    }

    private static final class WaitingFlowState {
        private final long attemptId;
        private final GuiScreen parent;
        private final String worldId;
        private final String worldName;
        private final String ownerUuid;
        private final String previousJoinTarget;
        private String waiterSessionId;
        private final boolean hostChangeFlow;
        private final boolean returnToSharedWorldMenu;
        private final boolean automaticTakeover;
        private long lastPollAt;
        private long waitingStartedAt;
        private boolean requestInFlight;
        private int consecutivePollFailures;
        private boolean cancelInFlight;
        private String statusMessage = Component.translatable("screen.sharedworld.waiting").getString();
        private SharedWorldProgressState progressState;
        private WorldRuntimeStatusDto lastRuntimeStatus;

        private WaitingFlowState(long attemptId, GuiScreen parent, String worldId, String worldName, String ownerUuid, String previousJoinTarget, String waiterSessionId, boolean hostChangeFlow, boolean returnToSharedWorldMenu, boolean automaticTakeover) {
            this.attemptId = attemptId;
            this.parent = parent;
            this.worldId = worldId;
            this.worldName = worldName;
            this.ownerUuid = ownerUuid;
            this.previousJoinTarget = previousJoinTarget;
            this.waiterSessionId = waiterSessionId;
            this.hostChangeFlow = hostChangeFlow;
            this.returnToSharedWorldMenu = returnToSharedWorldMenu;
            this.automaticTakeover = automaticTakeover;
        }
    }

    private static final class PendingJoinAttempt {
        private final long attemptId;
        private final String worldId;
        private final RecoveryFingerprint recoveryFingerprint;
        private final SharedWorldHostingManager.StartupMode startupMode;
        private final boolean automaticTakeover;

        public PendingJoinAttempt(long attemptId, String worldId, RecoveryFingerprint recoveryFingerprint, SharedWorldHostingManager.StartupMode startupMode, boolean automaticTakeover) {
            this.attemptId = attemptId;
            this.worldId = worldId;
            this.recoveryFingerprint = recoveryFingerprint;
            this.startupMode = startupMode;
            this.automaticTakeover = automaticTakeover;
        }

        public long attemptId() {
            return this.attemptId;
        }

        public String worldId() {
            return this.worldId;
        }

        public RecoveryFingerprint recoveryFingerprint() {
            return this.recoveryFingerprint;
        }

        public SharedWorldHostingManager.StartupMode startupMode() {
            return this.startupMode;
        }

        public boolean automaticTakeover() {
            return this.automaticTakeover;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            PendingJoinAttempt other = (PendingJoinAttempt) o;
            return this.attemptId == other.attemptId && java.util.Objects.equals(this.worldId, other.worldId) && java.util.Objects.equals(this.recoveryFingerprint, other.recoveryFingerprint) && java.util.Objects.equals(this.startupMode, other.startupMode) && this.automaticTakeover == other.automaticTakeover;
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.attemptId, this.worldId, this.recoveryFingerprint, this.startupMode, this.automaticTakeover);
        }

        @Override
        public String toString() {
            return "PendingJoinAttempt[" + "attemptId=" + this.attemptId + ", " + "worldId=" + this.worldId + ", " + "recoveryFingerprint=" + this.recoveryFingerprint + ", " + "startupMode=" + this.startupMode + ", " + "automaticTakeover=" + this.automaticTakeover + "]";
        }

    
    }

    private static final class RecoveryFingerprint {
        private final String worldId;
        private final String worldName;
        private final long runtimeEpoch;
        private final String flowKind;
        private final String previousJoinTarget;
        private final String waiterSessionId;

        public RecoveryFingerprint(String worldId, String worldName, long runtimeEpoch, String flowKind, String previousJoinTarget, String waiterSessionId) {
            this.worldId = worldId;
            this.worldName = worldName;
            this.runtimeEpoch = runtimeEpoch;
            this.flowKind = flowKind;
            this.previousJoinTarget = previousJoinTarget;
            this.waiterSessionId = waiterSessionId;
        }

        public String worldId() {
            return this.worldId;
        }

        public String worldName() {
            return this.worldName;
        }

        public long runtimeEpoch() {
            return this.runtimeEpoch;
        }

        public String flowKind() {
            return this.flowKind;
        }

        public String previousJoinTarget() {
            return this.previousJoinTarget;
        }

        public String waiterSessionId() {
            return this.waiterSessionId;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            RecoveryFingerprint other = (RecoveryFingerprint) o;
            return java.util.Objects.equals(this.worldId, other.worldId) && java.util.Objects.equals(this.worldName, other.worldName) && this.runtimeEpoch == other.runtimeEpoch && java.util.Objects.equals(this.flowKind, other.flowKind) && java.util.Objects.equals(this.previousJoinTarget, other.previousJoinTarget) && java.util.Objects.equals(this.waiterSessionId, other.waiterSessionId);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.worldId, this.worldName, this.runtimeEpoch, this.flowKind, this.previousJoinTarget, this.waiterSessionId);
        }

        @Override
        public String toString() {
            return "RecoveryFingerprint[" + "worldId=" + this.worldId + ", " + "worldName=" + this.worldName + ", " + "runtimeEpoch=" + this.runtimeEpoch + ", " + "flowKind=" + this.flowKind + ", " + "previousJoinTarget=" + this.previousJoinTarget + ", " + "waiterSessionId=" + this.waiterSessionId + "]";
        }

    
    }

    public interface SessionBackend {
        EnterSessionResponseDto enterSession(String worldId, String waiterSessionId, boolean acknowledgeUncleanShutdown) throws Exception;

        ObserveWaitingResponseDto observeWaiting(String worldId, String waiterSessionId) throws Exception;

        WorldRuntimeStatusDto cancelWaiting(String worldId, String waiterSessionId) throws Exception;

        /** Hands a freshly-assigned lease back (declined automatic takeover). */
        void releaseHost(String worldId, boolean graceful, long runtimeEpoch, String hostToken) throws Exception;
    }

    public interface RecoveryPersistence {
        SharedWorldRecoveryStore.RecoveryRecord load();

        void save(SharedWorldRecoveryStore.RecoveryRecord record) throws Exception;

        void clear();
    }

    public interface SessionUi {
        GuiScreen joinError(GuiScreen parent, Throwable error);

        GuiScreen hostAcquired(GuiScreen parent, EnterSessionResponseDto result);

        GuiScreen waiting(GuiScreen parent, String worldId, String worldName, String ownerUuid);

        GuiScreen deleted(GuiScreen parent);

        GuiScreen uncleanShutdownWarning(GuiScreen parent, String worldId, String worldName, WorldRuntimeStatusDto runtimeStatus);

        /** "The host left; take over hosting?" decision for automatic takeovers. */
        GuiScreen confirmTakeover(GuiScreen parent, String worldName, Runnable accept, Runnable decline);

        default GuiScreen hostEnvironmentWarning(GuiScreen parent, String worldName, link.sharedworld.host.HostEnvironmentCheck.Changes changes, Runnable accept, Runnable decline) {
            return new link.sharedworld.screen.HostEnvironmentWarningScreen(parent, worldName, changes, accept, decline);
        }
    }

    @FunctionalInterface
    public interface HostStartupOwner {
        void beginHosting(GuiScreen parent, EnterSessionResponseDto result, SharedWorldHostingManager.StartupMode startupMode);
    }
}
