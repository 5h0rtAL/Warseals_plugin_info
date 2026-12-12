package dev.warseals.gui;

import dev.warseals.item.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** A chest-style menu. Every click inside it is cancelled; buttons get their own handlers. */
public class Menu implements InventoryHolder {
    private final Inventory inventory;
    private final Map<Integer, Consumer<InventoryClickEvent>> buttons = new HashMap<>();

    public Menu(int rows, String title) {
        this.inventory = Bukkit.createInventory(this, rows * 9, Text.mm(title));
    }

    @Override public Inventory getInventory() { return inventory; }

    public void set(int slot, ItemStack item) { inventory.setItem(slot, item); buttons.remove(slot); }

    public void button(int slot, ItemStack item, Consumer<InventoryClickEvent> onClick) {
        inventory.setItem(slot, item);
        buttons.put(slot, onClick);
    }

    public void fill(Material pane) {
        ItemStack filler = icon(pane, " ");
        for (int i = 0; i < inventory.getSize(); i++) if (inventory.getItem(i) == null) inventory.setItem(i, filler);
    }

    public void clear() { inventory.clear(); buttons.clear(); }

    public void open(Player p) { p.openInventory(inventory); }

    /** Runs update every second while this menu stays open for the player (live cooldowns). */
    public void live(org.bukkit.plugin.Plugin plugin, Player p, Runnable update) {
        new org.bukkit.scheduler.BukkitRunnable() {
            @Override public void run() {
                if (!p.isOnline() || p.getOpenInventory().getTopInventory().getHolder() != Menu.this) { cancel(); return; }
                update.run();
            }
        }.runTaskTimer(plugin, 20, 20);
    }

    void handle(InventoryClickEvent e) {
        Consumer<InventoryClickEvent> b = buttons.get(e.getRawSlot());
        if (b != null) b.accept(e);
    }

    // ------------------------------------------------------------------ item helpers

    public static ItemStack icon(Material m, String name, String... lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(Text.item(name));
        List<Component> l = new ArrayList<>();
        for (String s : lore) l.add(Text.item(s));
        meta.lore(l);
        meta.addItemFlags(ItemFlag.values());
        it.setItemMeta(meta);
        return it;
    }

    public static ItemStack glow(ItemStack it, boolean glow) {
        ItemMeta meta = it.getItemMeta();
        meta.setEnchantmentGlintOverride(glow);
        it.setItemMeta(meta);
        return it;
    }

    /** Copy of an item with extra lore lines appended. */
    public static ItemStack withLore(ItemStack base, String... extra) {
        ItemStack it = base.clone();
        ItemMeta meta = it.getItemMeta();
        List<Component> l = meta.hasLore() ? new ArrayList<>(meta.lore()) : new ArrayList<>();
        for (String s : extra) l.add(Text.item(s));
        meta.lore(l);
        it.setItemMeta(meta);
        return it;
    }
}
