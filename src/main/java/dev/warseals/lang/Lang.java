package dev.warseals.lang;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Player-facing text for the newer features, from lang/en_us.yml in the plugin folder
 * (the copy bundled in the jar fills in any key the file is missing).
 */
public final class Lang {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final String PREFIX = "<dark_gray>[<gold>Warseals</gold>]</dark_gray> ";
    private static YamlConfiguration text = new YamlConfiguration();

    private Lang() { }

    public static void init(JavaPlugin plugin) {
        File file = new File(plugin.getDataFolder(), "lang/en_us.yml");
        if (!file.exists()) plugin.saveResource("lang/en_us.yml", false);
        YamlConfiguration loaded = YamlConfiguration.loadConfiguration(file);
        try (InputStream in = plugin.getResource("lang/en_us.yml")) {
            if (in != null) loaded.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8)));
        } catch (java.io.IOException e) {
            plugin.getLogger().warning("Couldn't read the bundled language file: " + e.getMessage());
        }
        text = loaded;
    }

    /** The raw MiniMessage string for a key (the key itself when it's missing everywhere). */
    public static String raw(String key) {
        String v = text.getString(key); // no explicit default here: that would skip the bundled copy's keys
        return v == null ? key : v;
    }

    public static List<String> rawList(String key) { return text.getStringList(key); }

    /** A string placeholder for get(): <name> becomes value (parsed as MiniMessage text, not tags). */
    public static TagResolver str(String name, String value) { return Placeholder.unparsed(name, value); }

    /** A component placeholder for get(), e.g. a coloured weapon name. */
    public static TagResolver comp(String name, Component value) { return Placeholder.component(name, value); }

    public static Component get(String key, TagResolver... tags) { return MM.deserialize(raw(key), tags); }

    /** For item names and lore: never italic unless the text asks for it. */
    public static Component item(String key, TagResolver... tags) { return get(key, tags).decoration(TextDecoration.ITALIC, false); }

    public static Component itemRaw(String miniMessage, TagResolver... tags) {
        return MM.deserialize(miniMessage, tags).decoration(TextDecoration.ITALIC, false);
    }

    public static List<Component> itemList(String key, TagResolver... tags) {
        List<Component> out = new ArrayList<>();
        for (String s : rawList(key)) out.add(itemRaw(s, tags));
        return out;
    }

    /** A chat message with the Warseals prefix. */
    public static Component msg(String key, TagResolver... tags) { return MM.deserialize(PREFIX + raw(key), tags); }
}
