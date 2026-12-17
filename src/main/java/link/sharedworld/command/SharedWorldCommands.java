package link.sharedworld.command;

import link.sharedworld.CanonicalPlayerIdentity;
import link.sharedworld.SharedWorldDevSessionBridge;
import link.sharedworld.api.SharedWorldApiClient;
import link.sharedworld.host.MemberCommandGrant;
import link.sharedworld.host.SharedWorldHostingManager;
import link.sharedworld.text.Component;
import link.sharedworld.util.J8;
import link.sharedworld.versioned.ServerTaskCompat;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandHandler;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.PlayerSelector;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

/**
 * SharedWorld's in-game commands on the hosted integrated server (Forge 1.7.10).
 *
 * /op, /deop and /ban are registered with the same literals as vanilla's dedicated-server commands
 * (registering by name replaces them); /kick is registered only when the server lacks it. All of them
 * are gated at runtime on the dev-session bridge, so outside a hosted shared world
 * they refuse. Vanilla /ban and /whitelist mutations (re-added by e4mc-retro) are
 * rerouted through {@link #interceptVanillaCommand}, called from Forge's CommandEvent.
 */
public final class SharedWorldCommands {
    private SharedWorldCommands() {
    }

    /** Dependencies the vanilla /ban interception needs outside a command context. */
    private static final class BanCommandWiring {
        private final SharedWorldApiClient apiClient;
        private final Supplier<SharedWorldHostingManager> hostingManager;
        private final Executor ioExecutor;
        private final Executor clientMainThreadExecutor;

        public BanCommandWiring(SharedWorldApiClient apiClient, Supplier<SharedWorldHostingManager> hostingManager, Executor ioExecutor, Executor clientMainThreadExecutor) {
            this.apiClient = apiClient;
            this.hostingManager = hostingManager;
            this.ioExecutor = ioExecutor;
            this.clientMainThreadExecutor = clientMainThreadExecutor;
        }

        public SharedWorldApiClient apiClient() {
            return this.apiClient;
        }

        public Supplier<SharedWorldHostingManager> hostingManager() {
            return this.hostingManager;
        }

        public Executor ioExecutor() {
            return this.ioExecutor;
        }

        public Executor clientMainThreadExecutor() {
            return this.clientMainThreadExecutor;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            BanCommandWiring other = (BanCommandWiring) o;
            return java.util.Objects.equals(this.apiClient, other.apiClient) && java.util.Objects.equals(this.hostingManager, other.hostingManager) && java.util.Objects.equals(this.ioExecutor, other.ioExecutor) && java.util.Objects.equals(this.clientMainThreadExecutor, other.clientMainThreadExecutor);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.apiClient, this.hostingManager, this.ioExecutor, this.clientMainThreadExecutor);
        }

        @Override
        public String toString() {
            return "BanCommandWiring[" + "apiClient=" + this.apiClient + ", " + "hostingManager=" + this.hostingManager + ", " + "ioExecutor=" + this.ioExecutor + ", " + "clientMainThreadExecutor=" + this.clientMainThreadExecutor + "]";
        }

    
    }

    private static volatile BanCommandWiring banWiring;

    /**
     * Stores the dependencies the command executors need. Called once from client init;
     * the mod entrypoint calls {@link #registerCommands} on FMLServerStartingEvent.
     */
    public static void wire(
            SharedWorldApiClient apiClient,
            Supplier<SharedWorldHostingManager> hostingManager,
            Executor ioExecutor,
            Executor clientMainThreadExecutor
    ) {
        banWiring = new BanCommandWiring(apiClient, hostingManager, ioExecutor, clientMainThreadExecutor);
    }

    /** Registers the commands on a starting (integrated) server. */
    public static void registerCommands(FMLServerStartingEvent event) {
        BanCommandWiring wiring = banWiring;
        if (wiring == null || event.getServer().isDedicatedServer()) {
            return;
        }
        event.registerServerCommand(new OwnerCommand("op", "player", wiring));
        event.registerServerCommand(new OwnerCommand("deop", "player", wiring));
        event.registerServerCommand(new OwnerCommand("ban", "player", wiring));
        event.registerServerCommand(new SaveCommand(wiring));
        Object manager = event.getServer().getCommandManager();
        boolean hasKick = manager instanceof CommandHandler && ((CommandHandler) manager).getCommands().containsKey("kick");
        if (!hasKick) {
            event.registerServerCommand(new KickCommand(wiring));
        }
    }

    private static void fail(ICommandSender sender, Component message) {
        ChatComponentText text = new ChatComponentText(message.getString());
        text.getChatStyle().setColor(EnumChatFormatting.RED);
        sender.addChatMessage(text);
    }

    private static void success(ICommandSender sender, Component message) {
        sender.addChatMessage(new ChatComponentText(message.getString()));
    }

    private static boolean senderIsHostingOwner(ICommandSender sender) {
        if (!SharedWorldDevSessionBridge.isHostingSharedWorld()) {
            return false;
        }
        String ownerUuid = SharedWorldDevSessionBridge.hostingSharedWorldOwnerUuid();
        return sender instanceof EntityPlayerMP
                && ownerUuid != null
                && CanonicalPlayerIdentity.sameUuid(((EntityPlayerMP) sender).getUniqueID().toString(), ownerUuid);
    }

    private static List<String> memberNames(String[] args) {
        List<String> names = new ArrayList<String>();
        for (MemberCommandGrant grant : SharedWorldDevSessionBridge.hostedMemberGrants().values()) {
            if (grant.playerName() != null && !J8.isBlank(grant.playerName())) {
                names.add(grant.playerName());
            }
        }
        if (args.length != 1) {
            return new ArrayList<String>();
        }
        List<String> matches = new ArrayList<String>();
        for (Object match : CommandBase.getListOfStringsMatchingLastWord(args, names.toArray(new String[0]))) {
            matches.add(String.valueOf(match));
        }
        return matches;
    }

    private static final class OwnerCommand extends CommandBase {
        private final String name;
        private final BanCommandWiring wiring;

        OwnerCommand(String name, String argName, BanCommandWiring wiring) {
            this.name = name;
            this.wiring = wiring;
        }

        @Override
        public String getCommandName() {
            return this.name;
        }

        @Override
        public String getCommandUsage(ICommandSender sender) {
            return "/" + this.name + " <player>";
        }

        @Override
        public int getRequiredPermissionLevel() {
            return 0;
        }

        @Override
        public boolean canCommandSenderUseCommand(ICommandSender sender) {
            return senderIsHostingOwner(sender);
        }

        @Override
        @SuppressWarnings("rawtypes")
        public List addTabCompletionOptions(ICommandSender sender, String[] args) {
            return memberNames(args);
        }

        @Override
        public void processCommand(ICommandSender sender, String[] args) throws CommandException {
            if (args.length < 1) {
                throw new net.minecraft.command.WrongUsageException(getCommandUsage(sender));
            }
            MinecraftServer server = MinecraftServer.getServer();
            if ("ban".equals(this.name)) {
                executeBanByName(server, sender, args[0], this.wiring);
            } else {
                togglePermission(server, sender, args[0], "op".equals(this.name), this.wiring);
            }
        }
    }

    /** /sharedworld save: only the host, since the save runs on their computer and uploads from it. */
    private static final class SaveCommand extends CommandBase {
        private final BanCommandWiring wiring;

        SaveCommand(BanCommandWiring wiring) {
            this.wiring = wiring;
        }

        @Override
        public String getCommandName() {
            return "sharedworld";
        }

        @Override
        public String getCommandUsage(ICommandSender sender) {
            return "/sharedworld save";
        }

        @Override
        public int getRequiredPermissionLevel() {
            return 0;
        }

        // Identity-gated like /op, so an owner with their own commands off can still save.
        @Override
        public boolean canCommandSenderUseCommand(ICommandSender sender) {
            if (!SharedWorldDevSessionBridge.isHostingSharedWorld() || !(sender instanceof EntityPlayerMP)) {
                return false;
            }
            SharedWorldHostingManager manager = this.wiring.hostingManager().get();
            String hostUuid = manager == null ? null : manager.activeHostPlayerUuid();
            return hostUuid != null
                    && CanonicalPlayerIdentity.sameUuid(((EntityPlayerMP) sender).getUniqueID().toString(), hostUuid);
        }

        @Override
        @SuppressWarnings("rawtypes")
        public List addTabCompletionOptions(ICommandSender sender, String[] args) {
            return args.length == 1 ? CommandBase.getListOfStringsMatchingLastWord(args, new String[] {"save"}) : new ArrayList<String>();
        }

        @Override
        public void processCommand(final ICommandSender sender, String[] args) throws CommandException {
            if (args.length != 1 || !"save".equalsIgnoreCase(args[0])) {
                throw new net.minecraft.command.WrongUsageException(getCommandUsage(sender));
            }
            final MinecraftServer server = MinecraftServer.getServer();
            final Supplier<SharedWorldHostingManager> hostingManager = this.wiring.hostingManager();
            this.wiring.clientMainThreadExecutor().execute(() -> {
                SharedWorldHostingManager manager = hostingManager.get();
                long now = System.currentTimeMillis();
                final SharedWorldHostingManager.ManualSaveOutcome outcome = manager == null
                        ? SharedWorldHostingManager.ManualSaveOutcome.UNAVAILABLE
                        : manager.requestManualSave(now);
                final long waitSeconds = manager == null ? 0L : manager.secondsUntilManualSaveAllowed(now);
                ServerTaskCompat.run(server, () -> {
                    switch (outcome) {
                        case STARTED:
                            success(sender, Component.translatable("sharedworld.command.save.started"));
                            break;
                        case ALREADY_SAVING:
                            success(sender, Component.translatable("sharedworld.command.save.already"));
                            break;
                        case TOO_SOON:
                            fail(sender, Component.translatable("sharedworld.command.save.too_soon", waitSeconds));
                            break;
                        default:
                            fail(sender, Component.translatable("sharedworld.command.save.unavailable"));
                            break;
                    }
                });
            });
        }
    }

    private static final class KickCommand extends CommandBase {
        private final BanCommandWiring wiring;

        KickCommand(BanCommandWiring wiring) {
            this.wiring = wiring;
        }

        @Override
        public String getCommandName() {
            return "kick";
        }

        @Override
        public String getCommandUsage(ICommandSender sender) {
            return "/kick <player> [reason]";
        }

        @Override
        public int getRequiredPermissionLevel() {
            return 3;
        }

        @Override
        public boolean canCommandSenderUseCommand(ICommandSender sender) {
            return SharedWorldDevSessionBridge.isHostingSharedWorld()
                    && link.sharedworld.versioned.CommandPermissionCompat.hasAdminCommandPermission(sender);
        }

        @Override
        public void processCommand(ICommandSender sender, String[] args) throws CommandException {
            if (args.length < 1) {
                throw new net.minecraft.command.WrongUsageException(getCommandUsage(sender));
            }
            StringBuilder reason = new StringBuilder();
            for (int i = 1; i < args.length; i++) {
                reason.append(i > 1 ? " " : "").append(args[i]);
            }
            kickPlayers(sender, selectPlayers(sender, args[0]), reason.length() == 0 ? null : reason.toString(), this.wiring.hostingManager());
        }

        /** Name, selector (@a, @p ...) or UUID -> online players. */
        private static List<EntityPlayerMP> selectPlayers(ICommandSender sender, String argument) throws CommandException {
            List<EntityPlayerMP> targets = new ArrayList<EntityPlayerMP>();
            EntityPlayerMP[] matched = PlayerSelector.matchPlayers(sender, argument);
            if (matched != null) {
                for (EntityPlayerMP player : matched) {
                    targets.add(player);
                }
            } else {
                targets.add(CommandBase.getPlayer(sender, argument));
            }
            return targets;
        }
    }

    private static void togglePermission(
            final MinecraftServer server,
            final ICommandSender source,
            String playerName,
            final boolean grantCommands,
            BanCommandWiring wiring
    ) {
        final SharedWorldApiClient apiClient = wiring.apiClient();
        final Supplier<SharedWorldHostingManager> hostingManager = wiring.hostingManager();
        final OwnerCommandTarget target = resolveOwnerCommandTarget(source, playerName, hostingManager, false);
        if (target == null) {
            return;
        }
        if (target.member().canUseCommands() == grantCommands) {
            fail(source, Component.translatable(
                    grantCommands ? "sharedworld.command.op.already" : "sharedworld.command.deop.already",
                    target.member().playerName()));
            return;
        }
        CompletableFuture.runAsync(() -> {
            try {
                apiClient.setMemberCommandPermission(target.worldId(), target.member().playerUuid(), grantCommands);
            } catch (Exception exception) {
                throw new CompletionException(exception);
            }
        }, wiring.ioExecutor()).whenComplete((ignored, error) -> wiring.clientMainThreadExecutor().execute(() -> {
            if (error == null) {
                SharedWorldHostingManager manager = hostingManager.get();
                if (manager != null) {
                    manager.applyLocalMemberPermissionChange(
                            target.worldId(),
                            target.member().playerUuid(),
                            target.member().playerName(),
                            grantCommands
                    );
                }
            }
            ServerTaskCompat.run(server, () -> {
                if (error != null) {
                    fail(source, Component.literal(friendlyMessage(error)));
                } else {
                    success(source, Component.translatable(
                            grantCommands ? "sharedworld.command.op.success" : "sharedworld.command.deop.success",
                            target.member().playerName()));
                }
            });
        }));
    }

    /**
     * Reroutes a vanilla /ban (restored on integrated servers by e4mc-retro) into the
     * SharedWorld membership ban while a shared world is hosted; returns true when the
     * vanilla execution must be cancelled. Called from Forge's CommandEvent with the
     * command name and raw arguments.
     */
    public static boolean interceptVanillaCommand(MinecraftServer server, ICommandSender sender, String commandName, String[] args) {
        if (!SharedWorldDevSessionBridge.isHostingSharedWorld()) {
            return false;
        }
        if ("ban".equals(commandName)) {
            BanCommandWiring wiring = banWiring;
            if (wiring == null) {
                return true;
            }
            if (args.length >= 1) {
                executeBanByName(server, sender, args[0], wiring);
            }
            return true;
        }
        if ("whitelist".equals(commandName) && args.length >= 1 && !"list".equalsIgnoreCase(args[0])) {
            fail(sender, Component.translatable("sharedworld.command.whitelist.managed"));
            return true;
        }
        return false;
    }

    private static void executeBanByName(
            final MinecraftServer server,
            final ICommandSender source,
            String playerName,
            BanCommandWiring wiring
    ) {
        final SharedWorldApiClient apiClient = wiring.apiClient();
        final Supplier<SharedWorldHostingManager> hostingManager = wiring.hostingManager();
        final OwnerCommandTarget target = resolveOwnerCommandTarget(source, playerName, hostingManager, true);
        if (target == null) {
            return;
        }
        CompletableFuture.runAsync(() -> {
            try {
                apiClient.kickMember(target.worldId(), target.member().playerUuid());
            } catch (Exception exception) {
                throw new CompletionException(exception);
            }
        }, wiring.ioExecutor()).whenComplete((ignored, error) -> wiring.clientMainThreadExecutor().execute(() -> {
            if (error == null) {
                // Membership is gone; drop the grant now so a reconnect before the
                // next heartbeat refresh cannot arrive with operator permissions.
                SharedWorldHostingManager manager = hostingManager.get();
                if (manager != null) {
                    manager.applyLocalMemberPermissionChange(
                            target.worldId(),
                            target.member().playerUuid(),
                            target.member().playerName(),
                            false
                    );
                }
            }
            ServerTaskCompat.run(server, () -> {
                if (error != null) {
                    fail(source, Component.literal(friendlyMessage(error)));
                    return;
                }
                EntityPlayerMP online = findOnlinePlayer(server, target.member().playerUuid());
                if (online != null) {
                    online.playerNetServerHandler.kickPlayerFromServer(
                            Component.translatable("sharedworld.command.ban.disconnected").getString());
                }
                success(source, Component.translatable("sharedworld.command.ban.success", target.member().playerName()));
            });
        }));
    }

    private static void kickPlayers(
            ICommandSender source,
            List<EntityPlayerMP> targets,
            String reason,
            Supplier<SharedWorldHostingManager> hostingManager
    ) {
        Component reasonComponent = reason == null || J8.isBlank(reason)
                ? Component.translatable("multiplayer.disconnect.kicked")
                : Component.literal(reason);
        SharedWorldHostingManager manager = hostingManager.get();
        String hostUuid = manager == null ? null : manager.activeHostPlayerUuid();
        int kicked = 0;
        for (EntityPlayerMP player : targets) {
            // Never kick the hosting player out of their own integrated server.
            if (hostUuid != null && CanonicalPlayerIdentity.sameUuid(player.getUniqueID().toString(), hostUuid)) {
                continue;
            }
            player.playerNetServerHandler.kickPlayerFromServer(reasonComponent.getString());
            kicked += 1;
        }
        if (kicked == 0) {
            fail(source, Component.translatable("sharedworld.command.kick.nobody"));
            return;
        }
        success(source, Component.translatable("sharedworld.command.kick.success", kicked));
    }

    private static final class OwnerCommandTarget {
        private final String worldId;
        private final MemberCommandGrant member;

        public OwnerCommandTarget(String worldId, MemberCommandGrant member) {
            this.worldId = worldId;
            this.member = member;
        }

        public String worldId() {
            return this.worldId;
        }

        public MemberCommandGrant member() {
            return this.member;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            OwnerCommandTarget other = (OwnerCommandTarget) o;
            return java.util.Objects.equals(this.worldId, other.worldId) && java.util.Objects.equals(this.member, other.member);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.worldId, this.member);
        }

        @Override
        public String toString() {
            return "OwnerCommandTarget[" + "worldId=" + this.worldId + ", " + "member=" + this.member + "]";
        }

    
    }

    /**
     * Shared validation for /op, /deop and /ban: runner is the owner, the owner is
     * the local host, the named player is a member, and the target is not the owner
     * (nor, for /ban, the runner). Sends the failure feedback itself and returns
     * null when the command must not proceed.
     */
    private static OwnerCommandTarget resolveOwnerCommandTarget(
            ICommandSender source,
            String playerName,
            Supplier<SharedWorldHostingManager> hostingManager,
            boolean forbidSelf
    ) {
        SharedWorldHostingManager manager = hostingManager.get();
        SharedWorldHostingManager.ActiveHostSession session = manager == null ? null : manager.activeHostSession();
        String ownerUuid = SharedWorldDevSessionBridge.hostingSharedWorldOwnerUuid();
        EntityPlayerMP runner = source instanceof EntityPlayerMP ? (EntityPlayerMP) source : null;
        boolean authorized = session != null
                && runner != null
                && SharedWorldCommandGuards.canRunOwnerCommand(
                        SharedWorldDevSessionBridge.isHostingSharedWorld(),
                        runner.getUniqueID().toString(),
                        ownerUuid,
                        manager.activeHostPlayerUuid()
                );
        if (!authorized) {
            fail(source, Component.translatable("sharedworld.command.owner_only"));
            return null;
        }
        Optional<MemberCommandGrant> member =
                SharedWorldCommandGuards.resolveMemberByName(SharedWorldDevSessionBridge.hostedMemberGrants(), playerName);
        if (!member.isPresent()) {
            fail(source, Component.translatable("sharedworld.command.unknown_member", playerName));
            return null;
        }
        // /op and /deop may target the owner (turning their own commands off); /ban may not.
        if (forbidSelf && CanonicalPlayerIdentity.sameUuid(member.get().playerUuid(), ownerUuid)) {
            fail(source, Component.translatable("sharedworld.command.ban.cannot_target_owner"));
            return null;
        }
        if (forbidSelf && CanonicalPlayerIdentity.sameUuid(member.get().playerUuid(), runner.getUniqueID().toString())) {
            fail(source, Component.translatable("sharedworld.command.cannot_target_self"));
            return null;
        }
        return new OwnerCommandTarget(session.worldId(), member.get());
    }

    private static EntityPlayerMP findOnlinePlayer(MinecraftServer server, String playerUuid) {
        try {
            // Backend membership UUIDs come unhyphenated; UUID.fromString needs hyphens.
            UUID wanted = UUID.fromString(CanonicalPlayerIdentity.normalizeUuidWithHyphens(playerUuid, "member UUID"));
            // 1.7.10 has no getPlayerByUUID: scan the online list.
            for (Object candidate : new ArrayList<Object>(server.getConfigurationManager().playerEntityList)) {
                if (candidate instanceof EntityPlayerMP && wanted.equals(((EntityPlayerMP) candidate).getUniqueID())) {
                    return (EntityPlayerMP) candidate;
                }
            }
            return null;
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private static String friendlyMessage(Throwable throwable) {
        Throwable cause = throwable;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        if (cause.getMessage() == null || J8.isBlank(cause.getMessage())) {
            return link.sharedworld.SharedWorldText.string("screen.sharedworld.error_generic");
        }
        return cause.getMessage();
    }
}
