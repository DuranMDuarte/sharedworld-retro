package link.sharedworld;

import link.sharedworld.command.SharedWorldCommands;
import link.sharedworld.versioned.HostPermissionsCompat;
import link.sharedworld.versioned.ServerSettingsCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiDisconnected;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.storage.WorldInfo;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.event.CommandEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.relauncher.Side;

import java.lang.reflect.Field;

/** Forge bus handlers that replace the original mod's Fabric callbacks and Mixins. */
public final class SharedWorldForgeEvents {
    private static final int HUB_BUTTON_ID = 91000;

    private NetHandlerPlayClient lastHandler;

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            FreezeWatchdog.disarm();
            SharedWorldClient.onEndClientTick(Minecraft.getMinecraft());
        }
    }

    @SubscribeEvent
    public void onConnected(FMLNetworkEvent.ClientConnectedToServerEvent event) {
        final Minecraft minecraft = Minecraft.getMinecraft();
        minecraft.addScheduledTask(new Runnable() {
            @Override
            public void run() {
                lastHandler = minecraft.getConnection();
                if (lastHandler != null) {
                    SharedWorldClient.onPlayJoin(lastHandler, minecraft);
                }
            }
        });
    }

    /**
     * Replaces MinecraftDisconnectMixin: the pause menu's "Save and Quit" (button id 1) first tells
     * SharedWorld, while the integrated server still runs, so a hosted world starts its graceful release.
     */
    @SubscribeEvent
    public void onPauseMenuAction(GuiScreenEvent.ActionPerformedEvent.Pre event) {
        if (event.getGui() instanceof net.minecraft.client.gui.GuiIngameMenu && event.getButton().id == 1) {
            FreezeWatchdog.arm("Save and Quit");
            link.sharedworld.versioned.ClientCompat.startShutdownGuard(Minecraft.getMinecraft());
            link.sharedworld.versioned.ClientCompat.prepareQuit(Minecraft.getMinecraft());
            try {
                SharedWorldDisconnectHook.onDisconnect(Minecraft.getMinecraft());
            } catch (RuntimeException exception) {
                SharedWorldClient.LOGGER.warn("SharedWorld Retro disconnect hook failed", exception);
            }
        }
    }

    @SubscribeEvent
    public void onDisconnected(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        NetHandlerPlayClient handler = this.lastHandler;
        this.lastHandler = null;
        if (handler != null) {
            SharedWorldClient.onPlayDisconnectEvent(handler, Minecraft.getMinecraft());
        }
    }

    /**
     * Like the original mod: when the player last used the SharedWorld view, the main menu's
     * Multiplayer button goes straight to the Shared Worlds screen instead of the vanilla list.
     */
    @SubscribeEvent
    public void onOpenMultiplayer(GuiOpenEvent event) {
        if (event.getGui() instanceof GuiMultiplayer
                && Minecraft.getMinecraft().currentScreen instanceof GuiMainMenu
                && SharedWorldClientConfigStore.shared().shouldOpenSharedWorldByDefault()) {
            event.setGui(new link.sharedworld.screen.SharedWorldScreen(event.getGui()));
        }
    }

    private boolean tunnelConflictChecked;

    /** Warns once per launch, before the title screen, when both tunnel mods are installed. */
    @SubscribeEvent
    public void onTitleScreenOpen(GuiOpenEvent event) {
        if (this.tunnelConflictChecked || !(event.getGui() instanceof GuiMainMenu)) {
            return;
        }
        this.tunnelConflictChecked = true;
        if (SharedWorldE4mcCompatibility.bothTunnelsInstalled()) {
            event.setGui(new link.sharedworld.screen.SharedWorldErrorScreen(
                    event.getGui(),
                    link.sharedworld.text.Component.translatable("screen.sharedworld.tunnel_conflict_title"),
                    link.sharedworld.text.Component.translatable("screen.sharedworld.tunnel_conflict_detail"),
                    link.sharedworld.text.Component.translatable("screen.sharedworld.tunnel_conflict_continue")));
        }
    }

    /** Replaces DisconnectedScreenMixin: reroute a guest's unexpected disconnect into SharedWorld recovery. */
    @SubscribeEvent
    public void onGuiOpen(GuiOpenEvent event) {
        if (!(event.getGui() instanceof GuiDisconnected) || !SharedWorldClient.playSessionTracker().hasPendingRecovery()) {
            return;
        }
        GuiDisconnected disconnected = (GuiDisconnected) event.getGui();
        if (SharedWorldDisconnectReasonPolicy.isDeliberateRemoval(disconnectKey(disconnected))) {
            SharedWorldClient.abandonGuestRecoveryAfterDeliberateRemoval();
            return;
        }
        GuiScreen parent = (GuiScreen) readField(disconnected, "parentScreen", "field_146307_h");
        GuiScreen fallback = parent == null ? new GuiMultiplayer(new GuiMainMenu()) : parent;
        if (SharedWorldClient.sessionCoordinator().openRecoveryScreenIfPresent(fallback)) {
            event.setCanceled(true);
        }
    }

    private static String disconnectKey(GuiDisconnected screen) {
        Object message = readField(screen, "message", "field_146304_f");
        if (message instanceof TextComponentTranslation) {
            return ((TextComponentTranslation) message).getKey();
        }
        Object reason = readField(screen, "reason", "field_146306_a");
        return reason instanceof String ? (String) reason : null;
    }

    private static Object readField(Object target, String... names) {
        for (String name : names) {
            try {
                Field field = GuiDisconnected.class.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(target);
            } catch (ReflectiveOperationException ignored) {
                // try the next mapping
            }
        }
        return null;
    }

    /** SharedWorld hub entry: a button on the multiplayer screen. */
    @SubscribeEvent
    public void onMultiplayerInit(GuiScreenEvent.InitGuiEvent.Post event) {
        if (event.getGui() instanceof GuiMultiplayer) {
            event.getButtonList().add(new GuiButton(HUB_BUTTON_ID, event.getGui().width - 106, 8, 98, 20, SharedWorldText.string("screen.sharedworld.open_button")));
        }
    }

    @SubscribeEvent
    public void onMultiplayerAction(GuiScreenEvent.ActionPerformedEvent.Post event) {
        if (event.getGui() instanceof GuiMultiplayer && event.getButton().id == HUB_BUTTON_ID) {
            SharedWorldClient.openMainScreen(event.getGui());
        }
    }

    /** Replaces the vanilla /ban and /whitelist intercept Mixins. */
    @SubscribeEvent
    public void onCommand(CommandEvent event) {
        MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
        if (server != null && SharedWorldCommands.interceptVanillaCommand(
                server, event.getSender(), event.getCommand().getName(), event.getParameters())) {
            event.setCanceled(true);
        }
    }

    /** A joining operator/owner must be opped before their first command. */
    @SubscribeEvent
    public void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        final MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
        if (server != null && SharedWorldDevSessionBridge.isHostingSharedWorld()) {
            server.addScheduledTask(new Runnable() {
                @Override
                public void run() {
                    HostPermissionsCompat.sync(server);
                }
            });
        }
    }

    /** The hosted owner's "weather cycle" setting has no gamerule in 1.12.2: freeze the timers instead. */
    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.side != Side.SERVER || event.phase != TickEvent.Phase.END
                || ServerSettingsCompat.weatherCycleEnabled() || !SharedWorldDevSessionBridge.isHostingSharedWorld()
                || event.world.provider.getDimension() != 0) {
            return;
        }
        WorldInfo info = event.world.getWorldInfo();
        info.setRainTime(1_000_000);
        info.setThunderTime(1_000_000);
        info.setCleanWeatherTime(1_000_000);
    }
}
