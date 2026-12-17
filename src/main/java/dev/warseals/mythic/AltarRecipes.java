package dev.warseals.mythic;

import dev.warseals.item.SealItems;
import dev.warseals.item.SpecialItem;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;

/** The Altar's 4x4 Mythical Weapon recipes, read from altar-recipes: in config.yml. */
public final class AltarRecipes {
    public record AltarRecipe(MythicWeapon weapon, List<String> shape, Map<Character, String> key) { }

    private final List<AltarRecipe> recipes;

    private AltarRecipes(List<AltarRecipe> recipes) { this.recipes = recipes; }

    public List<AltarRecipe> all() { return recipes; }

    public Optional<AltarRecipe> of(MythicWeapon w) {
        return recipes.stream().filter(r -> r.weapon() == w).findFirst();
    }

    public static AltarRecipes load(ConfigurationSection root, Logger log) {
        List<AltarRecipe> out = new ArrayList<>();
        if (root == null) return new AltarRecipes(out);
        for (String id : root.getKeys(false)) {
            ConfigurationSection r = root.getConfigurationSection(id);
            Optional<MythicWeapon> w = MythicWeapon.parse(id);
            if (w.isEmpty()) { log.warning("altar-recipes: unknown weapon '" + id + "'"); continue; }
            if (r == null || !r.getBoolean("enabled", true)) continue;
            List<String> shape = r.getStringList("shape");
            ConfigurationSection ing = r.getConfigurationSection("ingredients");
            if (shape.isEmpty() || shape.size() > 4 || shape.stream().anyMatch(s -> s.length() > 4) || ing == null) {
                log.warning("altar-recipes." + id + ": the shape must be 1-4 rows of 1-4 slots, with ingredients");
                continue;
            }
            Map<Character, String> key = new HashMap<>();
            boolean ok = true;
            for (String k : ing.getKeys(false)) {
                String norm = normalize(ing.getString(k));
                if (k.length() != 1 || norm == null) {
                    log.warning("altar-recipes." + id + ": bad ingredient " + k + " = " + ing.getString(k));
                    ok = false;
                    continue;
                }
                key.put(k.charAt(0), norm);
            }
            for (String row : shape) for (char c : row.toCharArray()) {
                if (c != '.' && c != ' ' && !key.containsKey(c)) {
                    log.warning("altar-recipes." + id + ": symbol '" + c + "' has no ingredient");
                    ok = false;
                }
            }
            if (ok) out.add(new AltarRecipe(w.get(), List.copyOf(shape), Map.copyOf(key)));
        }
        return new AltarRecipes(out);
    }

    /** "FIRE_CHARGE" -> "minecraft:fire_charge", "warseals:warheart" stays; null when unknown. */
    static String normalize(String spec) {
        if (spec == null) return null;
        String s = spec.trim().toLowerCase(Locale.ROOT);
        if (s.startsWith("warseals:")) return SpecialItem.parse(s.substring(9)).isPresent() ? s : null;
        Material m = Material.matchMaterial(spec.trim());
        return m == null || !m.isItem() ? null : "minecraft:" + m.getKey().getKey();
    }

    /** The ingredient id of a stack in the grid; seals and Mythical Weapons never count as ingredients. */
    public static String ingredient(ItemStack it) {
        if (it == null || it.isEmpty()) return null;
        if (SealItems.isSeal(it) || MythicItems.isMythic(it)) return "invalid:" + it.getType().getKey().getKey();
        Optional<SpecialItem> sp = SpecialItem.of(it);
        if (sp.isPresent()) return "warseals:" + sp.get().id();
        return "minecraft:" + it.getType().getKey().getKey();
    }
}
