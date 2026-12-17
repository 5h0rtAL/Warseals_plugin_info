package dev.warseals.mythic;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/** Keeps the claim book in plugins/Warseals/mythics.yml, so claims survive restarts. Saved on every change. */
public final class ClaimStore {
    private final Plugin plugin;
    private final File file;
    private ClaimBook book = new ClaimBook();

    public ClaimStore(Plugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "mythics.yml");
        load();
    }

    public ClaimBook book() { return book; }

    public void load() {
        if (!file.exists()) { book = new ClaimBook(); return; }
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        book = ClaimBook.load(toMap(y));
    }

    public void save() {
        YamlConfiguration y = new YamlConfiguration();
        y.options().setHeader(java.util.List.of(
                "Mythical Weapons claimed on this server. Use /mythical reset <weapon|all> instead of editing this by hand."));
        write(y, "", book.save());
        try {
            y.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Couldn't save mythics.yml: " + e.getMessage());
        }
    }

    private static Map<String, Object> toMap(ConfigurationSection s) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (String k : s.getKeys(false)) {
            Object v = s.get(k);
            out.put(k, v instanceof ConfigurationSection cs ? toMap(cs) : v);
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    private static void write(ConfigurationSection y, String prefix, Map<String, Object> m) {
        for (Map.Entry<String, Object> e : m.entrySet()) {
            String path = prefix.isEmpty() ? e.getKey() : prefix + "." + e.getKey();
            if (e.getValue() instanceof Map<?, ?> inner) {
                if (inner.isEmpty()) y.createSection(path);
                else write(y, path, (Map<String, Object>) inner);
            } else {
                y.set(path, e.getValue());
            }
        }
    }
}
