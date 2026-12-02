package link.sharedworld;

import link.sharedworld.util.J8;

import java.util.Set;

/**
 * Classifies a vanilla disconnect reason so guest recovery knows when NOT to
 * auto-rejoin. Recovery exists for involuntary session loss (host crash,
 * network drop, host quitting into a handoff); a kick or ban is the server
 * deliberately removing the player, and auto-rejoining would undo it on the
 * spot (field finding: a kicked guest bounced straight back in). Only the
 * vanilla translatable reasons are classifiable; a /kick with a custom
 * free-text reason arrives as a literal and still recovers; the SharedWorld
 * membership ban does not depend on this (the revocation push ends the
 * session authoritatively).
 *
 * <p>On 1.12.2 the caller extracts the translation key from the disconnect screen's
 * {@code ITextComponent} (a {@code TextComponentTranslation} reports it via
 * {@code getKey()}) and passes it here; literal reasons pass null.
 */
public final class SharedWorldDisconnectReasonPolicy {
    private static final Set<String> DELIBERATE_REMOVAL_KEYS = J8.setOf(
            "multiplayer.disconnect.kicked",
            "multiplayer.disconnect.banned",
            "multiplayer.disconnect.banned.reason",
            "multiplayer.disconnect.banned.expiration",
            "multiplayer.disconnect.duplicate_login",
            "multiplayer.disconnect.not_whitelisted",
            "sharedworld.command.ban.disconnected"
    );

    private SharedWorldDisconnectReasonPolicy() {
    }

    /** @param translationKey the disconnect reason's translation key, or null for a literal reason */
    public static boolean isDeliberateRemoval(String translationKey) {
        return translationKey != null && DELIBERATE_REMOVAL_KEYS.contains(translationKey);
    }
}
