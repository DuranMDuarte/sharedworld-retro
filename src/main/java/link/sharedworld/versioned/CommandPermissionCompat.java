package link.sharedworld.versioned;

import net.minecraft.command.ICommandSender;

public final class CommandPermissionCompat {
    private CommandPermissionCompat() {
    }

    public static boolean hasAdminCommandPermission(ICommandSender sender) {
        return sender.canCommandSenderUseCommand(3, "sharedworld");
    }
}
