package dev.warseals.trim.ability;

import dev.warseals.fx.Particles;
import dev.warseals.Warseals;
import dev.warseals.item.Keys;
import dev.warseals.item.Text;
import dev.warseals.trim.TrimType;
import io.papermc.paper.datacomponent.DataComponentTypes;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Vex's perk: punch while gliding on an elytra (in combat) to boost like a rocket, paid for with saturation,
 * then health. Also cleans up chestplates still carrying the old Wings ability's elytra look.
 */
public final class Wings {
    private final Warseals plugin;
    private final Map<UUID, Long> lastBoost = new HashMap<>();
    private final Map<UUID, Long> lastHint = new HashMap<>();

    public Wings(Warseals plugin) { this.plugin = plugin; }

    private double num(String key, double def) { return plugin.cfg().perkNum(key, def); }

    /** A punch: a rocket boost if they are gliding on an elytra (and in combat, unless that rule is off). */
    public void punch(Player p) {
        if (!plugin.cfg().perk("vex") || !plugin.trims().has(p, TrimType.VEX) || !p.isGliding()) return;
        ItemStack chest = p.getInventory().getChestplate();
        if (chest == null || chest.isEmpty() || !chest.hasData(DataComponentTypes.GLIDER)) return;
        long now = System.currentTimeMillis();
        if (num("vex-boost-combat-only", 1) > 0 && !plugin.combat().isMarked(p)) {
            if (now - lastHint.getOrDefault(p.getUniqueId(), 0L) > 3000) {
                lastHint.put(p.getUniqueId(), now);
                plugin.abilities().notice(p, Text.mm("<#9EB3C7>Punch-boosting only works in combat. <gray>Use rockets for now."));
            }
            return;
        }
        if (now - lastBoost.getOrDefault(p.getUniqueId(), 0L) < (long) (num("vex-boost-delay", 0.4) * 1000)) return;
        lastBoost.put(p.getUniqueId(), now);
        int power = (int) Math.max(0, num("vex-boost-power", 1));
        p.getWorld().spawn(p.getLocation(), Firework.class, fw -> {
            FireworkMeta meta = fw.getFireworkMeta();
            meta.setPower(power);
            fw.setFireworkMeta(meta);
            fw.setAttachedTo(p);
        });
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_VEX_CHARGE, 0.8f, 1.4f);
        Particles.spawn(p.getWorld(), Particle.CLOUD, p.getLocation(), 6, 0.3, 0.3, 0.3, 0.02);
        float sat = p.getSaturation();
        if (sat > 0) {
            p.setSaturation((float) Math.max(0, sat - num("vex-boost-saturation-cost", 2)));
        } else {
            double cost = num("vex-boost-health-cost", 1);
            if (cost > 0) p.damage(cost, DamageSource.builder(DamageType.STARVE).build());
        }
    }

    public void end(Player p) {
        lastBoost.remove(p.getUniqueId());
        lastHint.remove(p.getUniqueId());
        stripAll(p.getInventory());
        ItemStack cursor = p.getItemOnCursor();
        if (isWinged(cursor)) { strip(cursor); p.setItemOnCursor(cursor); }
    }

    // ------------------------------------------------------------------ old Wings chestplates

    /** Puts every winged chestplate in an inventory back to normal. Returns true if any changed. */
    public static boolean stripAll(Inventory inv) {
        boolean any = false;
        ItemStack[] items = inv.getContents();
        for (int i = 0; i < items.length; i++) {
            if (!isWinged(items[i])) continue;
            strip(items[i]);
            inv.setItem(i, items[i]);
            any = true;
        }
        return any;
    }

    public static void stripExpired(Inventory inv) { stripAll(inv); }

    public static boolean isWinged(ItemStack it) {
        return it != null && !it.isEmpty() && it.getPersistentDataContainer().has(Keys.WINGS, PersistentDataType.LONG);
    }

    public static void strip(ItemStack it) {
        it.resetData(DataComponentTypes.GLIDER);
        it.resetData(DataComponentTypes.EQUIPPABLE);
        it.resetData(DataComponentTypes.ITEM_MODEL);
        it.editPersistentDataContainer(pdc -> pdc.remove(Keys.WINGS));
    }
}
