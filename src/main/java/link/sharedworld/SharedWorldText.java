package link.sharedworld;


import link.sharedworld.api.SharedWorldApiClient;
import link.sharedworld.util.J8;
import link.sharedworld.text.Component;

public final class SharedWorldText {
    private SharedWorldText() {
    }

    public static Component component(String key, Object... args) {
        return Component.translatable(key, args);
    }

    public static String string(String key, Object... args) {
        return component(key, args).getString();
    }

    public static String defaultMotd() {
        return string("screen.sharedworld.motd_hint", SharedWorldApiClient.currentPlayerName()) + ".";
    }

    /** True for an empty description, our default, or the backend's old "<player>'s Shared World" default. */
    public static boolean isDefaultMotd(String motd) {
        if (motd == null || J8.isBlank(motd)) {
            return true;
        }
        String trimmed = motd.trim();
        return trimmed.equals(defaultMotd()) || trimmed.endsWith("'s Shared World") || trimmed.endsWith("'s Shared World.");
    }

    /** Description shown in the world list; a world without one reads "<owner>'s Shared World.". */
    public static String displayMotd(link.sharedworld.api.SharedWorldModels.WorldSummaryDto world, boolean ownedByCurrentPlayer) {
        String motd = world.motd();
        if (motd == null || J8.isBlank(motd)) {
            return ownedByCurrentPlayer ? defaultMotd() : string("screen.sharedworld.ret_default_motd");
        }
        String trimmed = motd.trim();
        return trimmed.endsWith("'s Shared World") ? trimmed + "." : trimmed;
    }

    public static String displayWorldName(link.sharedworld.api.SharedWorldModels.WorldSummaryDto world) {
        return displayWorldName(world.name());
    }

    public static String displayWorldName(String worldName) {
        return worldName == null || J8.isBlank(worldName)
                ? string("screen.sharedworld.unnamed_world")
                : worldName;
    }

    public static String errorMessageOrDefault(String message) {
        return message == null || J8.isBlank(message)
                ? string("screen.sharedworld.error_generic")
                : message;
    }

    public static Component playerCount(int current, int max) {
        return component("screen.sharedworld.player_count", current, max);
    }

    private static final String ELLIPSIS = "...";

    /** Seam over Font width/substring operations so truncation stays unit-testable. */
    public interface WidthProbe {
        int width(String text);

        /** The longest prefix of text that fits maxWidth. */
        String prefixByWidth(String text, int maxWidth);

        /** The longest suffix of text that fits maxWidth. */
        String suffixByWidth(String text, int maxWidth);
    }

    /** Tail-ellipsized text fitting maxWidth ("My Very Long Wo..."). */
    public static String truncate(net.minecraft.client.gui.FontRenderer font, String text, int maxWidth) {
        return truncate(text, maxWidth, fontProbe(font));
    }

    /** Leading-ellipsized text fitting maxWidth ("...minecraft/saves/My World"); for paths, whose tail is the informative part. */
    public static String truncateLeading(net.minecraft.client.gui.FontRenderer font, String text, int maxWidth) {
        return truncateLeading(text, maxWidth, fontProbe(font));
    }

    static String truncate(String text, int maxWidth, WidthProbe probe) {
        if (text == null) {
            return "";
        }
        if (probe.width(text) <= maxWidth) {
            return text;
        }
        int budget = maxWidth - probe.width(ELLIPSIS);
        if (budget <= 0) {
            return ELLIPSIS;
        }
        return probe.prefixByWidth(text, budget) + ELLIPSIS;
    }

    static String truncateLeading(String text, int maxWidth, WidthProbe probe) {
        if (text == null) {
            return "";
        }
        if (probe.width(text) <= maxWidth) {
            return text;
        }
        int budget = maxWidth - probe.width(ELLIPSIS);
        if (budget <= 0) {
            return ELLIPSIS;
        }
        return ELLIPSIS + probe.suffixByWidth(text, budget);
    }

    private static WidthProbe fontProbe(net.minecraft.client.gui.FontRenderer font) {
        return new WidthProbe() {
            @Override
            public int width(String text) {
                return font.getStringWidth(text);
            }

            @Override
            public String prefixByWidth(String text, int maxWidth) {
                return font.trimStringToWidth(text, maxWidth);
            }

            @Override
            public String suffixByWidth(String text, int maxWidth) {
                return font.trimStringToWidth(text, maxWidth, true);
            }
        };
    }
}
