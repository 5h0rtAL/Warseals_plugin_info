package dev.warseals.trim.ability;

import dev.warseals.Warseals;
import dev.warseals.item.Keys;
import dev.warseals.item.Text;
import dev.warseals.trim.TrimContext;
import dev.warseals.trim.TrimType;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Equippable;
import net.kyori.adventure.key.Key;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Vex: the chestplate grows elytra wings (glider + elytra look) but keeps its armor.
 * Punching while gliding boosts like a rocket, paid for with saturation, then health.
 * The chestplate is marked with when the wings end, so it is always put back.
 */
public final class Wings {
    private final Warseals plugin;
    private final Map<UUID, Long> until = new HashMap<>();
    private final Map<UUID, Long> lastBoost = new HashMap<>();

    public Wings(Warseals plugin) { this.plugin = plugin; }

    public boolean activate(TrimContext c) {
        Player p = c.player();
        PlayerInventory inv = p.getInventory();
        ItemStack chest = inv.getChestplate();
        if (chest == null || chest.isEmpty()) { c.fail("You need a chestplate to grow wings."); return false; }
        long end = System.currentTimeMillis() + (long) (c.stat("duration") * 1000);
        chest.setData(DataComponentTypes.GLIDER);
        chest.setData(DataComponentTypes.EQUIPPABLE, Equippable.equippable(EquipmentSlot.CHEST)
                .assetId(Key.key("minecraft", "elytra")).equipSound(Key.key("minecraft", "item.armor.equip_elytra")).build());
        chest.setData(DataComponentTypes.ITEM_MODEL, Key.key("minecraft", "elytra"));
        chest.editPersistentDataContainer(pdc -> pdc.set(Keys.WINGS, PersistentDataType.LONG, end));
        inv.setChestplate(chest);
        until.put(p.getUniqueId(), end);
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_ARMOR_EQUIP_ELYTRA, 1.5f, 1f);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_VEX_CHARGE, 1.2f, 1f);
        p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation().add(0, 1, 0), 30, 0.5, 0.5, 0.5, 0.05);
        p.setVelocity(p.getVelocity().setY(1.0));
        c.later(8, () -> { if (p.isOnline() && !p.isOnGround() && active(p)) p.setGliding(true); });
        plugin.abilities().notice(p, Text.mm("<#9EB3C7>Wings for " + (int) c.stat("duration") + "s. Punch to boost."));
        return true;
    }

    public boolean active(Player p) { return until.getOrDefault(p.getUniqueId(), 0L) > System.currentTimeMillis(); }

    /** A punch while gliding: a rocket boost, paid for with saturation, then health. */
    public void punch(Player p) {
        if (!active(p) || !p.isGliding()) return;
        long now = System.currentTimeMillis();
        if (now - lastBoost.getOrDefault(p.getUniqueId(), 0L) < 400) return;
        lastBoost.put(p.getUniqueId(), now);
        int power = (int) Math.max(0, plugin.cfg().trimStat(TrimType.VEX, "ability.boost-power"));
        p.getWorld().spawn(p.getLocation(), Firework.class, fw -> {
            FireworkMeta meta = fw.getFireworkMeta();
            meta.setPower(power);
            fw.setFireworkMeta(meta);
            fw.setAttachedTo(p);
        });
        float sat = p.getSaturation();
        if (sat > 0) {
            p.setSaturation((float) Math.max(0, sat - plugin.cfg().trimStat(TrimType.VEX, "ability.boost-saturation-cost")));
        } else {
            double cost = plugin.cfg().trimStat(TrimType.VEX, "ability.boost-health-cost");
            if (cost > 0) p.damage(cost, DamageSource.builder(DamageType.STARVE).build());
        }
    }

    public String hud(Player p, long now) {
        Long end = until.get(p.getUniqueId());
        if (end == null || end <= now) return null;
        return "<#9EB3C7>🪶 Wings " + (end - now + 999) / 1000 + "s";
    }

    /** Folds expired wings back into chestplates. */
    public void tick() {
        long now = System.currentTimeMillis();
        for (UUID id : until.keySet().toArray(new UUID[0])) {
            if (until.get(id) > now) continue;
            Player p = Bukkit.getPlayer(id);
            if (p != null) end(p); else until.remove(id);
        }
    }

    public void end(Player p) {
        boolean had = until.remove(p.getUniqueId()) != null;
        lastBoost.remove(p.getUniqueId());
        boolean stripped = stripAll(p.getInventory());
        ItemStack cursor = p.getItemOnCursor();
        if (isWinged(cursor)) { strip(cursor); p.setItemOnCursor(cursor); stripped = true; }
        if (had || stripped) {
            p.getWorld().playSound(p.getLocation(), Sound.ITEM_ARMOR_EQUIP_CHAIN, 1f, 0.8f);
            plugin.abilities().notice(p, Text.mm("<gray>Your wings fold back into your chestplate."));
        }
    }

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

    /** Puts back winged chestplates whose wings have already ended (e.g. ones left in a chest). */
    public static void stripExpired(Inventory inv) {
        long now = System.currentTimeMillis();
        ItemStack[] items = inv.getContents();
        for (int i = 0; i < items.length; i++) {
            if (!isWinged(items[i])) continue;
            Long end = items[i].getPersistentDataContainer().get(Keys.WINGS, PersistentDataType.LONG);
            if (end != null && end > now) continue;
            strip(items[i]);
            inv.setItem(i, items[i]);
        }
    }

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
