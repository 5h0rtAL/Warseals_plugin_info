package dev.warseals.mythic;

import dev.warseals.fx.Particles;
import dev.warseals.Warseals;
import dev.warseals.combat.CombatService;
import dev.warseals.combat.StatusService;
import dev.warseals.fx.Fx;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** The six Mythical Weapon abilities. Each returns false when it found nothing to act on (no cooldown is spent). */
final class MythicAbilities {
    private final Warseals plugin;

    MythicAbilities(Warseals plugin) { this.plugin = plugin; }

    private double num(MythicWeapon w, String key, double def) { return plugin.cfg().mythicNum(w.id(), key, def); }
    private double dmg(MythicWeapon w, String key, double def) { return num(w, key, def) * plugin.cfg().mythicGlobal("ability-damage-multiplier", 1); }
    private CombatService combat() { return plugin.combat(); }
    private Fx fx() { return plugin.fx(); }

    private void hurt(Player p, LivingEntity t, double amount) { combat().damageExact(p, t, amount, DamageType.MAGIC); }

    /** The enemy under the crosshair within range, if any. */
    LivingEntity target(Player p, double range) {
        RayTraceResult r = p.getWorld().rayTraceEntities(p.getEyeLocation(), p.getEyeLocation().getDirection(), range, 0.6,
                e -> e != p && e instanceof LivingEntity le && !le.isDead() && combat().canHarm(p, le));
        if (r == null || !(r.getHitEntity() instanceof LivingEntity le)) return null;
        RayTraceResult wall = p.getWorld().rayTraceBlocks(p.getEyeLocation(), p.getEyeLocation().getDirection(),
                p.getEyeLocation().distance(le.getEyeLocation()), FluidCollisionMode.NEVER, true);
        return wall == null ? le : null;
    }

    private static Vector flat(Vector v) {
        Vector f = v.clone().setY(0);
        return f.lengthSquared() < 1e-6 ? new Vector(1, 0, 0) : f.normalize();
    }

    // ------------------------------------------------------------------ Pyrebrand: Pyre Wave

    boolean pyreWave(Player p) {
        MythicWeapon w = MythicWeapon.EMBERFALL;
        double range = num(w, "wave-range", 8), half = Math.toRadians(num(w, "wave-angle", 50)), damage = dmg(w, "wave-damage", 6);
        int burn = (int) (num(w, "wave-burn-seconds", 4) * 20);
        Location origin = p.getLocation();
        Vector dir = flat(origin.getDirection());
        World world = p.getWorld();
        for (LivingEntity t : combat().enemiesNear(p, origin, range)) {
            Vector to = flat(t.getLocation().toVector().subtract(origin.toVector()));
            if (to.angle(dir) > half) continue;
            hurt(p, t, damage);
            t.setFireTicks(Math.max(t.getFireTicks(), 100));
        }
        // the visible wave: rings of flame rolling outward
        fx().animate(10, step -> {
            double d = range * (step + 1) / 10.0;
            for (double a = -half; a <= half; a += Math.toRadians(8)) {
                Vector v = dir.clone().rotateAroundY(a).multiply(d);
                Location at = origin.clone().add(v).add(0, 0.4, 0);
                Particles.spawn(world, Particle.FLAME, at, 2, 0.15, 0.25, 0.15, 0.02);
                if (step % 3 == 0) Particles.spawn(world, Particle.LAVA, at, 1, 0.1, 0.1, 0.1, 0);
            }
        });
        // burning ground along the middle of the cone
        long until = plugin.status().now() + burn;
        for (double d = 2; d <= range; d += 2.5) {
            Location at = origin.clone().add(dir.clone().multiply(d));
            plugin.status().addField(new StatusService.Field(p.getUniqueId(), at, 1.6, 2, until, Particle.FLAME, null, 60, 0));
        }
        world.playSound(origin, Sound.ENTITY_BLAZE_SHOOT, 1.2f, 0.7f);
        world.playSound(origin, Sound.ITEM_FIRECHARGE_USE, 1f, 0.6f);
        return true;
    }

    // ------------------------------------------------------------------ Tempest: Stormcall

    boolean stormcall(Player p) {
        MythicWeapon w = MythicWeapon.SKYREND;
        LivingEntity first = target(p, num(w, "first-range", 20));
        if (first == null) return false;
        int max = (int) num(w, "chain-targets", 5);
        double hop = num(w, "chain-range", 8), damage = dmg(w, "chain-damage", 5);
        int rgb = w.seal().color().value();
        Set<UUID> hit = new HashSet<>();
        List<LivingEntity> chain = new ArrayList<>();
        LivingEntity cur = first;
        while (cur != null && chain.size() < max) {
            chain.add(cur);
            hit.add(cur.getUniqueId());
            LivingEntity next = null;
            double best = Double.MAX_VALUE;
            for (LivingEntity e : combat().enemiesNear(p, cur.getLocation(), hop)) {
                if (hit.contains(e.getUniqueId())) continue;
                double d = e.getLocation().distanceSquared(cur.getLocation());
                if (d < best) { best = d; next = e; }
            }
            cur = next;
        }
        Location from = p.getEyeLocation();
        for (int i = 0; i < chain.size(); i++) {
            LivingEntity t = chain.get(i);
            Location src = i == 0 ? from : chain.get(i - 1).getEyeLocation();
            int delay = i * 3;
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (t.isDead()) return;
                fx().bolt(src, t.getEyeLocation(), rgb);
                t.getWorld().strikeLightningEffect(t.getLocation());
                Particles.spawn(t.getWorld(), Particle.ELECTRIC_SPARK, t.getLocation().add(0, 1, 0), 30, 0.4, 0.6, 0.4, 0.2);
                fx().spokes(t.getLocation().add(0, 1, 0), 0.9, 8, 0xFFFFFF, rgb, 4);
                hurt(p, t, damage);
            }, delay);
        }
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_TRIDENT_THUNDER, 1.2f, 1.1f);
        return true;
    }

    // ------------------------------------------------------------------ Bloodtithe: Reaping

    boolean reaping(Player p) {
        MythicWeapon w = MythicWeapon.TITHEREAPER;
        double radius = num(w, "reap-radius", 5), damage = dmg(w, "reap-damage", 5), heal = num(w, "reap-heal", 0.5);
        double total = 0;
        for (LivingEntity t : combat().enemiesNear(p, p.getLocation(), radius)) {
            hurt(p, t, damage);
            total += damage;
            Particles.spawn(t.getWorld(), Particle.DAMAGE_INDICATOR, t.getLocation().add(0, 1, 0), 6, 0.3, 0.4, 0.3, 0.1);
        }
        if (total > 0) {
            double max = p.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue();
            p.setHealth(Math.min(max, p.getHealth() + total * heal));
            Particles.spawn(p.getWorld(), Particle.HEART, p.getLocation().add(0, 2, 0), 4, 0.4, 0.2, 0.4, 0);
        }
        Location c = p.getLocation().add(0, 1, 0);
        int rgb = w.seal().color().value();
        fx().animate(8, step -> {
            double a0 = step * Math.PI / 4;
            for (int k = 0; k < 6; k++) {
                double a = a0 + k * Math.PI / 24;
                Location at = c.clone().add(Math.cos(a) * radius * 0.8, 0, Math.sin(a) * radius * 0.8);
                Particles.spawn(c.getWorld(), Particle.SWEEP_ATTACK, at, 1, 0, 0, 0, 0);
                Particles.spawn(c.getWorld(), Particle.DUST, at, 3, 0.2, 0.2, 0.2, 0, Fx.dust(rgb, 1.4f));
            }
        });
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.2f, 0.6f);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 1.5f, 1.2f);
        return true;
    }

    // ------------------------------------------------------------------ Giantsblood: Earthsplitter

    boolean earthsplitter(Player p) {
        MythicWeapon w = MythicWeapon.WORLDBREAKER;
        double length = num(w, "fissure-length", 12), width = num(w, "fissure-width", 1.6);
        double damage = dmg(w, "fissure-damage", 6), launch = num(w, "fissure-launch", 0.9);
        Location origin = p.getLocation();
        Vector dir = flat(origin.getDirection());
        World world = p.getWorld();
        Set<UUID> hit = new HashSet<>();
        int steps = (int) Math.ceil(length);
        fx().animate(steps, step -> {
            Location at = origin.clone().add(dir.clone().multiply(step + 1));
            Block ground = world.getBlockAt(at.getBlockX(), at.getBlockY() - 1, at.getBlockZ());
            Material m = ground.getType().isSolid() ? ground.getType() : Material.DIRT;
            Particles.spawn(world, Particle.BLOCK, at.clone().add(0, 0.2, 0), 30, 0.5, 0.2, 0.5, 0.1, m.createBlockData());
            Particles.spawn(world, Particle.DUST, at.clone().add(0, 0.1, 0), 6, 0.4, 0.05, 0.4, 0, Fx.dust(w.seal().color().value(), 1.8f));
            if (step % 2 == 0) world.playSound(at, Sound.BLOCK_DEEPSLATE_BREAK, 1f, 0.5f);
            for (LivingEntity t : combat().enemiesNear(p, at, width)) {
                if (!hit.add(t.getUniqueId())) continue;
                hurt(p, t, damage);
                combat().launch(t, new Vector(0, launch, 0).add(dir.clone().multiply(0.3)));
            }
        });
        world.playSound(origin, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.4f, 0.7f);
        return true;
    }

    // ------------------------------------------------------------------ Nightshroud: Shadowstep

    boolean shadowstep(Player p, MythicPowers powers) {
        MythicWeapon w = MythicWeapon.DUSKFANG;
        LivingEntity t = target(p, num(w, "step-range", 20));
        if (t == null) return false;
        Vector facing = flat(t.getLocation().getDirection());
        Location behind = t.getLocation().clone().subtract(facing.clone().multiply(1.3));
        if (!behind.getBlock().isPassable() || !behind.clone().add(0, 1, 0).getBlock().isPassable()) {
            behind = t.getLocation().clone().add(facing.clone().multiply(1.3)); // no room behind: arrive in front instead
        }
        Vector look = t.getLocation().toVector().subtract(behind.toVector());
        behind.setDirection(look.lengthSquared() < 1e-6 ? facing : look);
        Location from = p.getLocation();
        Particles.spawn(from.getWorld(), Particle.REVERSE_PORTAL, from.clone().add(0, 1, 0), 60, 0.3, 0.6, 0.3, 0.05);
        Particles.spawn(from.getWorld(), Particle.SQUID_INK, from.clone().add(0, 1, 0), 15, 0.3, 0.5, 0.3, 0.02);
        p.teleport(behind);
        p.setFallDistance(0);
        Particles.spawn(behind.getWorld(), Particle.REVERSE_PORTAL, behind.clone().add(0, 1, 0), 60, 0.3, 0.6, 0.3, 0.05);
        fx().spokes(behind.clone().add(0, 1, 0), 1.2, 10, 0xC9A0FF, 0x1A0A2E, 5);
        int invis = (int) (num(w, "invis-seconds", 3) * 20);
        p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, invis, 0, false, false, true));
        powers.armCrit(p, num(w, "crit-window", 3));
        behind.getWorld().playSound(behind, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.6f);
        return true;
    }

    // ------------------------------------------------------------------ Winterbound: Absolute Zero

    boolean absoluteZero(Player p) {
        MythicWeapon w = MythicWeapon.HOARFANG;
        double radius = num(w, "zero-radius", 6), dps = dmg(w, "zero-dps", 1), shatter = dmg(w, "shatter-damage", 6);
        int ticks = (int) (num(w, "zero-seconds", 5) * 20);
        Location center = p.getLocation();
        World world = center.getWorld();
        int pulses = Math.max(1, ticks / 10);
        world.playSound(center, Sound.ENTITY_PLAYER_HURT_FREEZE, 1.2f, 0.6f);
        world.playSound(center, Sound.ITEM_ELYTRA_FLYING, 0.6f, 1.6f);
        for (int i = 0; i < pulses; i++) {
            int pulse = i;
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (!p.isOnline()) return;
                Particles.spawn(world, Particle.SNOWFLAKE, center.clone().add(0, 1.5, 0), 80, radius * 0.6, 1.2, radius * 0.6, 0.02);
                Particles.spawn(world, Particle.WHITE_ASH, center.clone().add(0, 2, 0), 40, radius * 0.6, 1, radius * 0.6, 0);
                fx().ring(center.clone().add(0, 0.1, 0), radius, Fx.dust(0xBFEFFF, 1.5f));
                fx().spokes(center.clone().add(0, 0.3, 0), radius, 18, 0xFFFFFF, 0xBFEFFF, 8);
                for (LivingEntity t : combat().enemiesNear(p, center, radius)) {
                    t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 25, 1, false, true, true));
                    t.setFreezeTicks(Math.min(t.getMaxFreezeTicks() + 40, t.getFreezeTicks() + 30));
                    hurt(p, t, dps / 2);
                }
                if (pulse == pulses - 1) {
                    for (LivingEntity t : combat().enemiesNear(p, center, radius)) {
                        hurt(p, t, shatter);
                        Particles.spawn(world, Particle.BLOCK, t.getLocation().add(0, 1, 0), 40, 0.4, 0.6, 0.4, 0.1, Material.ICE.createBlockData());
                        world.playSound(t.getLocation(), Sound.BLOCK_GLASS_BREAK, 1.2f, 0.7f);
                    }
                }
            }, (long) i * 10 + 10);
        }
        return true;
    }

    /** Thrown Skyrend landing: lightning (looks only, no fire) and a small jolt around the impact. */
    void skyrendImpact(Player thrower, Location at) {
        World world = at.getWorld();
        world.strikeLightningEffect(at);
        Particles.spawn(world, Particle.ELECTRIC_SPARK, at.clone().add(0, 0.5, 0), 40, 0.6, 0.4, 0.6, 0.3);
        if (thrower == null) return;
        for (Entity e : world.getNearbyEntities(at, 2, 2, 2)) {
            if (e instanceof LivingEntity le && e != thrower && combat().canHarm(thrower, le)) hurt(thrower, le, 3);
        }
    }

    static Particle.DustOptions dust(int rgb) { return new Particle.DustOptions(Color.fromRGB(rgb), 1.4f); }
}
