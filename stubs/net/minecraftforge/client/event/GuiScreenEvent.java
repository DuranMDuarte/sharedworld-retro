package net.minecraftforge.client.event;
public class GuiScreenEvent extends net.minecraftforge.fml.common.eventhandler.Event { public net.minecraft.client.gui.GuiScreen getGui(){return null;}
 public static class InitGuiEvent extends GuiScreenEvent { public java.util.List<net.minecraft.client.gui.GuiButton> getButtonList(){return null;} public static class Post extends InitGuiEvent {} }
 public static class ActionPerformedEvent extends GuiScreenEvent { public net.minecraft.client.gui.GuiButton getButton(){return null;} public static class Post extends ActionPerformedEvent {} public static class Pre extends ActionPerformedEvent {} } }
