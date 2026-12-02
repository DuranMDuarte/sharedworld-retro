package net.minecraft.util.text;

public interface ITextComponent { String getUnformattedText(); String getFormattedText(); net.minecraft.util.text.Style getStyle(); ITextComponent appendSibling(ITextComponent c); }
