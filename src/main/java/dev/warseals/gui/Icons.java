package dev.warseals.gui;

import dev.warseals.item.Keys;
import dev.warseals.model.AbilitySlot;
import dev.warseals.model.SealType;
import dev.warseals.model.Tier;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** Display-only icons (never real seals, so nothing in a menu can be smuggled out as a seal). */
public final class Icons {
    private Icons() { }

    public static ItemStack seal(SealType type, Tier tier, String name, String... lore) {
        ItemStack it = Menu.icon(Material.AMETHYST_SHARD, name, lore);
        ItemMeta meta = it.getItemMeta();
        meta.setItemModel(Keys.model(type.id() + "_" + tier.id()));
        it.setItemMeta(meta);
        return it;
    }

    public static Material ability(SealType t, AbilitySlot slot) {
        boolean primary = slot == AbilitySlot.PRIMARY;
        return switch (t) {
            case PYREBRAND -> primary ? Material.BLAZE_POWDER : Material.FIRE_CHARGE;
            case TEMPEST -> primary ? Material.LIGHTNING_ROD : Material.END_ROD;
            case BLOODTITHE -> primary ? Material.REDSTONE : Material.NETHER_WART;
            case GIANTSBLOOD -> primary ? Material.MACE : Material.ANVIL;
            case NIGHTSHROUD -> primary ? Material.ENDER_PEARL : Material.ENDER_EYE;
            case WINTERBOUND -> primary ? Material.PACKED_ICE : Material.BLUE_ICE;
        };
    }

    public static Material passive(SealType t) {
        return switch (t) {
            case PYREBRAND -> Material.MAGMA_CREAM;
            case TEMPEST -> Material.FEATHER;
            case BLOODTITHE -> Material.FERMENTED_SPIDER_EYE;
            case GIANTSBLOOD -> Material.IRON_CHESTPLATE;
            case NIGHTSHROUD -> Material.PHANTOM_MEMBRANE;
            case WINTERBOUND -> Material.SNOWBALL;
        };
    }

    public static String colored(SealType t, String s) {
        String c = t.color().asHexString();
        return "<" + c + ">" + s + "</" + c + ">";
    }
}
