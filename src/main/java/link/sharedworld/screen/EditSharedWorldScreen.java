package link.sharedworld.screen;

import link.sharedworld.SharedWorldClient;
import link.sharedworld.SharedWorldCustomIconStore.SelectedIcon;
import link.sharedworld.SharedWorldText;
import link.sharedworld.api.SharedWorldApiClient;
import link.sharedworld.api.SharedWorldModels.StorageUsageSummaryDto;
import link.sharedworld.api.SharedWorldModels.WorldDetailsDto;
import link.sharedworld.api.SharedWorldModels.WorldMembershipDto;
import link.sharedworld.api.SharedWorldModels.WorldSettingsDto;
import link.sharedworld.api.SharedWorldModels.WorldSnapshotSummaryDto;
import link.sharedworld.api.SharedWorldModels.WorldSummaryDto;
import link.sharedworld.host.SharedWorldGameRule;
import link.sharedworld.text.Component;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Edit a shared world: General (name, message, icon), Settings (difficulty, game mode, gamerules,
 * backups kept), Members, Backups and Storage. Owner-only changes are disabled for other members.
 */
public final class EditSharedWorldScreen extends BaseScreen {
    private static final int TAB_GENERAL = 0;
    private static final int TAB_SETTINGS = 1;
    private static final int TAB_MEMBERS = 2;
    private static final int TAB_BACKUPS = 3;
    private static final int TAB_STORAGE = 4;
    private static final String[] TAB_KEYS = {
            "screen.sharedworld.ret_tab_general", "screen.sharedworld.ret_tab_settings", "screen.sharedworld.ret_tab_members",
            "screen.sharedworld.ret_tab_backups", "screen.sharedworld.ret_tab_storage"};
    private static final Integer[] MAX_BACKUPS_STEPS = {null, 100, 50, 25, 10, 5, 3, 1};
    private static final String[] DIFFICULTIES = {"peaceful", "easy", "normal", "hard"};
    private static final String[] GAME_MODES = {"survival", "creative", "adventure"};
    private static final int LIST_TOP = 58;
    private static final int ROW = 18;

    private final GuiScreen parent;
    private final SharedWorldScreen hub;
    private final WorldSummaryDto summary;
    private final EditSharedWorldDataController data;
    private final FaviconTexture iconTexture = new FaviconTexture();
    private final SharedWorldStatusBanner banner = new SharedWorldStatusBanner();

    private int tab;
    private boolean loading = true;
    private boolean busy;
    private WorldDetailsDto details;
    private List<WorldSnapshotSummaryDto> snapshots = new ArrayList<WorldSnapshotSummaryDto>();
    private StorageUsageSummaryDto usage;

    // General
    private String nameValue = "";
    private String motdValue = "";
    private SelectedIcon selectedIcon;
    private boolean clearIcon;
    private GuiTextField nameField;
    private GuiTextField motdField;
    private long lastIconKey = Long.MIN_VALUE;

    // Settings
    private String difficulty = "normal";
    private String gameMode = "survival";
    private Integer maxBackups;
    private final EnumMap<SharedWorldGameRule, Boolean> rules = new EnumMap<SharedWorldGameRule, Boolean>(SharedWorldGameRule.class);
    private boolean settingsDirty;

    // Lists
    private int selected = -1;
    private int scroll;
    private String armed;
    private GuiButton primary;
    private GuiButton secondary;

    public EditSharedWorldScreen(GuiScreen parent, SharedWorldScreen hub, WorldSummaryDto summary) {
        this.parent = parent;
        this.hub = hub;
        this.summary = summary;
        this.rules.put(SharedWorldGameRule.KEEP_INVENTORY, Boolean.FALSE);
        this.rules.put(SharedWorldGameRule.MOB_GRIEFING, Boolean.TRUE);
        this.rules.put(SharedWorldGameRule.DAYLIGHT_CYCLE, Boolean.TRUE);
        this.rules.put(SharedWorldGameRule.WEATHER_CYCLE, Boolean.TRUE);
        this.rules.put(SharedWorldGameRule.PVP, Boolean.TRUE);
        this.nameValue = summary.name() == null ? "" : summary.name();
        this.data = new EditSharedWorldDataController(SharedWorldClient.apiClient(), SharedWorldClient.customIconStore(),
                SharedWorldClient.ioExecutor(), new Consumer<Runnable>() {
            @Override
            public void accept(Runnable task) {
                Minecraft.getMinecraft().addScheduledTask(task);
            }
        });
        this.reload();
    }

    private boolean isOwner() {
        return this.details != null && this.details.ownerUuid() != null
                && link.sharedworld.CanonicalPlayerIdentity.sameUuid(this.details.ownerUuid(), SharedWorldApiClient.currentWorldPlayerUuidWithHyphens());
    }

    private void reload() {
        this.loading = true;
        this.data.reload(this.summary.id(), new Consumer<EditSharedWorldDataController.LoadedState>() {
            @Override
            public void accept(EditSharedWorldDataController.LoadedState state) {
                loading = false;
                applyLoaded(state.details(), state.snapshots(), state.storageUsage(), true);
            }
        }, new Consumer<Throwable>() {
            @Override
            public void accept(Throwable error) {
                loading = false;
                showError(error);
            }
        });
    }

    private void applyLoaded(WorldDetailsDto loaded, List<WorldSnapshotSummaryDto> loadedSnapshots, StorageUsageSummaryDto loadedUsage, boolean resetForms) {
        this.details = loaded;
        this.snapshots = EditSharedWorldDataController.sortedSnapshots(loadedSnapshots);
        this.usage = loadedUsage;
        if (resetForms) {
            this.nameValue = loaded.name() == null ? "" : loaded.name();
            this.motdValue = SharedWorldMetadataFormat.encodeMotdInput(loaded.motd());
            this.selectedIcon = null;
            this.clearIcon = false;
            this.lastIconKey = Long.MIN_VALUE;
            WorldSettingsDto saved = loaded.settings();
            if (saved != null) {
                if (saved.difficulty() != null) {
                    this.difficulty = saved.difficulty();
                }
                if (saved.defaultGameMode() != null) {
                    this.gameMode = saved.defaultGameMode();
                }
                this.maxBackups = saved.maxBackups();
                if (saved.gamerules() != null) {
                    for (Map.Entry<String, Boolean> entry : saved.gamerules().entrySet()) {
                        SharedWorldGameRule rule = SharedWorldGameRule.byId(entry.getKey());
                        if (rule != null && entry.getValue() != null) {
                            this.rules.put(rule, entry.getValue());
                        }
                    }
                }
            }
            this.settingsDirty = false;
        }
        this.selected = -1;
        this.armed = null;
        this.initGui();
    }

    private void showError(Throwable error) {
        this.busy = false;
        this.banner.set(SharedWorldStatusBanner.Kind.ERROR, Component.literal(
                SharedWorldText.errorMessageOrDefault(SharedWorldApiClient.friendlyErrorMessage(error))));
    }

    private void info(String key, Object... args) {
        this.banner.set(SharedWorldStatusBanner.Kind.INFO, Component.literal(SharedWorldText.string(key, args)));
    }

    private void capture() {
        if (this.nameField != null) {
            this.nameValue = this.nameField.getText();
        }
        if (this.motdField != null) {
            this.motdValue = this.motdField.getText();
        }
    }

    private void switchTab(int next) {
        this.capture();
        this.tab = next;
        this.selected = -1;
        this.scroll = 0;
        this.armed = null;
        this.initGui();
    }

    @Override
    protected void build() {
        int cx = this.width / 2;
        int left = cx - 150;
        this.nameField = null;
        this.motdField = null;
        this.primary = null;
        this.secondary = null;
        int tabWidth = 58;
        for (int i = 0; i < TAB_KEYS.length; i++) {
            final int index = i;
            GuiButton button = this.addButton(cx - 150 + i * 61, 26, tabWidth, SharedWorldText.string(TAB_KEYS[i]), new Runnable() {
                @Override
                public void run() {
                    switchTab(index);
                }
            });
            button.enabled = i != this.tab;
        }
        boolean owner = this.isOwner();
        if (this.tab == TAB_GENERAL) {
            this.nameField = this.addField(left, 62, 300, 128, this.nameValue);
            this.nameField.setEnabled(owner);
            this.motdField = this.addField(left, 96, 300, 256, this.motdValue);
            this.motdField.setEnabled(owner);
            this.primary = this.addButton(left, 122, 146, SharedWorldText.string("screen.sharedworld.ret_icon_choose"), new Runnable() {
                @Override
                public void run() {
                    chooseIcon();
                }
            });
            this.secondary = this.addButton(left + 154, 122, 146, SharedWorldText.string("screen.sharedworld.ret_icon_remove"), new Runnable() {
                @Override
                public void run() {
                    selectedIcon = null;
                    clearIcon = true;
                    lastIconKey = Long.MIN_VALUE;
                }
            });
            this.primary.enabled = owner && !this.busy;
            this.secondary.enabled = owner && !this.busy;
            final boolean e4allPresent = link.sharedworld.integration.E4allBridge.isAvailable();
            GuiButton offlineButton = this.addButton(left, 146, 300, e4allPresent
                    ? SharedWorldText.string(link.sharedworld.integration.E4allBridge.isOfflineMode()
                            ? "screen.sharedworld.ret_e4all_offline_on" : "screen.sharedworld.ret_e4all_offline_off")
                    : SharedWorldText.string("screen.sharedworld.ret_e4all_missing"), new Runnable() {
                @Override
                public void run() {
                    Boolean offline = link.sharedworld.integration.E4allBridge.toggleOfflineMode(Minecraft.getMinecraft());
                    if (offline == null) {
                        banner.set(SharedWorldStatusBanner.Kind.ERROR, Component.literal(
                                SharedWorldText.string("screen.sharedworld.ret_e4all_offline_failed")));
                    } else {
                        banner.set(SharedWorldStatusBanner.Kind.SUCCESS, Component.literal(SharedWorldText.string(
                                offline ? "screen.sharedworld.ret_e4all_offline_enabled" : "screen.sharedworld.ret_e4all_offline_disabled")));
                    }
                    initGui();
                }
            });
            offlineButton.enabled = e4allPresent;
        } else if (this.tab == TAB_SETTINGS) {
            this.addCycle(left, 60, 146, new Runnable() {
                @Override
                public void run() {
                    difficulty = next(DIFFICULTIES, difficulty);
                    settingsDirty = true;
                    initGui();
                }
            }, SharedWorldText.string("screen.sharedworld.settings_difficulty", valueLabel(this.difficulty)), owner);
            this.addCycle(left + 154, 60, 146, new Runnable() {
                @Override
                public void run() {
                    gameMode = next(GAME_MODES, gameMode);
                    settingsDirty = true;
                    initGui();
                }
            }, SharedWorldText.string("screen.sharedworld.settings_game_mode", valueLabel(this.gameMode)), owner);
            this.addCycle(left, 84, 300, new Runnable() {
                @Override
                public void run() {
                    int index = 0;
                    for (int i = 0; i < MAX_BACKUPS_STEPS.length; i++) {
                        if (Objects.equals(MAX_BACKUPS_STEPS[i], maxBackups)) {
                            index = i;
                        }
                    }
                    maxBackups = MAX_BACKUPS_STEPS[(index + 1) % MAX_BACKUPS_STEPS.length];
                    settingsDirty = true;
                    initGui();
                }
            }, SharedWorldText.string("screen.sharedworld.settings_max_backups", this.maxBackups == null
                    ? SharedWorldText.string("screen.sharedworld.settings_max_backups_auto")
                    : this.maxBackups.intValue() == 1 ? SharedWorldText.string("screen.sharedworld.settings_max_backups_none")
                    : String.valueOf(this.maxBackups)), owner);
            int index = 0;
            int ruleCount = SharedWorldGameRule.values().length;
            boolean threeColumns = 108 + ((ruleCount + 1) / 2) * 22 > this.height - 66;
            int columns = threeColumns ? 3 : 2;
            int ruleWidth = threeColumns ? 96 : 146;
            int ruleStep = threeColumns ? 102 : 154;
            for (final SharedWorldGameRule rule : SharedWorldGameRule.values()) {
                int x = left + (index % columns) * ruleStep;
                int y = 108 + (index / columns) * 22;
                boolean on = Boolean.TRUE.equals(this.rules.get(rule));
                this.addCycle(x, y, ruleWidth, new Runnable() {
                    @Override
                    public void run() {
                        rules.put(rule, !Boolean.TRUE.equals(rules.get(rule)));
                        settingsDirty = true;
                        initGui();
                    }
                }, SharedWorldText.string("screen.sharedworld.settings_rule_" + rule.id(),
                        SharedWorldText.string(on ? "screen.sharedworld.settings_value_on" : "screen.sharedworld.settings_value_off")), owner);
                index++;
            }
        } else if (this.tab == TAB_MEMBERS) {
            this.primary = this.addButton(left, this.height - 50, 146, SharedWorldText.string(
                    "remove".equals(this.armed) ? "screen.sharedworld.confirm_remove" : "screen.sharedworld.remove_member"), new Runnable() {
                @Override
                public void run() {
                    removeMember();
                }
            });
            this.secondary = this.addButton(left + 154, this.height - 50, 146, SharedWorldText.string(this.selectedMemberAllowed()
                    ? "screen.sharedworld.ret_cmd_revoke" : "screen.sharedworld.ret_cmd_allow"), new Runnable() {
                @Override
                public void run() {
                    toggleCommands();
                }
            });
            this.updateListButtons();
        } else if (this.tab == TAB_BACKUPS) {
            this.primary = this.addButton(left, this.height - 50, 146, SharedWorldText.string(
                    "restore".equals(this.armed) ? "screen.sharedworld.confirm_restore" : "screen.sharedworld.restore_backup"), new Runnable() {
                @Override
                public void run() {
                    restoreBackup();
                }
            });
            this.secondary = this.addButton(left + 154, this.height - 50, 146, SharedWorldText.string(
                    "delete".equals(this.armed) ? "screen.sharedworld.confirm_delete" : "screen.sharedworld.delete"), new Runnable() {
                @Override
                public void run() {
                    deleteBackup();
                }
            });
            this.updateListButtons();
        }
        if (this.tab == TAB_GENERAL || this.tab == TAB_SETTINGS) {
            GuiButton save = this.addButton(left, this.height - 50, 300, SharedWorldText.string("screen.sharedworld.save_changes"), new Runnable() {
                @Override
                public void run() {
                    save();
                }
            });
            save.enabled = owner && !this.busy && !this.loading;
        }
        this.addCentered(this.height - 26, SharedWorldText.string("screen.sharedworld.back"), new Runnable() {
            @Override
            public void run() {
                leave();
            }
        });
    }

    private void addCycle(int x, int y, int width, Runnable action, String label, boolean enabled) {
        GuiButton button = this.addButton(x, y, width, label, action);
        button.enabled = enabled && !this.busy;
    }

    private static String next(String[] order, String current) {
        int index = Arrays.asList(order).indexOf(current);
        return order[(index + 1) % order.length];
    }

    private static String valueLabel(String value) {
        return SharedWorldText.string("screen.sharedworld.settings_value_" + value);
    }

    private void leave() {
        this.iconTexture.clear();
        this.hub.onChildOperationFinished(this.summary.id());
        this.goTo(this.hub);
    }

    @Override
    protected void onEscape() {
        this.leave();
    }

    // ---- General -------------------------------------------------------------------------

    private void chooseIcon() {
        SharedWorldClient.customIconStore().chooseIcon(new Consumer<SelectedIcon>() {
            @Override
            public void accept(final SelectedIcon icon) {
                Minecraft.getMinecraft().addScheduledTask(new Runnable() {
                    @Override
                    public void run() {
                        selectedIcon = icon;
                        clearIcon = false;
                        lastIconKey = Long.MIN_VALUE;
                    }
                });
            }
        }, new Consumer<Exception>() {
            @Override
            public void accept(final Exception error) {
                Minecraft.getMinecraft().addScheduledTask(new Runnable() {
                    @Override
                    public void run() {
                        banner.set(SharedWorldStatusBanner.Kind.ERROR, Component.literal(
                                SharedWorldText.string("screen.sharedworld.icon_error_invalid_png")));
                    }
                });
            }
        });
    }

    private void refreshIconPreview() {
        if (this.details == null) {
            return;
        }
        Path path;
        if (this.selectedIcon != null) {
            path = this.selectedIcon.path();
        } else if (this.clearIcon) {
            path = null;
        } else {
            path = SharedWorldClient.customIconStore().resolveCachedIcon(this.details.customIconStorageKey(), this.details.customIconDownload());
        }
        long key = path == null ? -1L : path.hashCode() * 31L + path.toFile().length() + path.toFile().lastModified();
        if (key == this.lastIconKey) {
            return;
        }
        this.lastIconKey = key;
        SharedWorldClient.customIconStore().uploadPreview(this.iconTexture, path);
    }

    private void save() {
        if (!this.isOwner() || this.busy || this.details == null) {
            return;
        }
        this.capture();
        final String name = this.nameValue.trim();
        if (name.length() < 3) {
            this.banner.set(SharedWorldStatusBanner.Kind.ERROR, Component.literal(
                    SharedWorldText.string("screen.sharedworld.validation_world_name_short")));
            return;
        }
        final String motd = SharedWorldMetadataFormat.effectiveMotd(this.motdValue);
        final boolean detailsChanged = !name.equals(this.details.name())
                || !Objects.equals(motd, SharedWorldMetadataFormat.effectiveMotd(SharedWorldMetadataFormat.encodeMotdInput(this.details.motd())))
                || this.selectedIcon != null || this.clearIcon;
        final boolean settingsChanged = this.settingsDirty;
        if (!detailsChanged && !settingsChanged) {
            this.info("screen.sharedworld.edit_status_saved");
            return;
        }
        this.busy = true;
        this.info("screen.sharedworld.edit_status_saving");
        this.initGui();
        final Runnable afterAll = new Runnable() {
            @Override
            public void run() {
                busy = false;
                banner.set(SharedWorldStatusBanner.Kind.SUCCESS, Component.literal(SharedWorldText.string("screen.sharedworld.edit_status_saved")));
                reload();
            }
        };
        final Runnable saveSettings = new Runnable() {
            @Override
            public void run() {
                if (!settingsChanged) {
                    afterAll.run();
                    return;
                }
                Map<String, Boolean> gamerules = new LinkedHashMap<String, Boolean>();
                for (Map.Entry<SharedWorldGameRule, Boolean> entry : rules.entrySet()) {
                    gamerules.put(entry.getKey().id(), entry.getValue());
                }
                data.saveSettings(summary.id(), new WorldSettingsDto(difficulty, gameMode, gamerules, maxBackups),
                        new Consumer<WorldDetailsDto>() {
                            @Override
                            public void accept(WorldDetailsDto ignored) {
                                afterAll.run();
                            }
                        }, new Consumer<Throwable>() {
                            @Override
                            public void accept(Throwable error) {
                                showError(error);
                                initGui();
                            }
                        });
            }
        };
        if (!detailsChanged) {
            saveSettings.run();
            return;
        }
        this.data.saveDetails(new EditSharedWorldDataController.SaveDetailsRequest(this.summary.id(), name, motd, this.selectedIcon, this.clearIcon),
                new Consumer<WorldDetailsDto>() {
                    @Override
                    public void accept(WorldDetailsDto ignored) {
                        saveSettings.run();
                    }
                }, new Consumer<Throwable>() {
                    @Override
                    public void accept(Throwable error) {
                        showError(error);
                        initGui();
                    }
                });
    }

    // ---- Members / Backups -----------------------------------------------------------------

    private List<WorldMembershipDto> members() {
        return this.details == null ? new ArrayList<WorldMembershipDto>() : EditSharedWorldDataController.normalizedMemberships(this.details);
    }

    private WorldMembershipDto selectedMember() {
        List<WorldMembershipDto> list = this.members();
        return this.selected >= 0 && this.selected < list.size() ? list.get(this.selected) : null;
    }

    private boolean selectedMemberAllowed() {
        WorldMembershipDto member = this.selectedMember();
        return member != null && member.canUseCommands();
    }

    private boolean isSelf(WorldMembershipDto member) {
        return member != null && link.sharedworld.CanonicalPlayerIdentity.sameUuid(member.playerUuid(), SharedWorldApiClient.currentWorldPlayerUuidWithHyphens());
    }

    private void updateListButtons() {
        if (this.primary == null || this.secondary == null) {
            return;
        }
        boolean owner = this.isOwner() && !this.busy;
        if (this.tab == TAB_MEMBERS) {
            WorldMembershipDto member = this.selectedMember();
            boolean other = member != null && !this.isSelf(member) && !"owner".equalsIgnoreCase(String.valueOf(member.role()));
            this.primary.enabled = owner && other;
            // The owner can turn their own commands off too, but never remove themselves.
            this.secondary.enabled = owner && member != null;
        } else {
            boolean has = this.selected >= 0 && this.selected < this.snapshots.size();
            this.primary.enabled = owner && has;
            this.secondary.enabled = owner && has;
        }
    }

    private void removeMember() {
        final WorldMembershipDto member = this.selectedMember();
        if (member == null) {
            return;
        }
        if (!"remove".equals(this.armed)) {
            this.armed = "remove";
            this.info("screen.sharedworld.edit_status_remove_confirm");
            this.initGui();
            return;
        }
        this.armed = null;
        this.busy = true;
        this.info("screen.sharedworld.edit_status_removing_member");
        this.initGui();
        this.data.kickMember(this.summary.id(), member.playerUuid(), new Runnable() {
            @Override
            public void run() {
                busy = false;
                banner.set(SharedWorldStatusBanner.Kind.SUCCESS, Component.literal(SharedWorldText.string("screen.sharedworld.edit_status_member_removed")));
                reload();
            }
        }, new Consumer<Throwable>() {
            @Override
            public void accept(Throwable error) {
                showError(error);
                initGui();
            }
        });
    }

    private void toggleCommands() {
        final WorldMembershipDto member = this.selectedMember();
        if (member == null) {
            return;
        }
        final boolean allow = !member.canUseCommands();
        final boolean own = this.isSelf(member);
        this.busy = true;
        this.info("screen.sharedworld.edit_status_updating_permissions");
        this.initGui();
        this.data.setMemberCommandPermission(this.summary.id(), member.playerUuid(), allow, new Consumer<WorldMembershipDto>() {
            @Override
            public void accept(WorldMembershipDto ignored) {
                busy = false;
                banner.set(SharedWorldStatusBanner.Kind.SUCCESS, Component.literal(SharedWorldText.string(
                        own ? (allow ? "screen.sharedworld.edit_status_own_commands_allowed" : "screen.sharedworld.edit_status_own_commands_revoked")
                                : (allow ? "screen.sharedworld.edit_status_commands_allowed" : "screen.sharedworld.edit_status_commands_revoked"))));
                reload();
            }
        }, new Consumer<Throwable>() {
            @Override
            public void accept(Throwable error) {
                showError(error);
                initGui();
            }
        });
    }

    private void restoreBackup() {
        if (this.selected < 0 || this.selected >= this.snapshots.size()) {
            return;
        }
        if (!"restore".equals(this.armed)) {
            this.armed = "restore";
            this.info("screen.sharedworld.edit_status_restore_confirm");
            this.initGui();
            return;
        }
        final WorldSnapshotSummaryDto snapshot = this.snapshots.get(this.selected);
        this.armed = null;
        this.busy = true;
        this.info("screen.sharedworld.edit_status_restoring_backup");
        this.initGui();
        this.data.restoreSnapshot(this.summary.id(), snapshot.snapshotId(), new Runnable() {
            @Override
            public void run() {
                busy = false;
                banner.set(SharedWorldStatusBanner.Kind.SUCCESS, Component.literal(SharedWorldText.string("screen.sharedworld.edit_status_backup_restored")));
                reload();
            }
        }, new Consumer<Throwable>() {
            @Override
            public void accept(Throwable error) {
                showError(error);
                initGui();
            }
        });
    }

    private void deleteBackup() {
        if (this.selected < 0 || this.selected >= this.snapshots.size()) {
            return;
        }
        if (!"delete".equals(this.armed)) {
            this.armed = "delete";
            this.info("screen.sharedworld.edit_status_delete_confirm");
            this.initGui();
            return;
        }
        final WorldSnapshotSummaryDto snapshot = this.snapshots.get(this.selected);
        this.armed = null;
        this.busy = true;
        this.info("screen.sharedworld.edit_status_deleting_backup");
        this.initGui();
        this.data.deleteSnapshots(this.summary.id(), Arrays.asList(snapshot.snapshotId()), new Runnable() {
            @Override
            public void run() {
                busy = false;
                banner.set(SharedWorldStatusBanner.Kind.SUCCESS, Component.literal(SharedWorldText.string("screen.sharedworld.edit_status_backup_deleted")));
                reload();
            }
        }, new Consumer<Throwable>() {
            @Override
            public void accept(Throwable error) {
                showError(error);
                initGui();
            }
        });
    }

    // ---- Input / drawing ---------------------------------------------------------------------

    private int rowCount() {
        return this.tab == TAB_MEMBERS ? this.members().size() : this.snapshots.size();
    }

    private int visibleRows() {
        return Math.max(1, (this.height - 66 - LIST_TOP) / ROW);
    }

    @Override
    public void handleMouseInput() throws java.io.IOException {
        super.handleMouseInput();
        int wheel = org.lwjgl.input.Mouse.getEventDWheel();
        if (wheel != 0 && (this.tab == TAB_MEMBERS || this.tab == TAB_BACKUPS)) {
            int max = Math.max(0, this.rowCount() - this.visibleRows());
            this.scroll = Math.max(0, Math.min(max, this.scroll + (wheel > 0 ? -1 : 1)));
        }
    }

    @Override
    protected void onClick(int mouseX, int mouseY, int mouseButton) {
        if (this.tab != TAB_MEMBERS && this.tab != TAB_BACKUPS) {
            return;
        }
        int left = this.width / 2 - 150;
        if (mouseX < left || mouseX > left + 300 || mouseY < LIST_TOP) {
            return;
        }
        int row = (mouseY - LIST_TOP) / ROW;
        int index = row + this.scroll;
        if (row < this.visibleRows() && index < this.rowCount()) {
            this.selected = index;
            this.armed = null;
            this.initGui();
        }
    }

    @Override
    public void updateScreen() {
        this.tickFields();
        if (this.tab == TAB_GENERAL) {
            this.refreshIconPreview();
        }
    }

    @Override
    public void onGuiClosed() {
        this.iconTexture.clear();
        super.onGuiClosed();
    }

    @Override
    protected void drawContent(int mouseX, int mouseY, float partialTicks) {
        int cx = this.width / 2;
        int left = cx - 150;
        this.drawCenteredString(this.fontRenderer, SharedWorldText.string("screen.sharedworld.edit_title"), cx, 14, 0xFFFFFF);
        if (this.loading || this.details == null) {
            this.drawCenteredString(this.fontRenderer, SharedWorldText.string("screen.sharedworld.edit_status_loading"), cx, 62, 0xA0A0A0);
        } else if (this.tab == TAB_GENERAL) {
            this.drawString(this.fontRenderer, SharedWorldText.string("screen.sharedworld.world_name"), left, 52, 0xA0A0A0);
            this.drawString(this.fontRenderer, SharedWorldText.string("screen.sharedworld.motd"), left, 86, 0xA0A0A0);
            int previewSize = Math.min(64, this.height - 66 - 172);
            if (previewSize >= 16) {
                IconRenderer.draw(this.iconTexture, cx - previewSize / 2, 172, previewSize);
            }
        } else if (this.tab == TAB_SETTINGS) {
            if (!this.isOwner()) {
                this.drawCenteredString(this.fontRenderer, SharedWorldText.string("screen.sharedworld.settings_owner_only"), cx, 48, 0xFFAA00);
            }
        } else if (this.tab == TAB_MEMBERS) {
            this.drawMembers(left);
        } else if (this.tab == TAB_BACKUPS) {
            this.drawBackups(left);
        } else {
            this.drawStorage(cx, left);
        }
        if (!this.banner.isEmpty()) {
            this.drawCenteredString(this.fontRenderer, SharedWorldText.truncate(this.fontRenderer, this.banner.text(), this.width - 20),
                    cx, this.height - 62, this.banner.color());
        }
    }

    private void drawMembers(int left) {
        List<WorldMembershipDto> list = this.members();
        if (list.isEmpty()) {
            this.drawCenteredString(this.fontRenderer, SharedWorldText.string("screen.sharedworld.members_empty"), this.width / 2, LIST_TOP + 10, 0xA0A0A0);
        }
        for (int i = 0; i < this.visibleRows() && i + this.scroll < list.size(); i++) {
            int index = i + this.scroll;
            WorldMembershipDto member = list.get(index);
            int top = LIST_TOP + i * ROW;
            drawRect(left, top, left + 300, top + ROW - 2, index == this.selected ? 0xFF505050 : 0xFF202020);
            String name = member.playerName() == null ? member.playerUuid() : member.playerName();
            if (this.isSelf(member)) {
                name = SharedWorldText.string("screen.sharedworld.ret_owner_label", name);
            }
            this.drawString(this.fontRenderer, SharedWorldText.truncate(this.fontRenderer, name, 150), left + 4, top + 5, 0xFFFFFF);
            String role = EditScreenFormats.formatRole(member.role());
            String commands = SharedWorldText.string(member.canUseCommands()
                    ? "screen.sharedworld.members_commands_allowed" : "screen.sharedworld.members_commands_blocked");
            this.drawString(this.fontRenderer, SharedWorldText.truncate(this.fontRenderer, role + " | " + commands, 140), left + 156, top + 5, 0x909090);
        }
    }

    private void drawBackups(int left) {
        if (this.snapshots.isEmpty()) {
            this.drawCenteredString(this.fontRenderer, SharedWorldText.string("screen.sharedworld.backups_empty"), this.width / 2, LIST_TOP + 10, 0xA0A0A0);
        }
        for (int i = 0; i < this.visibleRows() && i + this.scroll < this.snapshots.size(); i++) {
            int index = i + this.scroll;
            WorldSnapshotSummaryDto snapshot = this.snapshots.get(index);
            int top = LIST_TOP + i * ROW;
            drawRect(left, top, left + 300, top + ROW - 2, index == this.selected ? 0xFF505050 : 0xFF202020);
            this.drawString(this.fontRenderer, EditScreenFormats.formatTimestamp(snapshot.createdAt()), left + 4, top + 5, 0xFFFFFF);
            String meta = SharedWorldText.string(snapshot.isLatest() ? "screen.sharedworld.snapshot_meta_latest" : "screen.sharedworld.snapshot_meta",
                    snapshot.fileCount(), EditScreenFormats.formatBytes(snapshot.totalSize()));
            this.drawString(this.fontRenderer, SharedWorldText.truncate(this.fontRenderer, meta, 170), left + 126, top + 5, 0x909090);
        }
        if (!this.isOwner()) {
            this.drawCenteredString(this.fontRenderer, SharedWorldText.string("screen.sharedworld.backups_owner_only"), this.width / 2, 48, 0xFFAA00);
        }
    }

    private void drawStorage(int cx, int left) {
        int y = 58;
        String[][] rows = {
                {"screen.sharedworld.storage_provider", EditScreenFormats.formatStorageProvider(this.details)},
                {"screen.sharedworld.storage_account", EditScreenFormats.formatStorageAccount(this.details, this.usage)},
                {"screen.sharedworld.storage_used_by_world", EditScreenFormats.formatUsedByWorld(this.usage)},
                {"screen.sharedworld.storage_quota", EditScreenFormats.formatQuota(this.usage)}};
        for (String[] row : rows) {
            this.drawString(this.fontRenderer, SharedWorldText.string(row[0]), left, y, 0xA0A0A0);
            this.drawString(this.fontRenderer, SharedWorldText.truncate(this.fontRenderer, row[1], 180), left + 118, y, 0xFFFFFF);
            y += 16;
        }
        Double fraction = EditScreenFormats.quotaFraction(this.usage);
        if (fraction != null) {
            drawRect(left, y + 6, left + 300, y + 14, 0xFF202020);
            drawRect(left, y + 6, left + (int) (300 * Math.min(1.0D, fraction)), y + 14, fraction > 0.9D ? 0xFFCC3333 : 0xFF55AA55);
        }
    }
}
