package dev.warseals.trim;

import dev.warseals.data.ValorService;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;

/** Admin helper: a full enchanted diamond armor set with one trim, put straight on, plus the PvP loadout. */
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
            enchant(piece, "protection", 4, "unbreaking", 3, "mending", 1);
            p.getInventory().setItem(SLOTS[i], piece);
            if (old != null && !old.isEmpty()) ValorService.giveOrDrop(p, old);
        }
    }

    /**
     * Fills the 27 main inventory slots (not the hotbar) with the PvP loadout, laid out row by row.
     * Anything already in those slots that isn't the same kit item goes to free space or drops.
     */
    public static void loadout(Player p) {
        ItemStack[] rows = {
                // top row
                potion(PotionType.STRONG_STRENGTH), stack(Material.GOLDEN_APPLE, 64),
                enchant(new ItemStack(Material.TRIDENT), "riptide", 3, "unbreaking", 3, "mending", 1), null,
                enchant(new ItemStack(Material.DIAMOND_SWORD), "sharpness", 5, "unbreaking", 3, "fire_aspect", 2, "knockback", 1, "mending", 1, "looting", 3), null,
                enchant(new ItemStack(Material.DIAMOND_SPEAR), "lunge", 3, "unbreaking", 3, "sharpness", 5, "mending", 1),
                stack(Material.GOLDEN_APPLE, 64), new ItemStack(Material.WATER_BUCKET),
                // middle row
                potion(PotionType.STRONG_SWIFTNESS), stack(Material.COBWEB, 64), stack(Material.ENCHANTED_GOLDEN_APPLE, 8),
                enchant(new ItemStack(Material.MACE), "density", 5, "wind_burst", 2, "unbreaking", 3, "mending", 1),
                enchant(new ItemStack(Material.NETHERITE_PICKAXE), "efficiency", 5, "silk_touch", 1, "unbreaking", 3, "mending", 1),
                enchant(new ItemStack(Material.MACE), "breach", 4, "unbreaking", 3, "mending", 1),
                enchant(new ItemStack(Material.DIAMOND_AXE), "sharpness", 5, "fortune", 3, "efficiency", 5, "unbreaking", 3, "mending", 1),
                stack(Material.COBWEB, 64), new ItemStack(Material.WATER_BUCKET),
                // bottom row
                potion(PotionType.LONG_FIRE_RESISTANCE), stack(Material.ARROW, 64),
                enchant(new ItemStack(Material.BOW), "punch", 2, "infinity", 1, "power", 5, "unbreaking", 3, "mending", 1), null,
                enchant(new ItemStack(Material.DIAMOND_SWORD), "sharpness", 5, "unbreaking", 3, "fire_aspect", 2, "mending", 1, "looting", 3), null,
                enchant(new ItemStack(Material.CROSSBOW), "piercing", 3, "multishot", 1, "unbreaking", 3, "mending", 1, "quick_charge", 3),
                stack(Material.COOKED_BEEF, 64), new ItemStack(Material.WATER_BUCKET),
        };
        java.util.List<ItemStack> displaced = new java.util.ArrayList<>();
        for (int i = 0; i < rows.length; i++) {
            int slot = 9 + i;
            ItemStack old = p.getInventory().getItem(slot);
            ItemStack kit = rows[i];
            if (old != null && !old.isEmpty() && (kit == null || !old.isSimilar(kit))) displaced.add(old);
            p.getInventory().setItem(slot, kit);
        }
        for (ItemStack it : displaced) ValorService.giveOrDrop(p, it);
    }

    private static ItemStack stack(Material m, int n) { return new ItemStack(m, n); }

    private static ItemStack potion(PotionType type) {
        ItemStack it = new ItemStack(Material.POTION);
        PotionMeta meta = (PotionMeta) it.getItemMeta();
        meta.setBasePotionType(type);
        it.setItemMeta(meta);
        return it;
    }

    /** Adds enchantments given as id, level pairs (vanilla ids, e.g. "sharpness", 5), ignoring the usual limits. */
    private static ItemStack enchant(ItemStack it, Object... pairs) {
        ItemMeta meta = it.getItemMeta();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            Enchantment e = Registry.ENCHANTMENT.get(NamespacedKey.minecraft((String) pairs[i]));
            if (e != null) meta.addEnchant(e, (Integer) pairs[i + 1], true);
        }
        it.setItemMeta(meta);
        return it;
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
