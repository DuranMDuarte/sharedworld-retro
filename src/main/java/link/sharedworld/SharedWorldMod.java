package link.sharedworld;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import cpw.mods.fml.common.event.FMLServerStoppingEvent;
import cpw.mods.fml.relauncher.Side;
import link.sharedworld.versioned.ClientCompat;
import link.sharedworld.versioned.ServerTaskCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.common.MinecraftForge;

/**
 * Forge 1.7.10 entrypoint of the SharedWorld port. Client-only: hosting happens on the host's
 * own integrated server, guests need nothing installed beyond joining the published address
 * (SharedWorld itself is what shows the world list and drives hosting).
 */
@Mod(
        modid = SharedWorldClient.MOD_ID,
        name = "SharedWorld Retro",
        version = Tags.VERSION,
        clientSideOnly = true,
        acceptableRemoteVersions = "*",
        acceptedMinecraftVersions = "[1.7.10]",
        dependencies = "after:e4mc_retro_minecraft"
)
public final class SharedWorldMod {
    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (event.getSide() != Side.CLIENT) {
            return;
        }
        ClientCompat.bindClientThread();
        // Mod lang keys are only registered with the client resource manager, so translate there
        // (also for text that ends up in server-bound chat/disconnect messages).
        link.sharedworld.text.Component.setTranslator(new link.sharedworld.text.Component.Translator() {
            @Override
            public String translate(String key, Object[] args) {
                String text = I18n.format(key, args);
                if (!text.equals(key)) {
                    return text;
                }
                String language = Minecraft.getMinecraft().gameSettings.language;
                String own = link.sharedworld.text.LangFallback.translate(language, key, args);
                return own != null ? own : key;
            }
        });
        SharedWorldClient.init();
        // 1.7.10 splits events across two buses: Forge events (GUI, chat, commands) on
        // MinecraftForge.EVENT_BUS, FML events (ticks, player login, network) on FMLCommonHandler.bus().
        // The handler class mixes both, so it is registered on each; unmatched event types never fire.
        SharedWorldForgeEvents events = new SharedWorldForgeEvents();
        MinecraftForge.EVENT_BUS.register(events);
        FMLCommonHandler.instance().bus().register(events);
        Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    SharedWorldClient.onClientStopping(Minecraft.getMinecraft());
                } catch (Throwable throwable) {
                    SharedWorldClient.LOGGER.warn("SharedWorld shutdown hook failed", throwable);
                }
            }
        }, "sharedworld-shutdown"));
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        link.sharedworld.command.SharedWorldCommands.registerCommands(event);
    }

    /** Runs whatever server-thread work is still queued while the server thread is still alive. */
    @Mod.EventHandler
    public void serverStopping(FMLServerStoppingEvent event) {
        ServerTaskCompat.drain();
    }
}
