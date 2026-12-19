package dev.warseals.recipe;

import dev.warseals.config.SealsConfig;
import dev.warseals.item.SpecialItem;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Registers the crafting recipes defined under "recipes:" in config.yml. */
public final class Recipes {
    private final Plugin plugin;
    private final List<NamespacedKey> registered = new ArrayList<>();

    public Recipes(Plugin plugin) { this.plugin = plugin; }

    public void register(SealsConfig cfg) {
        unregister();
        ConfigurationSection root = cfg.recipes();
        if (root == null) return;
        for (String id : root.getKeys(false)) {
            ConfigurationSection r = root.getConfigurationSection(id);
            if (r == null || !r.getBoolean("enabled", true)) continue;
            Optional<SpecialItem> result = SpecialItem.parse(id);
            if (result.isEmpty()) { plugin.getLogger().warning("Unknown recipe result '" + id + "'"); continue; }
            try {
                NamespacedKey key = new NamespacedKey(plugin, id);
                ShapedRecipe recipe = new ShapedRecipe(key, result.get().create(Math.max(1, Math.min(64, r.getInt("amount", 1)))));
                List<String> shape = r.getStringList("shape");
                recipe.shape(shape.toArray(new String[0]));
                ConfigurationSection ing = r.getConfigurationSection("ingredients");
                if (ing == null) throw new IllegalArgumentException("missing ingredients");
                for (String k : ing.getKeys(false)) {
                    if (k.length() != 1) throw new IllegalArgumentException("ingredient key must be one letter: " + k);
                    recipe.setIngredient(k.charAt(0), choice(ing.getString(k)));
                }
                Bukkit.addRecipe(recipe);
                registered.add(key);
            } catch (IllegalArgumentException | IllegalStateException e) {
                plugin.getLogger().warning("Recipe '" + id + "' is invalid: " + e.getMessage());
            }
        }
        Bukkit.getOnlinePlayers().forEach(this::discover);
    }

    private static RecipeChoice choice(String spec) {
        if (spec == null) throw new IllegalArgumentException("empty ingredient");
        if (spec.toLowerCase(Locale.ROOT).startsWith("warseals:")) {
            SpecialItem item = SpecialItem.parse(spec.substring(9))
                    .orElseThrow(() -> new IllegalArgumentException("unknown Warseals item " + spec));
            return new RecipeChoice.ExactChoice(item.create(1));
        }
        Material m = Material.matchMaterial(spec);
        if (m == null || !m.isItem()) throw new IllegalArgumentException("unknown material " + spec);
        return new RecipeChoice.MaterialChoice(m);
    }

    public void unregister() {
        for (NamespacedKey k : registered) Bukkit.removeRecipe(k);
        registered.clear();
    }

    public void discover(Player p) { p.discoverRecipes(registered); }
}
