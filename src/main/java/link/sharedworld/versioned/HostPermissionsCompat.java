package link.sharedworld.versioned;

import com.mojang.authlib.GameProfile;
import link.sharedworld.SharedWorldDevSessionBridge;
import link.sharedworld.host.SharedWorldHostPermissionPolicy;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ServerConfigurationManager;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 1.7.10 has no permission-set hook, so SharedWorld's owner/operator tiers are mapped onto the
 * vanilla ops list: tiered players are opped, and only players this class opped are de-opped
 * again, so the host's own ops.json entries are never removed.
 *
 * The op methods keep SRG names in MCP stable_12, so they are looked up by name list
 * (SRG first, mapped second) through {@link Reflect}. UNVERIFIED against real jars.
 */
public final class HostPermissionsCompat {
    private static final String[] ADD_OP = {"func_152605_a", "addOp"};
    private static final String[] REMOVE_OP = {"func_152610_b", "removeOp"};
    private static final String[] CAN_SEND_COMMANDS = {"func_152596_g", "canSendCommands", "isPlayerOpped"};

    private static final Set<UUID> OPPED_BY_SHAREDWORLD = new HashSet<UUID>();

    private HostPermissionsCompat() {
    }

    /** Server thread only. Call on grant changes, host start/stop and player login. */
    public static synchronized void sync(MinecraftServer server) {
        ServerConfigurationManager playerList = server.getConfigurationManager();
        if (playerList == null) {
            return;
        }
        boolean hosting = SharedWorldDevSessionBridge.isHostingSharedWorld();
        String ownerUuid = SharedWorldDevSessionBridge.hostingSharedWorldOwnerUuid();
        for (EntityPlayerMP player : players(playerList)) {
            UUID id = player.getUniqueID();
            SharedWorldHostPermissionPolicy.Tier tier = SharedWorldHostPermissionPolicy.effectiveTier(
                    hosting, id.toString(), ownerUuid, SharedWorldDevSessionBridge.hostedMemberGrants());
            boolean shouldOp = tier != SharedWorldHostPermissionPolicy.Tier.NONE;
            GameProfile profile = player.getGameProfile();
            if (shouldOp && !Boolean.TRUE.equals(Reflect.call(playerList, CAN_SEND_COMMANDS, profile))) {
                Reflect.call(playerList, ADD_OP, profile);
                OPPED_BY_SHAREDWORLD.add(id);
            } else if (!shouldOp && OPPED_BY_SHAREDWORLD.remove(id)) {
                Reflect.call(playerList, REMOVE_OP, profile);
            }
        }
    }

    /** Hosting ended: undo every op this class granted. */
    public static synchronized void clear(MinecraftServer server) {
        ServerConfigurationManager playerList = server.getConfigurationManager();
        if (playerList != null) {
            List<EntityPlayerMP> online = players(playerList);
            for (UUID id : OPPED_BY_SHAREDWORLD) {
                GameProfile profile = new GameProfile(id, null);
                for (EntityPlayerMP player : online) {
                    if (id.equals(player.getUniqueID())) {
                        profile = player.getGameProfile();
                        break;
                    }
                }
                Reflect.call(playerList, REMOVE_OP, profile);
            }
        }
        OPPED_BY_SHAREDWORLD.clear();
    }

    private static List<EntityPlayerMP> players(ServerConfigurationManager playerList) {
        List<EntityPlayerMP> result = new ArrayList<EntityPlayerMP>();
        for (Object candidate : playerList.playerEntityList) {
            if (candidate instanceof EntityPlayerMP) {
                result.add((EntityPlayerMP) candidate);
            }
        }
        return result;
    }
}
