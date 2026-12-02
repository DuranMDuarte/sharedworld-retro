package link.sharedworld.screen;


import link.sharedworld.util.J8;import link.sharedworld.SharedWorldCustomIconStore;
import link.sharedworld.SharedWorldCustomIconStore.SelectedIcon;
import link.sharedworld.api.SharedWorldApiClient;
import link.sharedworld.api.SharedWorldModels.WorldDetailsDto;
import link.sharedworld.api.SharedWorldModels.WorldMembershipDto;
import link.sharedworld.api.SharedWorldModels.WorldSnapshotSummaryDto;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import static link.sharedworld.util.Errors.rootCause;

final class EditSharedWorldDataController {
    private final SharedWorldApiClient apiClient;
    private final SharedWorldCustomIconStore iconStore;
    private final Executor ioExecutor;
    private final Consumer<Runnable> mainThreadExecutor;

    EditSharedWorldDataController(
            SharedWorldApiClient apiClient,
            SharedWorldCustomIconStore iconStore,
            Executor ioExecutor,
            Consumer<Runnable> mainThreadExecutor
    ) {
        this.apiClient = apiClient;
        this.iconStore = iconStore;
        this.ioExecutor = ioExecutor;
        this.mainThreadExecutor = mainThreadExecutor;
    }

    void reload(String worldId, Consumer<LoadedState> onSuccess, Consumer<Throwable> onError) {
        submit(() -> {
            WorldDetailsDto loadedDetails = this.apiClient.getWorld(worldId);
            WorldSnapshotSummaryDto[] snapshotArray = this.apiClient.listSnapshots(worldId);
            // 0.4.1 backends stop inlining usage into world details; the
            // dedicated fetch is display-only and must never fail reload.
            link.sharedworld.api.SharedWorldModels.StorageUsageSummaryDto usage = loadedDetails.storageUsage();
            if (usage == null) {
                try {
                    usage = this.apiClient.getStorageUsage(worldId);
                } catch (Exception ignored) {
                    usage = null;
                }
            }
            return new LoadedState(loadedDetails, J8.listOf(snapshotArray), usage);
        }, onSuccess, onError);
    }

    void saveDetails(SaveDetailsRequest request, Consumer<WorldDetailsDto> onSuccess, Consumer<Throwable> onError) {
        submit(() -> {
            String customIconBase64 = SharedWorldMetadataIcons.encodeSelectedIcon(this.iconStore, request.selectedIcon());
            return this.apiClient.updateWorld(
                    request.worldId(),
                    request.name(),
                    request.motd(),
                    null,
                    customIconBase64,
                    request.clearCustomIcon()
            );
        }, onSuccess, onError);
    }

    void restoreSnapshot(String worldId, String snapshotId, Runnable onSuccess, Consumer<Throwable> onError) {
        submit(() -> this.apiClient.restoreSnapshot(worldId, snapshotId), onSuccess, onError);
    }

    void deleteSnapshots(String worldId, java.util.List<String> snapshotIds, Runnable onSuccess, Consumer<Throwable> onError) {
        submit(() -> this.apiClient.deleteSnapshots(worldId, snapshotIds), onSuccess, onError);
    }

    void kickMember(String worldId, String playerUuid, Runnable onSuccess, Consumer<Throwable> onError) {
        submit(() -> this.apiClient.kickMember(worldId, playerUuid), onSuccess, onError);
    }

    void setMemberCommandPermission(
            String worldId,
            String playerUuid,
            boolean canUseCommands,
            Consumer<WorldMembershipDto> onSuccess,
            Consumer<Throwable> onError
    ) {
        submit(() -> this.apiClient.setMemberCommandPermission(worldId, playerUuid, canUseCommands), onSuccess, onError);
    }

    void saveSettings(
            String worldId,
            link.sharedworld.api.SharedWorldModels.WorldSettingsDto settings,
            Consumer<WorldDetailsDto> onSuccess,
            Consumer<Throwable> onError
    ) {
        submit(() -> this.apiClient.putWorldSettings(worldId, settings), onSuccess, onError);
    }

    /** Runs work on the IO executor and delivers its result (or root cause) on the main thread. */
    private <T> void submit(Callable<T> work, Consumer<T> onSuccess, Consumer<Throwable> onError) {
        CompletableFuture.supplyAsync(() -> {
            try {
                return work.call();
            } catch (Exception exception) {
                throw new CompletionException(exception);
            }
        }, this.ioExecutor).whenComplete((result, error) -> this.mainThreadExecutor.accept(() -> {
            if (error != null) {
                onError.accept(rootCause(error));
                return;
            }
            onSuccess.accept(result);
        }));
    }

    private void submit(ThrowingRunnable work, Runnable onSuccess, Consumer<Throwable> onError) {
        submit(() -> {
            work.run();
            return null;
        }, ignored -> onSuccess.run(), onError);
    }

    @FunctionalInterface
    private interface ThrowingRunnable {
        void run() throws Exception;
    }

    static List<WorldMembershipDto> normalizedMemberships(WorldDetailsDto details) {
        List<WorldMembershipDto> memberships = details.memberships() == null
                ? new ArrayList<>()
                : new ArrayList<>(J8.listOf(details.memberships()));
        WorldMembershipDto currentMembership = details.membership();
        if (currentMembership != null) {
            boolean hasCurrentMembership = memberships.stream()
                    .anyMatch(entry -> Objects.equals(entry.playerUuid(), currentMembership.playerUuid()));
            if (!hasCurrentMembership) {
                memberships.add(0, currentMembership);
            }
        }
        return memberships;
    }

    static List<WorldSnapshotSummaryDto> sortedSnapshots(List<WorldSnapshotSummaryDto> snapshots) {
        List<WorldSnapshotSummaryDto> sorted = new ArrayList<>(snapshots);
        sorted.sort(Comparator.comparing(WorldSnapshotSummaryDto::createdAt).reversed());
        return sorted;
    }

    static final class LoadedState {
        private final WorldDetailsDto details;
        private final List<WorldSnapshotSummaryDto> snapshots;
        private final link.sharedworld.api.SharedWorldModels.StorageUsageSummaryDto storageUsage;

        public LoadedState(WorldDetailsDto details, List<WorldSnapshotSummaryDto> snapshots, link.sharedworld.api.SharedWorldModels.StorageUsageSummaryDto storageUsage) {
            this.details = details;
            this.snapshots = snapshots;
            this.storageUsage = storageUsage;
        }

        public WorldDetailsDto details() {
            return this.details;
        }

        public List<WorldSnapshotSummaryDto> snapshots() {
            return this.snapshots;
        }

        public link.sharedworld.api.SharedWorldModels.StorageUsageSummaryDto storageUsage() {
            return this.storageUsage;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            LoadedState other = (LoadedState) o;
            return java.util.Objects.equals(this.details, other.details) && java.util.Objects.equals(this.snapshots, other.snapshots) && java.util.Objects.equals(this.storageUsage, other.storageUsage);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.details, this.snapshots, this.storageUsage);
        }

        @Override
        public String toString() {
            return "LoadedState[" + "details=" + this.details + ", " + "snapshots=" + this.snapshots + ", " + "storageUsage=" + this.storageUsage + "]";
        }

    
    }

    static final class SaveDetailsRequest {
        private final String worldId;
        private final String name;
        private final String motd;
        private final SelectedIcon selectedIcon;
        private final boolean clearCustomIcon;

        public SaveDetailsRequest(String worldId, String name, String motd, SelectedIcon selectedIcon, boolean clearCustomIcon) {
            this.worldId = worldId;
            this.name = name;
            this.motd = motd;
            this.selectedIcon = selectedIcon;
            this.clearCustomIcon = clearCustomIcon;
        }

        public String worldId() {
            return this.worldId;
        }

        public String name() {
            return this.name;
        }

        public String motd() {
            return this.motd;
        }

        public SelectedIcon selectedIcon() {
            return this.selectedIcon;
        }

        public boolean clearCustomIcon() {
            return this.clearCustomIcon;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            SaveDetailsRequest other = (SaveDetailsRequest) o;
            return java.util.Objects.equals(this.worldId, other.worldId) && java.util.Objects.equals(this.name, other.name) && java.util.Objects.equals(this.motd, other.motd) && java.util.Objects.equals(this.selectedIcon, other.selectedIcon) && this.clearCustomIcon == other.clearCustomIcon;
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.worldId, this.name, this.motd, this.selectedIcon, this.clearCustomIcon);
        }

        @Override
        public String toString() {
            return "SaveDetailsRequest[" + "worldId=" + this.worldId + ", " + "name=" + this.name + ", " + "motd=" + this.motd + ", " + "selectedIcon=" + this.selectedIcon + ", " + "clearCustomIcon=" + this.clearCustomIcon + "]";
        }

    
    }
}
