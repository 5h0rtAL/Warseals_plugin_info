package dev.warseals.secret;

import dev.warseals.Warseals;
import dev.warseals.item.ItemIds;
import dev.warseals.item.Keys;
import dev.warseals.item.Text;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemRarity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

/**
 * The secret blade, the only item the admin menu's corner gives. Its base is a vanilla netherite sword, so
 * the damage, attack cooldown and enchantment setup are the sword's. On a melee hit it also works like a
 * mace: Breach (armour is ignored) and Density (extra damage for each block fallen).
 */
public final class SecretBlade {
    public static final String ID = "gravebreaker";
    /** Extra damage per block the attacker has fallen. */
    static final double DENSITY_PER_BLOCK = 2.5;
    static final double DENSITY_CAP = 60;

    private final Warseals plugin;

    public SecretBlade(Warseals plugin) { this.plugin = plugin; }

    public static ItemStack create() {
        ItemStack stack = new ItemStack(Material.NETHERITE_SWORD);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Text.item("<gradient:#FFD23F:#B0B0B0:#4A4A50><bold>The Gravebreaker</bold></gradient>"));
        meta.lore(List.of(
                Text.item("<gray>Breach: <white>hits ignore armour."),
                Text.item("<gray>Density: <white>+" + DENSITY_PER_BLOCK + " damage per block fallen, up to " + (int) DENSITY_CAP + "."),
                Text.item("<dark_gray>Secret"),
                ItemIds.line(Material.NETHERITE_SWORD, ID)));
        meta.addEnchant(Enchantment.SHARPNESS, 5, true);
        meta.addEnchant(Enchantment.UNBREAKING, 3, true);
        meta.addEnchant(Enchantment.MENDING, 1, true);
        meta.addEnchant(Enchantment.LOOTING, 3, true);
        meta.setUnbreakable(true);
        meta.setRarity(ItemRarity.EPIC);
        meta.setEnchantmentGlintOverride(true);
        meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);
        meta.setItemModel(Keys.model(ID));
        meta.getPersistentDataContainer().set(Keys.SECRET, PersistentDataType.STRING, ID);
        meta.getPersistentDataContainer().set(Keys.ITEM_TAG, PersistentDataType.STRING, ID);
        stack.setItemMeta(meta);
        return stack;
    }

    public static boolean is(ItemStack stack) {
        return stack != null && stack.hasItemMeta()
                && ID.equals(stack.getItemMeta().getPersistentDataContainer().get(Keys.SECRET, PersistentDataType.STRING));
    }

    /**
     * Handles a melee hit made with the blade. Returns true when it took the hit, so the caller skips the normal
     * passives. The original hit is cancelled and replaced by an armour-ignoring hit of the same size plus Density.
     */
    public boolean onHit(EntityDamageByEntityEvent e, Player attacker, LivingEntity victim) {
        if (!is(attacker.getInventory().getItemInMainHand())) return false;
        double density = Math.min(DENSITY_CAP, Math.max(0, attacker.getFallDistance()) * DENSITY_PER_BLOCK);
        double total = e.getDamage() + density;
        e.setCancelled(true);
        plugin.combat().trueDamageExact(attacker, victim, total);
        victim.getWorld().playSound(victim.getLocation(), Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.4f, density > 0 ? 0.6f : 1.1f);
        plugin.fx().spokes(victim.getLocation().add(0, 1, 0), 1.2, 10, 0xFFD23F, 0x2A2A2A, 5);
        return true;
    }
}
