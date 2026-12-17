package dev.warseals.trim.ability;

import dev.warseals.fx.Particles;
import dev.warseals.Warseals;
import dev.warseals.item.Keys;
import dev.warseals.trim.TrimContext;
import dev.warseals.trim.TrimType;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EvokerFangs;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Vex;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Vex: Vex Swarm. A line of evoker fangs bursts out of the ground toward where you look, and a swarm of vexes
 * is summoned to hunt your enemies for a while. They never turn on you, and every hit they land counts as yours.
 */
public final class VexSwarm {
    private final Warseals plugin;
    /** summoned vex -> its owner */
    private final Map<UUID, UUID> vexes = new HashMap<>();
    /** owner -> the enemy they aimed at when they cast */
    private final Map<UUID, UUID> focus = new HashMap<>();

    public VexSwarm(Warseals plugin) { this.plugin = plugin; }

    private double stat(String key) { return plugin.cfg().trimStat(TrimType.VEX, "ability." + key); }

    public boolean cast(TrimContext c) {
        Player p = c.player();
        LivingEntity aim = c.h().lookTarget(c.stat("range"));
        if (aim != null) focus.put(p.getUniqueId(), aim.getUniqueId()); else focus.remove(p.getUniqueId());
        // fangs toward the target, or straight ahead
        Vector dir = aim != null ? aim.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0) : MobilityAbilities.flatLook(p);
        if (dir.lengthSquared() < 1e-4) dir = MobilityAbilities.flatLook(p);
        dir.normalize();
        int fangs = (int) c.stat("fangs");
        Location start = p.getLocation();
        float yaw = (float) Math.toDegrees(Math.atan2(-dir.getX(), dir.getZ()));
        for (int i = 0; i < fangs; i++) {
            Location at = start.clone().add(dir.clone().multiply(1.5 + i * 1.25));
            int delay = i * 2;
            c.later(delay, () -> spawnFang(p, at, yaw));
        }
        // the swarm
        int n = (int) c.stat("vexes");
        int life = c.ticks("vex-seconds");
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            Location at = p.getLocation().add(Math.cos(a) * 1.2, 1.8, Math.sin(a) * 1.2);
            Vex v = p.getWorld().spawn(at, Vex.class, x -> {
                x.setPersistent(false);
                x.setLimitedLifetimeTicks(life);
                x.setLootTable(null);
                x.customName(net.kyori.adventure.text.Component.text(p.getName() + "'s Vex"));
                x.setCustomNameVisible(false);
                x.getPersistentDataContainer().set(Keys.VEX_MINION, PersistentDataType.STRING, p.getUniqueId().toString());
                if (x.getEquipment() != null) {
                    x.getEquipment().setItemInMainHand(new ItemStack(Material.IRON_SWORD));
                    x.getEquipment().setItemInMainHandDropChance(0);
                }
            });
            vexes.put(v.getUniqueId(), p.getUniqueId());
        }
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_EVOKER_PREPARE_SUMMON, 1.5f, 1f);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_VEX_AMBIENT, 1.5f, 0.8f);
        Particles.spawn(p.getWorld(), Particle.WITCH, p.getLocation().add(0, 1.5, 0), 40, 0.8, 0.6, 0.8, 0.05);
        c.fx().spokes(p.getLocation().add(0, 1.5, 0), 1.2, 8, 0xB39DFF, 0x2A1A40, 5);
        retarget();
        return true;
    }

    private void spawnFang(Player p, Location at, float yaw) {
        if (!p.isOnline()) return;
        Location ground = groundAt(at);
        if (ground == null) return;
        ground.setYaw(yaw);
        p.getWorld().spawn(ground, EvokerFangs.class, f -> {
            f.setOwner(p);
            f.getPersistentDataContainer().set(Keys.VEX_FANG, PersistentDataType.STRING, p.getUniqueId().toString());
        });
    }

    /** The top of the ground near this spot (within a few blocks up or down), or null. */
    private static Location groundAt(Location at) {
        Location l = at.clone();
        l.setY(Math.floor(at.getY()) + 2);
        for (int i = 0; i < 6; i++) {
            if (l.clone().subtract(0, 1, 0).getBlock().getType().isSolid() && !l.getBlock().getType().isSolid()) return l;
            l.subtract(0, 1, 0);
        }
        return null;
    }

    // ------------------------------------------------------------------ swarm upkeep

    /** Every half second: point each vex at its owner's enemy. */
    public void retarget() {
        Iterator<Map.Entry<UUID, UUID>> it = vexes.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, UUID> en = it.next();
            Entity e = Bukkit.getEntity(en.getKey());
            Player owner = Bukkit.getPlayer(en.getValue());
            if (!(e instanceof Vex v) || !v.isValid() || v.isDead()) { it.remove(); continue; }
            if (owner == null || owner.isDead() || !owner.getWorld().equals(v.getWorld())) { v.remove(); it.remove(); continue; }
            LivingEntity t = v.getTarget();
            if (t == null || !t.isValid() || t.isDead() || !allowed(owner, t)) {
                t = pick(owner, v.getLocation());
                v.setTarget(t);
            }
            // a vex hovering right on its target strikes it (vanilla only charges from further away)
            if (t != null && t.getWorld().equals(v.getWorld())
                    && v.getLocation().distanceSquared(t.getLocation().add(0, t.getHeight() * 0.5, 0)) <= 2.6 * 2.6) {
                v.swingMainHand();
                onHit(v, t);
            }
            if (v.getTarget() == null && v.getLocation().distanceSquared(owner.getLocation()) > 36) {
                v.teleport(owner.getLocation().add(0, 2, 0));
            }
        }
    }

    private LivingEntity pick(Player owner, Location near) {
        UUID f = focus.get(owner.getUniqueId());
        if (f != null && Bukkit.getEntity(f) instanceof LivingEntity le && le.isValid() && !le.isDead()
                && le.getWorld().equals(near.getWorld()) && allowed(owner, le)) return le;
        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (LivingEntity le : plugin.combat().enemiesNear(owner, owner.getLocation(), stat("hunt-radius"))) {
            if (!allowed(owner, le)) continue;
            double d = le.getLocation().distanceSquared(near);
            if (d < bestD) { bestD = d; best = le; }
        }
        return best;
    }

    /** May one of this owner's vexes go after this entity? */
    public boolean allowed(Player owner, LivingEntity target) {
        if (target.equals(owner)) return false;
        if (ownerOf(target) != null) return false;           // another summoned vex
        if (target instanceof Player tp && (tp.getGameMode() == org.bukkit.GameMode.CREATIVE || tp.getGameMode() == org.bukkit.GameMode.SPECTATOR)) return false;
        return plugin.combat().canHarm(owner, target);
    }

    /** The owner of a summoned vex or fang, or null. */
    public static UUID ownerOf(Entity e) {
        String s = e.getPersistentDataContainer().get(Keys.VEX_MINION, PersistentDataType.STRING);
        if (s == null) s = e.getPersistentDataContainer().get(Keys.VEX_FANG, PersistentDataType.STRING);
        if (s == null) return null;
        try { return UUID.fromString(s); } catch (IllegalArgumentException ex) { return null; }
    }

    public static boolean isSummon(Entity e) { return ownerOf(e) != null; }

    /** When each vex (or each owner's fangs, per target) may hurt again: armor-piercing hits skip the usual hit delay. */
    private final Map<String, Long> nextHit = new HashMap<>();

    /** A summoned vex or fang hit something: the owner's armor-piercing damage instead of the mob's own. */
    public boolean onHit(Entity damager, LivingEntity victim) {
        UUID id = ownerOf(damager);
        if (id == null) return false;
        Player owner = Bukkit.getPlayer(id);
        if (owner == null || !allowed(owner, victim)) return true;
        boolean fang = damager instanceof EvokerFangs;
        String key = (fang ? id + ":fang" : damager.getUniqueId().toString()) + ":" + victim.getUniqueId();
        long now = System.currentTimeMillis();
        if (nextHit.getOrDefault(key, 0L) > now) return true;
        nextHit.put(key, now + (long) ((fang ? 1.0 : stat("vex-hit-delay")) * 1000));
        if (nextHit.size() > 500) nextHit.values().removeIf(t -> t < now);
        double dmg = fang ? stat("fang-damage") : stat("vex-damage");
        plugin.combat().damageExact(owner, victim, dmg, DamageType.MAGIC);
        return true;
    }

    /** Removes a player's swarm (death, logout, trim lost). */
    public void dismiss(Player p) {
        focus.remove(p.getUniqueId());
        Iterator<Map.Entry<UUID, UUID>> it = vexes.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, UUID> en = it.next();
            if (!en.getValue().equals(p.getUniqueId())) continue;
            Entity e = Bukkit.getEntity(en.getKey());
            if (e != null) {
                Particles.spawn(e.getWorld(), Particle.POOF, e.getLocation(), 6, 0.2, 0.2, 0.2, 0.02);
                e.remove();
            }
            it.remove();
        }
    }

    public int alive(Player p) {
        int n = 0;
        for (UUID o : vexes.values()) if (o.equals(p.getUniqueId())) n++;
        return n;
    }

    public void shutdown() {
        for (UUID id : vexes.keySet()) { Entity e = Bukkit.getEntity(id); if (e != null) e.remove(); }
        vexes.clear();
        focus.clear();
    }
}
