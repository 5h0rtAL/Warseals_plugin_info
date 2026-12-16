package dev.warseals.perk;

import dev.warseals.Warseals;
import dev.warseals.data.ValorService;
import dev.warseals.gui.DepositMenu;
import dev.warseals.gui.Menu;
import dev.warseals.item.Keys;
import dev.warseals.item.Text;
import dev.warseals.trim.TrimType;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Shaper's perk: the Exchange. Put any items with a value in the top rows, then pick an item from the bottom rows
 * to trade for it, worth the same. Values come from perks.exchange.values; what is left over is kept as credit.
 */
public final class Exchange {
    private static final int INFO = 31, CASH_IN = 35, CLOSE = 27;
    private static final Set<Integer> INPUTS = new HashSet<>();
    static { for (int i = 0; i < 27; i++) INPUTS.add(i); }

    private final Warseals plugin;

    public Exchange(Warseals plugin) { this.plugin = plugin; }

    public boolean allowed(Player p) {
        return plugin.cfg().perk("shaper") && plugin.trims().has(p, TrimType.SHAPER);
    }

    public void open(Player p) {
        if (!allowed(p)) {
            p.sendMessage(Text.msg("<gray>Only a Shaper can use the Exchange (wear a full Shaper trim set)."));
            return;
        }
        Map<Material, Integer> values = values();
        DepositMenu m = new DepositMenu(6, "<dark_gray>Shaper's Exchange", INPUTS);
        List<Material> shop = shop(values);
        for (int i = 0; i < Math.min(18, shop.size()); i++) {
            Material out = shop.get(i);
            int price = values.get(out);
            m.button(36 + i, Menu.icon(out, "<white>" + nice(out),
                    "<gray>Worth: <gold>" + price + " points",
                    "",
                    "<yellow>Click: <gray>trade for 1",
                    "<yellow>Shift-click: <gray>trade for as many as you can (up to a stack)"),
                    e -> buy(p, m, out, price, e));
        }
        m.button(CASH_IN, Menu.icon(Material.HOPPER, "<gold>Turn into credit",
                "<gray>Melt everything with a value above", "<gray>into credit, kept for next time."), e -> { cashIn(p, m); refresh(p, m); });
        m.button(CLOSE, Menu.icon(Material.BARRIER, "<red>Close", "<gray>Items you put in come back."), e -> p.closeInventory());
        refresh(p, m);
        m.onChange(() -> refresh(p, m));
        for (int i = 27; i < 36; i++) if (m.getInventory().getItem(i) == null) m.set(i, Menu.icon(Material.WHITE_STAINED_GLASS_PANE, " "));
        m.open(p);
        p.playSound(p.getLocation(), Sound.BLOCK_SMITHING_TABLE_USE, 0.7f, 1.2f);
    }

    private void refresh(Player p, DepositMenu m) {
        int deposited = 0;
        List<String> unknown = new ArrayList<>();
        Map<Material, Integer> values = values();
        for (ItemStack it : m.deposited()) {
            Integer v = valueOf(it, values);
            if (v == null) { if (!unknown.contains(nice(it.getType()))) unknown.add(nice(it.getType())); continue; }
            deposited += v * it.getAmount();
        }
        List<String> lore = new ArrayList<>();
        lore.add("<gray>Put items in the slots above.");
        lore.add("<gray>Value put in: <gold>" + deposited + " points");
        lore.add("<gray>Credit: <gold>" + credit(p) + " points");
        lore.add("<gray>Total to spend: <green>" + (deposited + credit(p)) + " points");
        if (!unknown.isEmpty()) {
            lore.add("");
            lore.add("<red>No value (you get these back): <gray>" + String.join(", ", unknown.subList(0, Math.min(4, unknown.size())))
                    + (unknown.size() > 4 ? "..." : ""));
        }
        m.set(INFO, Menu.icon(Material.SMITHING_TABLE, "<#E6E6E6><bold>Exchange", lore.toArray(String[]::new)));
    }

    /** Melts every valued item in the input slots into credit. */
    private void cashIn(Player p, DepositMenu m) {
        Map<Material, Integer> values = values();
        int gained = 0;
        for (int s = 0; s < 27; s++) {
            ItemStack it = m.getInventory().getItem(s);
            if (it == null || it.isEmpty()) continue;
            Integer v = valueOf(it, values);
            if (v == null) continue;
            gained += v * it.getAmount();
            m.getInventory().setItem(s, null);
        }
        if (gained > 0) setCredit(p, credit(p) + gained);
    }

    private void buy(Player p, DepositMenu m, Material out, int price, InventoryClickEvent e) {
        cashIn(p, m);
        long credit = credit(p);
        int want = e.isShiftClick() ? out.getMaxStackSize() : 1;
        int n = (int) Math.min(want, credit / price);
        if (n <= 0) {
            p.sendMessage(Text.msg("<red>Not enough value: " + nice(out) + " is worth " + price + ", you have " + credit + "."));
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1f);
            refresh(p, m);
            return;
        }
        setCredit(p, credit - (long) n * price);
        ValorService.giveOrDrop(p, new ItemStack(out, n));
        p.playSound(p.getLocation(), Sound.BLOCK_SMITHING_TABLE_USE, 0.8f, 1.4f);
        p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f, 1.2f);
        refresh(p, m);
    }

    // ------------------------------------------------------------------ values and credit

    /** The value of one of this item, or null when it has none (custom or enchanted items never do). */
    static Integer valueOf(ItemStack it, Map<Material, Integer> values) {
        if (it == null || it.isEmpty()) return null;
        Integer v = values.get(it.getType());
        if (v == null || !it.isSimilar(new ItemStack(it.getType()))) return null;
        return v;
    }

    public Map<Material, Integer> values() {
        Map<Material, Integer> out = new EnumMap<>(Material.class);
        ConfigurationSection sec = plugin.cfg().raw().getConfigurationSection("perks.exchange.values");
        if (sec == null) return out;
        for (String k : sec.getKeys(false)) {
            Material m = Material.matchMaterial(k);
            int v = sec.getInt(k);
            if (m != null && v > 0) out.put(m, v);
        }
        return out;
    }

    private List<Material> shop(Map<Material, Integer> values) {
        List<Material> out = new ArrayList<>();
        for (String s : plugin.cfg().raw().getStringList("perks.exchange.shop")) {
            Material m = Material.matchMaterial(s);
            if (m != null && values.containsKey(m) && !out.contains(m)) out.add(m);
        }
        return out;
    }

    public long credit(Player p) {
        return p.getPersistentDataContainer().getOrDefault(Keys.EXCHANGE_CREDIT, PersistentDataType.LONG, 0L);
    }

    private void setCredit(Player p, long v) {
        p.getPersistentDataContainer().set(Keys.EXCHANGE_CREDIT, PersistentDataType.LONG, Math.max(0, v));
    }

    static String nice(Material m) {
        String[] parts = m.name().toLowerCase(Locale.ROOT).split("_");
        StringBuilder sb = new StringBuilder();
        for (String s : parts) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(s.charAt(0))).append(s.substring(1));
        }
        return sb.toString();
    }
}
