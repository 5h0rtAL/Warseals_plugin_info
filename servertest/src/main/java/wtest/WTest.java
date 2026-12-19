package wtest;

import dev.warseals.Warseals;
import dev.warseals.item.SpecialItem;
import dev.warseals.mythic.MythicWeapon;
import dev.warseals.secret.SecretBlade;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

/** Throwaway test harness for the Warseals PR: run "wtest" from the console. */
public final class WTest extends JavaPlugin {
    private int pass, fail;

    private void check(String what, boolean ok, Object detail) {
        if (ok) pass++; else fail++;
        getLogger().info((ok ? "PASS " : "FAIL ") + what + " -> " + detail);
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String l, String[] a) {
        Warseals ws = (Warseals) Bukkit.getPluginManager().getPlugin("Warseals");
        World w = Bukkit.getWorlds().get(0);
        Location at = new Location(w, 0.5, -60, 0.5);
        NamespacedKey tagKey = new NamespacedKey("warseals", "tag");

        // item data tag on freshly made items
        check("valor token item data tag", "valor_token".equals(SpecialItem.VALOR_TOKEN.create(1).getItemMeta().getPersistentDataContainer().get(tagKey, PersistentDataType.STRING)), "");
        check("gravebreaker item data tag", "gravebreaker".equals(SecretBlade.create().getItemMeta().getPersistentDataContainer().get(tagKey, PersistentDataType.STRING)), "");

        // entity tags on dropped real items
        ItemStack spare = ws.mythics().spare(MythicWeapon.EMBERFALL);
        check("emberfall item data tag", "emberfall".equals(spare.getItemMeta().getPersistentDataContainer().get(tagKey, PersistentDataType.STRING)), "");
        Item mythic = w.dropItem(at, spare);
        check("dropped Emberfall tags", mythic.getScoreboardTags().containsAll(List.of("warseals.item", "warseals.mythic", "warseals.emberfall")), mythic.getScoreboardTags());
        Item grave = w.dropItem(at, SecretBlade.create());
        check("dropped Gravebreaker tags", grave.getScoreboardTags().containsAll(List.of("warseals.item", "warseals.gravebreaker")), grave.getScoreboardTags());
        Item warheart = w.dropItem(at, SpecialItem.WARHEART.create(1));
        check("dropped Warheart tags", warheart.getScoreboardTags().containsAll(List.of("warseals.item", "warseals.warheart")), warheart.getScoreboardTags());
        Item plain = w.dropItem(at, new ItemStack(Material.DIAMOND));
        check("plain diamond has no warseals tags", plain.getScoreboardTags().stream().noneMatch(t -> t.startsWith("warseals.")), plain.getScoreboardTags());

        // recipe saving: write exactly what the editor's Save writes, then reload like it does
        NamespacedKey key = new NamespacedKey(ws, "valor_token");
        var cfg = ws.getConfig();
        cfg.set("recipes.valor_token", null);
        cfg.set("recipes.valor_token.enabled", true);
        cfg.set("recipes.valor_token.amount", 3);
        cfg.set("recipes.valor_token.shape", List.of("DG"));
        cfg.set("recipes.valor_token.ingredients.D", "DIRT");
        cfg.set("recipes.valor_token.ingredients.G", "GOLD_INGOT");
        ws.saveConfig();
        ws.reload();
        Recipe r = Bukkit.getRecipe(key);
        check("edited recipe registered", r instanceof ShapedRecipe, r);
        if (r instanceof ShapedRecipe sr) {
            check("edited recipe shape", List.of(sr.getShape()).equals(List.of("DG")), List.of(sr.getShape()));
            check("edited recipe makes 3", sr.getResult().getAmount() == 3 && SpecialItem.of(sr.getResult()).orElse(null) == SpecialItem.VALOR_TOKEN, sr.getResult());
        }
        ItemStack[] grid = new ItemStack[9];
        grid[4] = new ItemStack(Material.DIRT);
        grid[5] = new ItemStack(Material.GOLD_INGOT);
        ItemStack crafted = Bukkit.craftItemResult(grid, w).getResult();
        check("crafting dirt + gold ingot (moved to the middle row) gives 3 Valor Tokens",
                crafted != null && crafted.getAmount() == 3 && SpecialItem.of(crafted).orElse(null) == SpecialItem.VALOR_TOKEN, crafted);
        check("saved to config.yml on disk", org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(new java.io.File(ws.getDataFolder(), "config.yml")).getInt("recipes.valor_token.amount") == 3, "");

        // switching a recipe off (the list's right-click)
        ws.getConfig().set("recipes.valor_token.enabled", false);
        ws.saveConfig();
        ws.reload();
        check("switched-off recipe is gone", Bukkit.getRecipe(key) == null, Bukkit.getRecipe(key));

        // load-default path: the bundled defaults are still there after reloads
        var def = ws.getConfig().getDefaults() == null ? null : ws.getConfig().getDefaults().getConfigurationSection("recipes.valor_token");
        check("default recipe available for 'Load the default'", def != null && def.getStringList("shape").size() == 3, def == null ? null : def.getStringList("shape"));

        // an Altar recipe saved the editor's way
        cfg = ws.getConfig();
        cfg.set("altar-recipes.emberfall", null);
        cfg.set("altar-recipes.emberfall.enabled", true);
        cfg.set("altar-recipes.emberfall.shape", List.of("W.", "NB"));
        cfg.set("altar-recipes.emberfall.ingredients.W", "warseals:warheart");
        cfg.set("altar-recipes.emberfall.ingredients.N", "NETHERITE_INGOT");
        cfg.set("altar-recipes.emberfall.ingredients.B", "BLAZE_ROD");
        ws.saveConfig();
        ws.reload();
        var ar = ws.mythics().recipes().of(MythicWeapon.EMBERFALL);
        check("edited Altar recipe loads", ar.isPresent() && ar.get().shape().equals(List.of("W.", "NB")), ar.map(x -> x.shape() + " " + x.key()).orElse("missing"));

        getLogger().info("RESULT: " + pass + " passed, " + fail + " failed");
        return true;
    }
}
