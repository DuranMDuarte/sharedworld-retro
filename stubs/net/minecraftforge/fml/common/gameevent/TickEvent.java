package net.minecraftforge.fml.common.gameevent;
public class TickEvent extends net.minecraftforge.fml.common.eventhandler.Event { public enum Phase {START,END} public Phase phase; public net.minecraftforge.fml.relauncher.Side side;
 public static class ClientTickEvent extends TickEvent {} public static class WorldTickEvent extends TickEvent { public net.minecraft.world.World world; } }
