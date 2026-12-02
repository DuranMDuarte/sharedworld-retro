package link.sharedworld.versioned;

import com.mojang.authlib.GameProfile;
import link.sharedworld.SharedWorldDevSessionBridge;
import link.sharedworld.host.SharedWorldHostPermissionPolicy;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.PlayerList;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * 1.12.2 has no permission-set hook, so SharedWorld's owner/operator tiers are mapped onto the
 * vanilla ops list: tiered players are opped, and only players this class opped are de-opped
 * again, so the host's own ops.json entries are never removed.
 */
public final class HostPermissionsCompat {
    private static final Set<UUID> OPPED_BY_SHAREDWORLD = new HashSet<UUID>();

    private HostPermissionsCompat() {
    }

    /** Server thread only. Call on grant changes, host start/stop and player login. */
    public static synchronized void sync(MinecraftServer server) {
        PlayerList playerList = server.getPlayerList();
        if (playerList == null) {
            return;
        }
        boolean hosting = SharedWorldDevSessionBridge.isHostingSharedWorld();
        String ownerUuid = SharedWorldDevSessionBridge.hostingSharedWorldOwnerUuid();
        for (EntityPlayerMP player : playerList.getPlayers()) {
            UUID id = player.getUniqueID();
            SharedWorldHostPermissionPolicy.Tier tier = SharedWorldHostPermissionPolicy.effectiveTier(
                    hosting, id.toString(), ownerUuid, SharedWorldDevSessionBridge.hostedMemberGrants());
            boolean shouldOp = tier != SharedWorldHostPermissionPolicy.Tier.NONE;
            GameProfile profile = player.getGameProfile();
            if (shouldOp && !playerList.canSendCommands(profile)) {
                playerList.addOp(profile);
                OPPED_BY_SHAREDWORLD.add(id);
            } else if (!shouldOp && OPPED_BY_SHAREDWORLD.remove(id)) {
                playerList.removeOp(profile);
            }
        }
    }

    /** Hosting ended: undo every op this class granted. */
    public static synchronized void clear(MinecraftServer server) {
        PlayerList playerList = server.getPlayerList();
        if (playerList != null) {
            for (UUID id : OPPED_BY_SHAREDWORLD) {
                EntityPlayerMP player = playerList.getPlayerByUUID(id);
                playerList.removeOp(player != null ? player.getGameProfile() : new GameProfile(id, null));
            }
        }
        OPPED_BY_SHAREDWORLD.clear();
    }
}
