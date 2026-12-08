package link.sharedworld;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.relauncher.Side;

/**
 * Forge 1.12.2 entrypoint of the SharedWorld port. Client-only: hosting happens on the host's
 * own integrated server, guests need nothing installed beyond joining the published address
 * (SharedWorld itself is what shows the world list and drives hosting).
 */
@Mod(
        modid = SharedWorldClient.MOD_ID,
        name = "SharedWorld Retro",
        version = SharedWorldClient.MOD_VERSION,
        clientSideOnly = true,
        acceptedMinecraftVersions = "[1.12.2]",
        dependencies = "after:e4all_legacy;after:e4mc_retro_minecraft"
)
public final class SharedWorldMod {
    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (event.getSide() != Side.CLIENT) {
            return;
        }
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
        MinecraftForge.EVENT_BUS.register(new SharedWorldForgeEvents());
        Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    SharedWorldClient.onClientStopping(Minecraft.getMinecraft());
                } catch (Throwable throwable) {
                    SharedWorldClient.LOGGER.warn("SharedWorld Retro shutdown hook failed", throwable);
                }
            }
        }, "sharedworld-shutdown"));
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        link.sharedworld.command.SharedWorldCommands.registerCommands(event);
    }
}
