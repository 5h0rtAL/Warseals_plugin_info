package dev.warseals.item;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;

/** MiniMessage helpers; item text is never italic. */
public final class Text {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    public static final String PREFIX = "<dark_gray>[<gold>Warseals</gold>]</dark_gray> ";

    private Text() { }

    public static Component mm(String s) { return MM.deserialize(s); }
    public static Component msg(String s) { return MM.deserialize(PREFIX + s); }
    public static Component item(String s) { return MM.deserialize(s).decoration(TextDecoration.ITALIC, false); }
}
