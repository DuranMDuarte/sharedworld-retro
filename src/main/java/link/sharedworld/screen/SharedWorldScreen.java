package link.sharedworld.screen;

import link.sharedworld.SharedWorldClient;
import link.sharedworld.SharedWorldClientConfigStore;
import link.sharedworld.SharedWorldText;
import link.sharedworld.api.SharedWorldApiClient;
import link.sharedworld.api.SharedWorldModels.WorldSummaryDto;
import link.sharedworld.text.Component;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/** The SharedWorld hub: the player's worlds with Play / Invite / Create / Redeem / Delete. */
public final class SharedWorldScreen extends BaseScreen {
    private static final int ROW_HEIGHT = 46;
    /** Icon fills the inside of the selection border (row height minus the 2px border). */
    private static final int ICON_SIZE = 42;
    private static final int TEXT_OFFSET = 50;
    private static final int LIST_TOP = 36;
    private static final net.minecraft.util.ResourceLocation ICON_OVERLAY = new net.minecraft.util.ResourceLocation("sharedworld", "textures/gui/server_selection.png");
    private static final int REFRESH_TICKS = 20 * 15;

    private final GuiScreen parent;
    private final List<WorldSummaryDto> worlds = new ArrayList<WorldSummaryDto>();
    private final SharedWorldStatusBanner banner = new SharedWorldStatusBanner();
    private String selectedId;
    private int scroll;
    private boolean loading;
    private int ticksSinceRefresh;
    private long seenRealtimeEvents;
    private boolean deleteArmed;
    private GuiButton playButton;
    private GuiButton inviteButton;
    private GuiButton deleteButton;
    private GuiButton editButton;
    private final java.util.Map<String, FaviconTexture> iconTextures = new java.util.HashMap<String, FaviconTexture>();
    private final java.util.Map<String, Long> iconKeys = new java.util.HashMap<String, Long>();
    /** Last logged icon source per world, so the log shows the state once instead of every tick. */
    private final java.util.Map<String, String> loggedIconStates = new java.util.HashMap<String, String>();
    /** When the last list request started; used to reload when the screen is shown again. */
    private long lastRefreshMillis;
    private final link.sharedworld.sync.ManagedWorldStore worldStore = new link.sharedworld.sync.ManagedWorldStore();

    public SharedWorldScreen(GuiScreen parent) {
        this.parent = parent;
        this.worlds.addAll(SharedWorldClient.listState().cachedWorlds());
        this.selectedId = SharedWorldClient.listState().selectedWorldId();
        SharedWorldClient.ensureRealtimeStarted();
        this.seenRealtimeEvents = SharedWorldClient.realtimeEvents().eventCount();
        this.refreshWorlds();
    }

    public void showTransientWarning(String message) {
        this.banner.set(SharedWorldStatusBanner.Kind.INFO, Component.literal(message));
    }

    /** A child screen finished an operation: select the affected world and refresh. */
    public void onChildOperationFinished(String selectWorldId) {
        if (selectWorldId != null) {
            this.selectedId = selectWorldId;
            SharedWorldClient.listState().rememberSelectedWorld(selectWorldId);
        }
        this.refreshWorlds();
    }

    private WorldSummaryDto selected() {
        for (WorldSummaryDto world : this.worlds) {
            if (world.id().equals(this.selectedId)) {
                return world;
            }
        }
        return null;
    }

    private boolean isOwner(WorldSummaryDto world) {
        return world != null && world.ownerUuid() != null
                && link.sharedworld.CanonicalPlayerIdentity.sameUuid(world.ownerUuid(), SharedWorldApiClient.currentWorldPlayerUuidWithHyphens());
    }

    @Override
    protected void build() {
        // Same layout as the original mod: two rows of four 74px buttons at the bottom, and
        // Settings / Vanilla Servers in the top corners.
        int left = this.width / 2 - 154;
        int y1 = this.height - 52;
        int y2 = this.height - 28;
        this.addButton(8, 8, 80, SharedWorldText.string("screen.sharedworld.settings"), new Runnable() {
            @Override
            public void run() {
                clearIcons();
                goTo(new SharedWorldOptionsScreen(SharedWorldScreen.this));
            }
        });
        this.addButton(this.width - 116, 8, 108, SharedWorldText.string("screen.sharedworld.vanilla"), new Runnable() {
            @Override
            public void run() {
                openVanilla();
            }
        });
        this.playButton = this.addButton(left, y1, 74, SharedWorldText.string("screen.sharedworld.join"), new Runnable() {
            @Override
            public void run() {
                WorldSummaryDto world = selected();
                if (world != null) {
                    SharedWorldClient.sessionCoordinator().beginJoin(SharedWorldScreen.this, world);
                }
            }
        });
        this.inviteButton = this.addButton(left + 78, y1, 74, SharedWorldText.string("screen.sharedworld.invite"), new Runnable() {
            @Override
            public void run() {
                WorldSummaryDto world = selected();
                if (world != null) {
                    goTo(new SharedWorldInviteScreen(SharedWorldScreen.this, world));
                }
            }
        });
        this.addButton(left + 156, y1, 74, SharedWorldText.string("screen.sharedworld.redeem"), new Runnable() {
            @Override
            public void run() {
                goTo(new RedeemInviteScreen(SharedWorldScreen.this));
            }
        });
        this.addButton(left + 234, y1, 74, SharedWorldText.string("screen.sharedworld.create"), new Runnable() {
            @Override
            public void run() {
                goTo(new CreateSharedWorldScreen(SharedWorldScreen.this));
            }
        });
        this.editButton = this.addButton(left, y2, 74, SharedWorldText.string("screen.sharedworld.edit"), new Runnable() {
            @Override
            public void run() {
                WorldSummaryDto world = selected();
                if (world != null) {
                    clearIcons();
                    goTo(new EditSharedWorldScreen(SharedWorldScreen.this, SharedWorldScreen.this, world));
                }
            }
        });
        this.deleteButton = this.addButton(left + 78, y2, 74, SharedWorldText.string("screen.sharedworld.delete"), new Runnable() {
            @Override
            public void run() {
                deleteSelected();
            }
        });
        this.addButton(left + 156, y2, 74, SharedWorldText.string("screen.sharedworld.refresh"), new Runnable() {
            @Override
            public void run() {
                refreshWorlds();
            }
        });
        this.addButton(left + 234, y2, 74, SharedWorldText.string("screen.sharedworld.back"), new Runnable() {
            @Override
            public void run() {
                goBack();
            }
        });
        this.updateButtons();
        // Coming back from Edit, Create, Settings, etc. re-runs build() on this same instance:
        // reload the list so it is always fresh when the menu is shown (the short guard keeps a
        // window resize from triggering extra requests).
        if (System.currentTimeMillis() - this.lastRefreshMillis > 2000L) {
            this.refreshWorlds();
        }
    }

    /** The vanilla multiplayer screen this hub was opened from. */
    private void openVanilla() {
        clearIcons();
        SharedWorldClientConfigStore.shared().rememberVanilla();
        goTo(this.parent instanceof net.minecraft.client.gui.GuiMultiplayer
                ? this.parent
                : new net.minecraft.client.gui.GuiMultiplayer(new net.minecraft.client.gui.GuiMainMenu()));
    }

    /** Back leaves the multiplayer area (to where the vanilla multiplayer screen came from). */
    private void goBack() {
        clearIcons();
        GuiScreen target = this.parent;
        if (target instanceof net.minecraft.client.gui.GuiMultiplayer) {
            GuiScreen grandParent = null;
            for (String name : new String[] {"parentScreen", "field_146798_g"}) {
                try {
                    java.lang.reflect.Field field = net.minecraft.client.gui.GuiMultiplayer.class.getDeclaredField(name);
                    field.setAccessible(true);
                    grandParent = (GuiScreen) field.get(target);
                    break;
                } catch (ReflectiveOperationException ignored) {
                    // try the next mapping
                }
            }
            target = grandParent != null ? grandParent : new net.minecraft.client.gui.GuiMainMenu();
        }
        goTo(target);
    }

    private void updateButtons() {
        WorldSummaryDto world = this.selected();
        if (this.playButton == null) {
            return;
        }
        this.playButton.enabled = world != null;
        this.inviteButton.enabled = world != null;
        this.editButton.enabled = world != null;
        this.deleteButton.enabled = world != null;
        this.deleteButton.displayString = SharedWorldText.string(this.deleteArmed
                ? "screen.sharedworld.ret_sure"
                : this.isOwner(world) || world == null ? "screen.sharedworld.delete" : "screen.sharedworld.ret_remove");
    }

    private void deleteSelected() {
        final WorldSummaryDto world = this.selected();
        if (world == null) {
            return;
        }
        final boolean owner = this.isOwner(world);
        if (!this.deleteArmed) {
            this.deleteArmed = true;
            this.updateButtons();
            return;
        }
        this.deleteArmed = false;
        this.updateButtons();
        Async.run(new Supplier<Boolean>() {
            @Override
            public Boolean get() {
                try {
                    if (owner) {
                        // Owner: remove the backups first, then the world (as the original does).
                        WorldDeleteRounds.deleteBackupsThenWorld(SharedWorldClient.apiClient(), world.id(), new WorldDeleteRounds.Progress() {
                            @Override
                            public void onBackupDeleted(int done, int total) {
                            }
                        });
                    } else {
                        // Member: the backend treats DELETE /worlds/{id} as leaving the world.
                        SharedWorldClient.apiClient().deleteWorld(world.id());
                    }
                    return Boolean.TRUE;
                } catch (Exception exception) {
                    throw new RuntimeException(exception);
                }
            }
        }, new BiConsumer<Boolean, Throwable>() {
            @Override
            public void accept(Boolean ok, Throwable error) {
                if (error != null) {
                    banner.set(SharedWorldStatusBanner.Kind.ERROR, Component.literal(
                            SharedWorldText.errorMessageOrDefault(SharedWorldApiClient.friendlyErrorMessage(error))));
                } else {
                    selectedId = null;
                    refreshWorlds();
                }
            }
        });
    }

    private void refreshWorlds() {
        if (this.loading) {
            return;
        }
        this.loading = true;
        this.ticksSinceRefresh = 0;
        this.lastRefreshMillis = System.currentTimeMillis();
        Async.run(new Supplier<List<WorldSummaryDto>>() {
            @Override
            public List<WorldSummaryDto> get() {
                try {
                    return SharedWorldClient.apiClient().listWorlds();
                } catch (Exception exception) {
                    throw new RuntimeException(exception);
                }
            }
        }, new BiConsumer<List<WorldSummaryDto>, Throwable>() {
            @Override
            public void accept(List<WorldSummaryDto> result, Throwable error) {
                loading = false;
                if (error != null) {
                    SharedWorldClient.LOGGER.warn("Failed to refresh Shared Worlds list", error);
                    banner.set(SharedWorldStatusBanner.Kind.ERROR, Component.literal(
                            SharedWorldText.errorMessageOrDefault(SharedWorldApiClient.friendlyErrorMessage(error))));
                    return;
                }
                banner.clear();
                List<WorldSummaryDto> visible = new java.util.ArrayList<WorldSummaryDto>();
                for (WorldSummaryDto candidate : result) {
                    visible.add(candidate);
                }
                List<WorldSummaryDto> ordered = SharedWorldClient.listState().orderFreshWorlds(visible);
                // Signed icon URLs expire and the persisted list keeps the URL from the
                // previous session. Kick icon downloads from the fresh response before the
                // cached rows (whose stale URL is ignored by the list comparison) are reused.
                for (WorldSummaryDto world : ordered) {
                    SharedWorldClient.customIconStore().resolveCachedIcon(world);
                }
                worlds.clear();
                worlds.addAll(SharedWorldClient.listState().applyFreshWorlds(ordered));
                if (selectedId == null && !worlds.isEmpty()) {
                    selectedId = worlds.get(0).id();
                }
                updateButtons();
            }
        });
    }

    private void clearIcons() {
        for (FaviconTexture texture : this.iconTextures.values()) {
            texture.clear();
        }
        this.iconTextures.clear();
        this.iconKeys.clear();
    }

    @Override
    public void onGuiClosed() {
        this.clearIcons();
        super.onGuiClosed();
    }

    /** Uploads (or clears) each row's icon when its file changed; cheap enough to run twice a second. */
    private void refreshIcons() {
        for (WorldSummaryDto world : this.worlds) {
            java.nio.file.Path customPath = SharedWorldClient.customIconStore().resolveCachedIcon(world);
            java.nio.file.Path fallback = this.worldStore.workingCopy(world.id()).resolve("icon.png");
            java.nio.file.Path path = customPath != null ? customPath : fallback;
            this.logIconStateOnce(world, customPath, fallback);
            java.io.File file = path.toFile();
            long key = file.isFile() ? file.length() * 31L + file.lastModified() : -1L;
            Long known = this.iconKeys.get(world.id());
            if (known != null && known.longValue() == key) {
                continue;
            }
            this.iconKeys.put(world.id(), Long.valueOf(key));
            FaviconTexture texture = this.iconTextures.get(world.id());
            if (texture == null) {
                texture = new FaviconTexture();
                this.iconTextures.put(world.id(), texture);
            }
            SharedWorldClient.customIconStore().uploadPreview(texture, key < 0 ? null : path);
        }
    }

    /** One INFO line per icon source change: answers "is there an icon and where is it coming from?". */
    private void logIconStateOnce(WorldSummaryDto world, java.nio.file.Path customPath, java.nio.file.Path fallback) {
        String state = (world.customIconStorageKey() == null
                        ? "no custom icon"
                        : "custom icon " + world.customIconStorageKey()
                                + (world.customIconDownload() == null ? " (no download URL)" : " (URL present)"))
                + (customPath != null ? " [cached]" : " [not cached]")
                + (java.nio.file.Files.isRegularFile(fallback)
                        ? " [working copy has icon.png]"
                        : " [no working copy icon.png]");
        String previous = this.loggedIconStates.put(world.id(), state);
        if (!state.equals(previous)) {
            SharedWorldClient.LOGGER.info("SharedWorld Retro icon for {}: {}", world.id(), state);
        }
    }

    @Override
    public void updateScreen() {
        if (this.ticksSinceRefresh % 10 == 0) {
            this.refreshIcons();
        }
        this.ticksSinceRefresh++;
        long events = SharedWorldClient.realtimeEvents().eventCount();
        if (events != this.seenRealtimeEvents || this.ticksSinceRefresh >= REFRESH_TICKS) {
            this.seenRealtimeEvents = events;
            this.refreshWorlds();
        }
    }

    private int visibleRows() {
        return Math.max(1, (this.height - 70 - LIST_TOP) / ROW_HEIGHT);
    }

    @Override
    protected boolean onKey(char typedChar, int keyCode) {
        int index = -1;
        for (int i = 0; i < this.worlds.size(); i++) {
            if (this.worlds.get(i).id().equals(this.selectedId)) {
                index = i;
            }
        }
        if (keyCode == 200 && index > 0) { // up
            this.select(this.worlds.get(index - 1));
            return true;
        }
        if (keyCode == 208 && index < this.worlds.size() - 1) { // down
            this.select(this.worlds.get(index + 1));
            return true;
        }
        if ((keyCode == 28 || keyCode == 156) && this.playButton != null && this.playButton.enabled) {
            SharedWorldClient.sessionCoordinator().beginJoin(this, this.selected());
            return true;
        }
        return false;
    }

    private void select(WorldSummaryDto world) {
        this.selectedId = world.id();
        this.deleteArmed = false;
        SharedWorldClient.listState().rememberSelectedWorld(world.id());
        int index = this.worlds.indexOf(world);
        if (index < this.scroll) {
            this.scroll = index;
        } else if (index >= this.scroll + this.visibleRows()) {
            this.scroll = index - this.visibleRows() + 1;
        }
        this.updateButtons();
    }

    @Override
    public void handleMouseInput() {
        super.handleMouseInput();
        int wheel = org.lwjgl.input.Mouse.getEventDWheel();
        if (wheel != 0) {
            int max = Math.max(0, this.worlds.size() - this.visibleRows());
            this.scroll = Math.max(0, Math.min(max, this.scroll + (wheel > 0 ? -1 : 1)));
        }
    }

    @Override
    protected void onClick(int mouseX, int mouseY, int mouseButton) {
        int left = this.width / 2 - 150;
        if (mouseX < left || mouseX > left + 300 || mouseY < LIST_TOP) {
            return;
        }
        int visibleRow = (mouseY - LIST_TOP) / ROW_HEIGHT;
        int row = visibleRow + this.scroll;
        if (row < 0 || row >= this.worlds.size() || visibleRow >= this.visibleRows()) {
            return;
        }
        WorldSummaryDto world = this.worlds.get(row);
        // Arrow overlay on the icon (same layout as the vanilla server list, scaled to the icon).
        int relX = mouseX - (left + 1);
        int relY = mouseY - (LIST_TOP + visibleRow * ROW_HEIGHT + 1);
        int half = ICON_SIZE / 2;
        if (relX >= 0 && relX <= ICON_SIZE && relY >= 0 && relY <= ICON_SIZE) {
            if (relX < ICON_SIZE && relX > half) {
                this.select(world);
                SharedWorldClient.sessionCoordinator().beginJoin(this, world);
                return;
            }
            if (relX < half && relY < half && row > 0) {
                this.moveWorld(world, -1);
                return;
            }
            if (relX < half && relY > half && row < this.worlds.size() - 1) {
                this.moveWorld(world, 1);
                return;
            }
        }
        this.select(world);
    }

    private void moveWorld(WorldSummaryDto world, int offset) {
        List<WorldSummaryDto> reordered = SharedWorldClient.listState().moveWorld(world.id(), offset);
        this.worlds.clear();
        this.worlds.addAll(reordered);
        this.select(world);
    }

    @Override
    protected void onEscape() {
        this.goBack();
    }

    @Override
    protected void drawContent(int mouseX, int mouseY, float partialTicks) {
        int cx = this.width / 2;
        this.drawTitle(SharedWorldText.string("screen.sharedworld.title"), 14);
        int left = cx - 150;
        int rows = this.visibleRows();
        if (this.worlds.isEmpty()) {
            this.drawTitle(SharedWorldText.string(this.loading ? "screen.sharedworld.loading" : "screen.sharedworld.empty"), LIST_TOP + 20);
        }
        for (int i = 0; i < rows && i + this.scroll < this.worlds.size(); i++) {
            WorldSummaryDto world = this.worlds.get(i + this.scroll);
            int top = LIST_TOP + i * ROW_HEIGHT;
            boolean isSelected = world.id().equals(this.selectedId);
            boolean hovered = mouseX >= left && mouseX <= left + 300 && mouseY >= top && mouseY < top + ROW_HEIGHT - 2;
            if (isSelected || hovered) {
                drawRect(left, top, left + 300, top + ROW_HEIGHT - 2, 0xFFFFFFFF);
                drawRect(left + 1, top + 1, left + 299, top + ROW_HEIGHT - 3, 0xFF000000);
            }
            IconRenderer.draw(this.iconTextures.get(world.id()), left + 1, top + 1, ICON_SIZE);
            if (hovered) {
                this.drawIconArrows(left + 1, top + 1, mouseX, mouseY, i + this.scroll);
            }
            this.drawString(this.fontRendererObj, SharedWorldText.truncate(this.fontRendererObj, SharedWorldText.displayWorldName(world), 244), left + TEXT_OFFSET, top + 4, 0xFFFFFF);
            String status = world.activeHostPlayerName() != null
                    ? SharedWorldText.string("screen.sharedworld.status_hosted_by", world.activeHostPlayerName()) + " (" + world.onlinePlayerCount() + ")"
                    : SharedWorldText.string("screen.sharedworld.row_offline") + " | " + lastHosted(world);
            this.drawString(this.fontRendererObj, SharedWorldText.truncate(this.fontRendererObj, SharedWorldText.displayMotd(world, isOwner(world)), 244), left + TEXT_OFFSET, top + 16, 0xB0B0B0);
            this.drawString(this.fontRendererObj, SharedWorldText.truncate(this.fontRendererObj, status, 244), left + TEXT_OFFSET, top + 29, 0x909090);
        }
        if (this.worlds.size() > rows) {
            int trackTop = LIST_TOP;
            int trackHeight = rows * ROW_HEIGHT - 2;
            int trackX = left + 304;
            drawRect(trackX, trackTop, trackX + 4, trackTop + trackHeight, 0xFF202020);
            int thumbHeight = Math.max(12, trackHeight * rows / this.worlds.size());
            int maxScroll = this.worlds.size() - rows;
            int thumbTop = trackTop + (trackHeight - thumbHeight) * Math.min(this.scroll, maxScroll) / maxScroll;
            drawRect(trackX, thumbTop, trackX + 4, thumbTop + thumbHeight, 0xFFA0A0A0);
        }
        if (!this.banner.isEmpty()) {
            this.drawTitle(this.banner.text(), this.height - 64, this.banner.color());
        }
    }

    /** Vanilla server-list overlay on the icon: join arrow (right) and move up / down (left). */
    private void drawIconArrows(int x, int y, int mouseX, int mouseY, int index) {
        drawRect(x, y, x + ICON_SIZE, y + ICON_SIZE, 0xA0909090);
        net.minecraft.client.Minecraft.getMinecraft().getTextureManager().bindTexture(ICON_OVERLAY);
        org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_BLEND);
        org.lwjgl.opengl.GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        int relX = mouseX - x;
        int relY = mouseY - y;
        int half = ICON_SIZE / 2;
        boolean inside = relX >= 0 && relX <= ICON_SIZE && relY >= 0 && relY <= ICON_SIZE;
        net.minecraft.client.gui.Gui.func_152125_a(x, y,
                0.0F, inside && relX < ICON_SIZE && relX > half ? 32.0F : 0.0F, 32, 32, ICON_SIZE, ICON_SIZE, 256.0F, 256.0F);
        if (index > 0) {
            net.minecraft.client.gui.Gui.func_152125_a(x, y,
                    96.0F, inside && relX < half && relY < half ? 32.0F : 0.0F, 32, 32, ICON_SIZE, ICON_SIZE, 256.0F, 256.0F);
        }
        if (index < this.worlds.size() - 1) {
            net.minecraft.client.gui.Gui.func_152125_a(x, y,
                    64.0F, inside && relX < half && relY > half ? 32.0F : 0.0F, 32, 32, ICON_SIZE, ICON_SIZE, 256.0F, 256.0F);
        }
        org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_BLEND);
    }

    private static String lastHosted(WorldSummaryDto world) {
        String ago = EditScreenFormats.formatAgo(world.lastSnapshotAt());
        return ago == null
                ? SharedWorldText.string("screen.sharedworld.ret_never_hosted")
                : SharedWorldText.string("screen.sharedworld.ret_last_hosted", ago);
    }

    private void drawTitle(String text, int y, int color) {
        this.drawCenteredString(this.fontRendererObj, text, this.width / 2, y, color);
    }
}
