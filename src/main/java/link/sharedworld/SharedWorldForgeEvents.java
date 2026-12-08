package link.sharedworld;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.FMLNetworkEvent;
import cpw.mods.fml.relauncher.Side;
import link.sharedworld.command.SharedWorldCommands;
import link.sharedworld.versioned.ClientCompat;
import link.sharedworld.versioned.HostPermissionsCompat;
import link.sharedworld.versioned.ServerSettingsCompat;
import link.sharedworld.versioned.ServerTaskCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiDisconnected;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.storage.WorldInfo;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.event.CommandEvent;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/**
 * Forge handlers that replace the original mod's Fabric callbacks and Mixins. On 1.7.10 the Forge
 * events (GUI, chat, commands) fire on MinecraftForge.EVENT_BUS and the FML events (ticks, login,
 * network) on FMLCommonHandler.bus(); SharedWorldMod registers this class on both.
 */
public final class SharedWorldForgeEvents {
    private static final int HUB_BUTTON_ID = 91000;

    private NetHandlerPlayClient lastHandler;

    // ------------------------------------------------------------------ FML bus

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            ClientCompat.bindClientThread();
            ClientCompat.drainClientTasks();
            FreezeWatchdog.disarm();
            SharedWorldClient.onEndClientTick(Minecraft.getMinecraft());
        }
    }

    /** Runs the work other threads queued for the server thread (1.7.10 has no MinecraftServer task queue). */
    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            ServerTaskCompat.drain();
        }
    }

    @SubscribeEvent
    public void onConnected(FMLNetworkEvent.ClientConnectedToServerEvent event) {
        final Minecraft minecraft = Minecraft.getMinecraft();
        // Always deferred to the next client tick so the connection is fully attached to the client.
        ClientCompat.runLater(new Runnable() {
            @Override
            public void run() {
                lastHandler = minecraft.getNetHandler();
                if (lastHandler != null) {
                    SharedWorldClient.onPlayJoin(lastHandler, minecraft);
                }
            }
        });
    }

    @SubscribeEvent
    public void onDisconnected(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        NetHandlerPlayClient handler = this.lastHandler;
        this.lastHandler = null;
        if (handler != null) {
            SharedWorldClient.onPlayDisconnectEvent(handler, Minecraft.getMinecraft());
        }
    }

    /** A joining operator/owner must be opped before their first command. */
    @SubscribeEvent
    public void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        final MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
        if (server != null && SharedWorldDevSessionBridge.isHostingSharedWorld()) {
            ServerTaskCompat.run(server, new Runnable() {
                @Override
                public void run() {
                    HostPermissionsCompat.sync(server);
                }
            });
        }
    }

    /** The hosted owner's "weather cycle" setting has no gamerule in 1.7.10: freeze the timers instead. */
    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.side != Side.SERVER || event.phase != TickEvent.Phase.END
                || ServerSettingsCompat.weatherCycleEnabled() || !SharedWorldDevSessionBridge.isHostingSharedWorld()
                || event.world.provider.dimensionId != 0) {
            return;
        }
        WorldInfo info = event.world.getWorldInfo();
        info.setRainTime(1000000);
        info.setThunderTime(1000000);
    }

    // ------------------------------------------------------------------ Forge bus

    /** Reads the e4mc tunnel domain from chat without hiding the message (players asked to see it). */
    @SubscribeEvent
    public void onChatReceived(ClientChatReceivedEvent event) {
        link.sharedworld.integration.E4mcDomainTracker.observeChat(event.message);
    }

    /**
     * Replaces MinecraftDisconnectMixin: the pause menu's "Save and Quit" (button id 1) first tells
     * SharedWorld, while the integrated server still runs, so a hosted world starts its graceful release.
     */
    @SubscribeEvent
    public void onPauseMenuAction(GuiScreenEvent.ActionPerformedEvent.Pre event) {
        if (event.gui instanceof net.minecraft.client.gui.GuiIngameMenu && event.button.id == 1) {
            FreezeWatchdog.arm("Save and Quit");
            ClientCompat.startShutdownGuard(Minecraft.getMinecraft());
            ClientCompat.prepareQuit(Minecraft.getMinecraft());
            try {
                SharedWorldDisconnectHook.onDisconnect(Minecraft.getMinecraft());
            } catch (RuntimeException exception) {
                SharedWorldClient.LOGGER.warn("SharedWorld Retro disconnect hook failed", exception);
            }
        }
    }

    /**
     * Like the original mod: when the player last used the SharedWorld view, the main menu's
     * Multiplayer button goes straight to the Shared Worlds screen instead of the vanilla list.
     */
    @SubscribeEvent
    public void onOpenMultiplayer(GuiOpenEvent event) {
        if (event.gui instanceof GuiMultiplayer
                && Minecraft.getMinecraft().currentScreen instanceof GuiMainMenu
                && SharedWorldClientConfigStore.shared().shouldOpenSharedWorldByDefault()) {
            event.gui = new link.sharedworld.screen.SharedWorldScreen(event.gui);
        }
    }

    /** Replaces DisconnectedScreenMixin: reroute a guest's unexpected disconnect into SharedWorld recovery. */
    @SubscribeEvent
    public void onGuiOpen(GuiOpenEvent event) {
        if (!(event.gui instanceof GuiDisconnected) || !SharedWorldClient.playSessionTracker().hasPendingRecovery()) {
            return;
        }
        GuiDisconnected disconnected = (GuiDisconnected) event.gui;
        if (SharedWorldDisconnectReasonPolicy.isDeliberateRemoval(disconnectKey(disconnected))) {
            SharedWorldClient.abandonGuestRecoveryAfterDeliberateRemoval();
            return;
        }
        GuiScreen parent = (GuiScreen) readFieldOfType(disconnected, GuiScreen.class);
        GuiScreen fallback = parent == null ? new GuiMultiplayer(new GuiMainMenu()) : parent;
        if (SharedWorldClient.sessionCoordinator().openRecoveryScreenIfPresent(fallback)) {
            event.setCanceled(true);
        }
    }

    /**
     * 1.7.10's GuiDisconnected keeps its title as an already-translated String and the server's reason as an
     * IChatComponent; the translation key of the latter identifies a kick or ban.
     */
    private static String disconnectKey(GuiDisconnected screen) {
        Object message = readFieldOfType(screen, net.minecraft.util.IChatComponent.class);
        if (message instanceof ChatComponentTranslation) {
            return ((ChatComponentTranslation) message).getKey();
        }
        Object reason = readFieldOfType(screen, String.class);
        return reason instanceof String ? (String) reason : null;
    }

    /** Reads the first instance field of GuiDisconnected assignable to {@code type}; immune to SRG/MCP field names. */
    private static Object readFieldOfType(Object target, Class<?> type) {
        for (Field field : GuiDisconnected.class.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) || !type.isAssignableFrom(field.getType())) {
                continue;
            }
            try {
                field.setAccessible(true);
                return field.get(target);
            } catch (ReflectiveOperationException ignored) {
                // try the next candidate
            }
        }
        return null;
    }

    /** SharedWorld hub entry: a button on the multiplayer screen. */
    @SubscribeEvent
    @SuppressWarnings("unchecked")
    public void onMultiplayerInit(GuiScreenEvent.InitGuiEvent.Post event) {
        if (event.gui instanceof GuiMultiplayer) {
            event.buttonList.add(new GuiButton(HUB_BUTTON_ID, event.gui.width - 106, 8, 98, 20, SharedWorldText.string("screen.sharedworld.open_button")));
        }
    }

    @SubscribeEvent
    public void onMultiplayerAction(GuiScreenEvent.ActionPerformedEvent.Post event) {
        if (event.gui instanceof GuiMultiplayer && event.button.id == HUB_BUTTON_ID) {
            SharedWorldClient.openMainScreen(event.gui);
        }
    }

    /** Replaces the vanilla /ban and /whitelist intercept Mixins. */
    @SubscribeEvent
    public void onCommand(CommandEvent event) {
        MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
        if (server != null && SharedWorldCommands.interceptVanillaCommand(
                server, event.sender, event.command.getCommandName(), event.parameters)) {
            event.setCanceled(true);
        }
    }
}
