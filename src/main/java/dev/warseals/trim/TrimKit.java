package dev.warseals.trim;

import dev.warseals.data.ValorService;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;

/** Admin helper: a full diamond armor set with one trim, put straight on. */
public final class TrimKit {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final Material[] PIECES = {Material.DIAMOND_HELMET, Material.DIAMOND_CHESTPLATE, Material.DIAMOND_LEGGINGS, Material.DIAMOND_BOOTS};

    private TrimKit() { }

    /** Equips a trimmed diamond set; whatever armor was worn goes into the inventory (or drops). */
    public static void equip(Player p, TrimType type) {
        for (int i = 0; i < SLOTS.length; i++) {
            ItemStack old = p.getInventory().getItem(SLOTS[i]);
            ItemStack piece = new ItemStack(PIECES[i]);
            ArmorMeta meta = (ArmorMeta) piece.getItemMeta();
            meta.setTrim(new ArmorTrim(TrimMaterial.QUARTZ, type.pattern()));
            piece.setItemMeta(meta);
            p.getInventory().setItem(SLOTS[i], piece);
            if (old != null && !old.isEmpty()) ValorService.giveOrDrop(p, old);
        }
    }

    /** Removes the trim from every armor piece worn. */
    public static void strip(Player p) {
        for (EquipmentSlot slot : SLOTS) {
            ItemStack it = p.getInventory().getItem(slot);
            if (it == null || !(it.getItemMeta() instanceof ArmorMeta meta) || !meta.hasTrim()) continue;
            meta.setTrim(null);
            it.setItemMeta(meta);
            p.getInventory().setItem(slot, it);
        }
    }
}
