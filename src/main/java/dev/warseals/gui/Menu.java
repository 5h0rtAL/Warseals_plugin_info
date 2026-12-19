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
    private Consumer<InventoryClickEvent> ownInventoryShiftClick;
    private Consumer<org.bukkit.event.inventory.InventoryDragEvent> topDrag;

    public Menu(int rows, String title) {
        this(rows, Text.mm(title));
    }

    public Menu(int rows, Component title) {
        this.inventory = Bukkit.createInventory(this, rows * 9, title);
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

    /** Coloured glass around the edge, dark glass inside: fills only empty slots. */
    public void frame(Material border, Material inner) {
        int size = inventory.getSize(), rows = size / 9;
        ItemStack edge = icon(border, " "), fill = icon(inner, " ");
        for (int i = 0; i < size; i++) {
            if (inventory.getItem(i) != null) continue;
            int row = i / 9, col = i % 9;
            boolean onEdge = row == 0 || row == rows - 1 || col == 0 || col == 8;
            inventory.setItem(i, onEdge ? edge : fill);
        }
    }

    /** The stained glass pane closest to a colour. */
    public static Material pane(int rgb) {
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        Material[] panes = {Material.WHITE_STAINED_GLASS_PANE, Material.ORANGE_STAINED_GLASS_PANE, Material.MAGENTA_STAINED_GLASS_PANE,
                Material.LIGHT_BLUE_STAINED_GLASS_PANE, Material.YELLOW_STAINED_GLASS_PANE, Material.LIME_STAINED_GLASS_PANE,
                Material.PINK_STAINED_GLASS_PANE, Material.CYAN_STAINED_GLASS_PANE, Material.PURPLE_STAINED_GLASS_PANE,
                Material.BLUE_STAINED_GLASS_PANE, Material.BROWN_STAINED_GLASS_PANE, Material.GREEN_STAINED_GLASS_PANE,
                Material.RED_STAINED_GLASS_PANE};
        int[] colors = {0xF0F0F0, 0xF9801D, 0xC74EBD, 0x3AB3DA, 0xFED83D, 0x80C71F, 0xF38BAA, 0x169C9C, 0x8932B8,
                0x3C44AA, 0x835432, 0x5E7C16, 0xB02E26};
        Material best = panes[0];
        long bestD = Long.MAX_VALUE;
        for (int i = 0; i < panes.length; i++) {
            int cr = colors[i] >> 16 & 255, cg = colors[i] >> 8 & 255, cb = colors[i] & 255;
            long d = (long) (r - cr) * (r - cr) + (long) (g - cg) * (g - cg) + (long) (b - cb) * (b - cb);
            if (d < bestD) { bestD = d; best = panes[i]; }
        }
        return best;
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

    /**
     * Lets the viewer use their own inventory while this menu is open (pick items up, move them around).
     * A shift-click there goes to onShiftClick instead of moving the item, and a drag across this menu's
     * slots goes to onDrag; nothing ever lands in the menu itself.
     */
    public void allowOwnInventory(Consumer<InventoryClickEvent> onShiftClick, Consumer<org.bukkit.event.inventory.InventoryDragEvent> onDrag) {
        this.ownInventoryShiftClick = onShiftClick;
        this.topDrag = onDrag;
    }

    boolean allowsOwnInventory() { return ownInventoryShiftClick != null; }

    void handleOwnInventoryShiftClick(InventoryClickEvent e) { if (ownInventoryShiftClick != null) ownInventoryShiftClick.accept(e); }

    void handleTopDrag(org.bukkit.event.inventory.InventoryDragEvent e) { if (topDrag != null) topDrag.accept(e); }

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
