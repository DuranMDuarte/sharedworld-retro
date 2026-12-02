package net.minecraft.entity.player;

public class EntityPlayerMP implements net.minecraft.command.ICommandSender { public net.minecraft.network.NetHandlerPlayServer connection; public com.mojang.authlib.GameProfile getGameProfile(){return null;} public java.util.UUID getUniqueID(){return null;} public String getName(){return null;} public void sendMessage(net.minecraft.util.text.ITextComponent c){} public boolean canUseCommand(int l,String n){return false;} }
