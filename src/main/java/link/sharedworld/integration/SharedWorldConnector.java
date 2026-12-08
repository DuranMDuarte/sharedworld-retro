package link.sharedworld.integration;

import link.sharedworld.SharedWorldClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.LogManager;

import java.util.Objects;
import java.util.function.Consumer;

public final class SharedWorldConnector {
    private static final Logger LOGGER = LogManager.getLogger(SharedWorldConnector.class);

    private SharedWorldConnector() {
    }

    public static void connect(GuiScreen parent, String target, String worldId, String worldName, long runtimeEpoch, Consumer<Throwable> failureHandler) {
        Objects.requireNonNull(failureHandler, "failureHandler");
        Minecraft minecraft = Minecraft.getMinecraft();
        connect(parent, target, worldId, worldName, runtimeEpoch, minecraft, link.sharedworld.versioned.ConnectCompat::startConnecting, (currentParent, error) -> failureHandler.accept(error));
    }

    static void connect(
            GuiScreen parent,
            String target,
            String worldId,
            String worldName,
            long runtimeEpoch,
            Minecraft minecraft,
            ConnectStarter connectStarter,
            ConnectFailureHandler connectFailureHandler
    ) {
        if (worldId != null) {
            SharedWorldClient.playSessionTracker().beginGuestConnect(worldId, worldName, target, runtimeEpoch);
        }

        try {
            connectStarter.start(parent, minecraft, target, worldId, worldName);
        } catch (RuntimeException exception) {
            LOGGER.error("Failed to open the Minecraft connect screen for SharedWorld Retro target {}", target, exception);
            if (worldId != null) {
                SharedWorldClient.playSessionTracker().clear();
            }
            connectFailureHandler.onFailure(parent, exception);
        }
    }

    @FunctionalInterface
    interface ConnectStarter {
        void start(GuiScreen parent, Minecraft minecraft, String target, String worldId, String worldName);
    }

    @FunctionalInterface
    interface ConnectFailureHandler {
        void onFailure(GuiScreen parent, Throwable error);
    }
}
