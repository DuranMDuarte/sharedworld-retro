package net.minecraft.command;

public interface ICommandSender { void sendMessage(net.minecraft.util.text.ITextComponent c); boolean canUseCommand(int l,String n); }
