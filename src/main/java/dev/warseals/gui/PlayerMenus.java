package dev.warseals.gui;

import dev.warseals.Warseals;
import dev.warseals.item.SpecialItem;
import dev.warseals.item.Text;
import dev.warseals.model.AbilitySlot;
import dev.warseals.model.SealType;
import dev.warseals.model.Tier;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Locale;

/** The /seal menu and its sub-pages: Codex and Recipes. */
public final class PlayerMenus {
    private final Warseals plugin;

    public PlayerMenus(Warseals plugin) { this.plugin = plugin; }

    public void openMain(Player p) {
        SealType type = plugin.store().type(p);
        Tier tier = plugin.store().tier(p);
        int valor = plugin.store().valor(p);
        boolean tarnished = plugin.store().tarnished(p);
        Codex.Entry codex = Codex.of(type);
        Menu m = new Menu(5, "<dark_gray>Your Warseal");

        // Valor
        int max = plugin.cfg().valorRules().max();
        String valorEffect = valor <= 0 ? "<red>Tarnished: no passives or abilities."
                : valor <= 2 ? "<red>Weakened: abilities deal 25% less damage."
                : valor >= 8 ? "<green>Valiant: +10% damage, 10% shorter cooldowns." : "<gray>Steady: no bonus or penalty.";
        m.set(4, Menu.icon(tarnished ? Material.GRAY_DYE : Material.RED_DYE, "<red>❤ Valor: <white>" + valor + "<gray>/" + max,
                valorEffect, "", "<gray>Lose 1 when you die, gain 1 per worthy kill.",
                "<gray>At 0 your seal is Tarnished."));
        m.getInventory().getItem(4).setAmount(Math.max(1, valor));

        // Seal + abilities
        m.set(13, Icons.seal(type, tier, Icons.colored(type, "<bold>" + type.displayName()) + " <gray>" + tier.numeral(),
                "<gray>Rank: <white>" + tier.displayName(),
                tarnished ? "<red>Tarnished" : "<green>Bound to you",
                "", "<gray>Keep it in your <white>offhand</white> to use it."));
        m.set(11, abilityIcon(p, type, tier, AbilitySlot.PRIMARY, codex.primary(), true));
        m.set(15, abilityIcon(p, type, tier, AbilitySlot.SECONDARY, codex.secondary(), tier.atLeast(Tier.KNIGHT)));
        m.set(20, Menu.icon(Icons.passive(type), "<yellow>Passive", "<gray>" + codex.passive(), "",
                (tier == Tier.CHAMPION ? "<gold>" : "<dark_gray>") + codex.champion()));

        // Rank path
        m.set(22, Menu.icon(Material.EXPERIENCE_BOTTLE, "<gold>Rank Path",
                mark(tier, Tier.SQUIRE) + " Squire <dark_gray>— passive + " + type.abilityName(AbilitySlot.PRIMARY),
                mark(tier, Tier.KNIGHT) + " Knight <dark_gray>— unlocks " + type.abilityName(AbilitySlot.SECONDARY) + " (Accolade Scroll)",
                mark(tier, Tier.CHAMPION) + " Champion <dark_gray>— stronger everything (Champion's Writ)",
                "", "<gray>Conqueror's Embers drop from slaying", "<gray>foes with " + plugin.cfg().emberMinVictimValor() + "+ Valor."));

        // Battle status
        long mark = plugin.combat().markRemainingMillis(p);
        m.set(24, Menu.icon(mark > 0 ? Material.IRON_SWORD : Material.WOODEN_SWORD,
                mark > 0 ? "<gold>⚑ Battle Marked: " + ((mark + 999) / 1000) + "s" : "<green>Not in battle",
                "<gray>Logging out while Battle Marked", "<gray>counts as a death."));

        // Actions
        if (plugin.cfg().withdrawEnabled()) {
            m.button(29, Menu.icon(Material.PRISMARINE_CRYSTALS, "<aqua>Withdraw Valor",
                    "<gray>Turn Valor into tradeable Valor Tokens.", "",
                    "<yellow>Left-click: <white>withdraw 1", "<yellow>Shift-click: <white>withdraw all but 1"), e -> {
                plugin.valor().withdraw(p, e.isShiftClick() ? plugin.store().valor(p) - 1 : 1);
                openMain(p);
            });
        }
        m.button(31, Menu.icon(Material.BOOK, "<gold>Seal Codex", "<gray>Every seal and what it does."), e -> openCodex(p));
        m.button(33, Menu.icon(Material.CRAFTING_TABLE, "<gold>Recipes", "<gray>How to forge scrolls and writs."), e -> openRecipes(p));
        m.button(40, Menu.icon(Material.BARRIER, "<red>Close"), e -> p.closeInventory());
        m.fill(Material.BLACK_STAINED_GLASS_PANE);
        m.open(p);
    }

    private ItemStack abilityIcon(Player p, SealType type, Tier tier, AbilitySlot slot, String desc, boolean unlocked) {
        String key = slot == AbilitySlot.PRIMARY ? "[F]" : "[Shift+F]";
        if (!unlocked) {
            return Menu.icon(Material.GRAY_DYE, "<dark_gray>" + key + " " + type.abilityName(slot) + " (locked)",
                    "<gray>" + desc, "", "<red>Unlocks at Knight rank.");
        }
        long left = plugin.abilities().remainingMillis(p, slot);
        double cd = plugin.cfg().cooldownSeconds(type, slot, tier);
        return Menu.icon(Icons.ability(type, slot), Icons.colored(type, key + " " + type.abilityName(slot)),
                "<gray>" + desc, "",
                "<gray>Cooldown: <white>" + fmt(cd) + "s",
                left > 0 ? "<red>Ready in " + ((left + 999) / 1000) + "s" : "<green>Ready");
    }

    private static String mark(Tier cur, Tier step) { return cur.atLeast(step) ? "<green>✔<white>" : "<dark_gray>✘<gray>"; }
    private static String fmt(double d) { return d == Math.floor(d) ? String.valueOf((int) d) : String.format(Locale.ROOT, "%.1f", d); }

    // ------------------------------------------------------------------ codex

    public void openCodex(Player p) {
        Menu m = new Menu(3, "<dark_gray>Seal Codex");
        int[] slots = {10, 11, 12, 14, 15, 16};
        SealType[] types = SealType.values();
        for (int i = 0; i < types.length; i++) {
            SealType t = types[i];
            Codex.Entry c = Codex.of(t);
            m.set(slots[i], Icons.seal(t, Tier.CHAMPION, Icons.colored(t, "<bold>" + t.displayName()),
                    "<yellow>Passive: <gray>" + c.passive(),
                    "<yellow>[F] <gray>" + c.primary(),
                    "<yellow>[Shift+F] <gray>" + c.secondary(),
                    "<gold>" + c.champion(),
                    plugin.cfg().enabled(t) ? "" : "<red>Disabled on this server"));
        }
        m.button(22, Menu.icon(Material.ARROW, "<gray>Back"), e -> openMain(p));
        m.fill(Material.GRAY_STAINED_GLASS_PANE);
        m.open(p);
    }

    // ------------------------------------------------------------------ recipes

    public void openRecipes(Player p) {
        Menu m = new Menu(3, "<dark_gray>Warseals Recipes");
        String[] ids = {"accolade_scroll", "champions_writ", "pilgrims_writ", "writ_of_absolution"};
        int[] slots = {10, 12, 14, 16};
        for (int i = 0; i < ids.length; i++) {
            String id = ids[i];
            int slot = slots[i];
            SpecialItem.parse(id).ifPresent(item -> m.button(slot, Menu.withLore(item.create(1), "", "<yellow>Click to view recipe"),
                    e -> openRecipe(p, id)));
        }
        m.button(22, Menu.icon(Material.ARROW, "<gray>Back"), e -> openMain(p));
        m.fill(Material.GRAY_STAINED_GLASS_PANE);
        m.open(p);
    }

    public void openRecipe(Player p, String id) {
        Menu m = new Menu(5, "<dark_gray>Recipe");
        ConfigurationSection r = plugin.cfg().recipes() == null ? null : plugin.cfg().recipes().getConfigurationSection(id);
        int[] grid = {10, 11, 12, 19, 20, 21, 28, 29, 30};
        if (r == null || !r.getBoolean("enabled", true)) {
            m.set(22, Menu.icon(Material.BARRIER, "<red>This recipe is disabled on this server."));
        } else {
            List<String> shape = r.getStringList("shape");
            ConfigurationSection ing = r.getConfigurationSection("ingredients");
            for (int row = 0; row < Math.min(3, shape.size()); row++) {
                String line = shape.get(row);
                for (int col = 0; col < Math.min(3, line.length()); col++) {
                    char ch = line.charAt(col);
                    if (ch == ' ' || ing == null) continue;
                    ItemStack icon = ingredientIcon(ing.getString(String.valueOf(ch)));
                    if (icon != null) m.set(grid[row * 3 + col], icon);
                }
            }
            m.set(23, Menu.icon(Material.SPECTRAL_ARROW, "<gray>Craft in a crafting table"));
            SpecialItem.parse(id).ifPresent(item -> m.set(25, item.create(1)));
        }
        m.button(40, Menu.icon(Material.ARROW, "<gray>Back"), e -> openRecipes(p));
        m.fill(Material.GRAY_STAINED_GLASS_PANE);
        for (int s : grid) if (m.getInventory().getItem(s) != null && m.getInventory().getItem(s).getType() == Material.GRAY_STAINED_GLASS_PANE) m.set(s, null);
        m.open(p);
    }

    static ItemStack ingredientIcon(String spec) {
        if (spec == null) return null;
        if (spec.toLowerCase(Locale.ROOT).startsWith("warseals:")) {
            return SpecialItem.parse(spec.substring("warseals:".length())).map(s -> s.create(1)).orElse(null);
        }
        Material m = Material.matchMaterial(spec);
        return m == null || !m.isItem() ? null : new ItemStack(m);
    }

    public static void notAllowed(Player p) { p.sendMessage(Text.msg("<red>You don't have permission.")); }
}
