package dev.warseals.trim.ability;

import dev.warseals.Warseals;
import dev.warseals.fx.Fx;
import dev.warseals.trim.TrimContext;
import dev.warseals.trim.TrimType;
import org.bukkit.Bukkit;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.PointedDripstone;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Shaper, Host, Tide, Ward and Silence abilities. */
public final class UtilityAbilities {
    private UtilityAbilities() { }

    // ------------------------------------------------------------------ Shaper: Earth Spikes

    private static final PointedDripstone.Thickness[] SPIKE = {
            PointedDripstone.Thickness.BASE, PointedDripstone.Thickness.MIDDLE, PointedDripstone.Thickness.TIP};

    /**
     * The ground cracks under every enemy nearby, then a stone spike bursts up from each crack:
     * damage and a launch upward. Whoever steps off the crack in time is spared.
     */
    public static boolean earthSpikes(TrimContext c) {
        Player p = c.player();
        double radius = c.stat("radius");
        List<LivingEntity> foes = c.combat().enemiesNear(p, p.getLocation(), radius);
        if (foes.isEmpty()) {
            c.h().explainMiss("Earth Spikes", p.getLocation(), radius);
            return false;
        }
        int warn = Math.max(1, c.ticks("warning"));
        double damage = c.stat("damage");
        double launch = c.stat("launch");
        List<Location> spots = new ArrayList<>();
        for (LivingEntity e : foes) spots.add(c.h().groundUnder(e));
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.8f, 0.5f);
        p.getWorld().spawnParticle(Particle.BLOCK, p.getLocation(), 40, 1.2, 0.1, 1.2, Material.STONE.createBlockData());
        c.fx().shockwave(p.getLocation(), radius, 0x9A9A9A, 8);
        c.repeat(2, t -> {
            if (t >= warn) return false;
            for (Location at : spots) {
                at.getWorld().spawnParticle(Particle.BLOCK, at.clone().add(0, 0.1, 0), 8, 0.4, 0.05, 0.4, Material.STONE.createBlockData());
                if (t % 6 == 0) at.getWorld().playSound(at, Sound.BLOCK_STONE_HIT, 1f, 0.6f);
            }
            return true;
        });
        Set<UUID> struck = new HashSet<>();
        c.later(warn, () -> {
            for (Location at : spots) {
                burst(c.plugin(), at);
                for (LivingEntity e : at.getNearbyLivingEntities(1.3, 2.5)) {
                    if (e.equals(p) || !c.combat().canHarm(p, e) || !struck.add(e.getUniqueId())) continue;
                    c.combat().damageExact(p, e, damage, DamageType.STALAGMITE);
                    Vector v = e.getVelocity();
                    e.setVelocity(new Vector(v.getX() * 0.3, launch, v.getZ() * 0.3));
                }
            }
            if (struck.isEmpty()) c.fail("Everyone stepped off the cracks in time.");
        });
        return true;
    }

    /** A stone spike rising out of the ground, then sinking back after a moment. */
    private static void burst(Warseals plugin, Location at) {
        at.getWorld().playSound(at, Sound.ENTITY_EVOKER_FANGS_ATTACK, 1.2f, 0.6f);
        at.getWorld().playSound(at, Sound.BLOCK_POINTED_DRIPSTONE_LAND, 1.5f, 0.7f);
        at.getWorld().spawnParticle(Particle.BLOCK, at.clone().add(0, 0.3, 0), 50, 0.5, 0.3, 0.5, Material.STONE.createBlockData());
        List<BlockDisplay> parts = new ArrayList<>();
        for (int i = 0; i < SPIKE.length; i++) {
            PointedDripstone data = (PointedDripstone) Material.POINTED_DRIPSTONE.createBlockData();
            data.setVerticalDirection(BlockFace.UP);
            data.setThickness(SPIKE[i]);
            float y = i;
            parts.add(at.getWorld().spawn(at.clone(), BlockDisplay.class, d -> {
                d.setBlock(data);
                d.setPersistent(false);
                d.setTransformation(spike(y - 3.2f));
            }));
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> move(parts, 0f, 3), 1);
        Bukkit.getScheduler().runTaskLater(plugin, () -> move(parts, -3.2f, 8), 30);
        Bukkit.getScheduler().runTaskLater(plugin, () -> parts.forEach(BlockDisplay::remove), 40);
    }

    private static void move(List<BlockDisplay> parts, float base, int ticks) {
        for (int i = 0; i < parts.size(); i++) {
            BlockDisplay d = parts.get(i);
            if (!d.isValid()) continue;
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(ticks);
            d.setTransformation(spike(base + i));
        }
    }

    private static Transformation spike(float y) {
        return new Transformation(new Vector3f(-1f, y, -1f), new AxisAngle4f(), new Vector3f(2f, 1f, 2f), new AxisAngle4f());
    }

    // ------------------------------------------------------------------ Host: Trap

    public static boolean trap(TrimContext c) {
        Player p = c.player();
        double radius = c.stat("radius");
        List<LivingEntity> foes = c.combat().enemiesNear(p, p.getLocation(), radius);
        if (foes.isEmpty()) {
            c.h().explainMiss("Trap", p.getLocation(), radius);
            return false;
        }
        int ticks = c.ticks("seconds");
        for (LivingEntity e : foes) {
            c.trims().trap(p, e, ticks);
            e.getWorld().spawnParticle(Particle.BLOCK, e.getLocation().add(0, 1, 0), 30, 0.4, 0.8, 0.4, Material.MUD.createBlockData());
        }
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_CHAIN_PLACE, 2f, 0.5f);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_EVOKER_PREPARE_ATTACK, 1f, 0.8f);
        c.fx().ring(p.getLocation().add(0, 0.1, 0), radius, Fx.dust(0x6B4A2F, 1.6f));
        c.fx().shockwave(p.getLocation(), radius, 0x8C6A4F, 6);
        return true;
    }

    // ------------------------------------------------------------------ Tide: Whirlpool

    public static boolean whirlpool(TrimContext c) {
        Player p = c.player();
        Location center = p.getLocation();
        double radius = c.stat("radius"), pull = c.stat("pull-speed"), dps = c.stat("damage-per-second");
        int ticks = c.ticks("seconds");
        p.getWorld().playSound(center, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 2f, 0.5f);
        p.getWorld().playSound(center, Sound.BLOCK_WATER_AMBIENT, 2f, 0.6f);
        c.repeat(1, t -> {
            if (t >= ticks) {
                // the whirlpool breaks: hurt and fling everyone in it
                for (LivingEntity e : c.combat().enemiesNear(p, center, radius + 1)) {
                    Vector away = e.getLocation().toVector().subtract(center.toVector()).setY(0);
                    if (away.lengthSquared() < 1e-4) away = new Vector(1, 0, 0);
                    c.combat().damageExact(p, e, c.stat("end-damage"), DamageType.PLAYER_ATTACK);
                    c.combat().launch(e, away.normalize().multiply(c.stat("end-knockback")).setY(0.7));
                }
                center.getWorld().spawnParticle(Particle.SPLASH, center, 200, radius / 2, 1, radius / 2, 0.5);
                c.fx().shockwave(center, radius, 0x3FA9F5, 6);
                center.getWorld().playSound(center, Sound.ENTITY_GENERIC_SPLASH, 2.5f, 0.6f);
                return false;
            }
            if (t % 2 == 0) {
                for (int i = 0; i < 30; i++) {
                    double r = radius * (i / 30.0);
                    double a = t * 0.35 + i * 0.6;
                    Location l = center.clone().add(Math.cos(a) * r, 0.2 + (1 - i / 30.0) * 1.5, Math.sin(a) * r);
                    center.getWorld().spawnParticle(i % 3 == 0 ? Particle.BUBBLE_POP : Particle.SPLASH, l, 1, 0, 0, 0, 0);
                }
                center.getWorld().spawnParticle(Particle.DOLPHIN, center, 10, radius / 3, 0.5, radius / 3, 0);
            }
            for (LivingEntity e : c.combat().enemiesNear(p, center, radius)) {
                Vector flat = center.toVector().subtract(e.getLocation().toVector()).setY(0);
                double dist = flat.length();
                Vector v = dist < 0.05 ? new Vector() : flat.clone().multiply(Math.min(pull, dist * 0.3) / dist);
                if (dist > 0.05) v.add(new Vector(-flat.getZ(), 0, flat.getX()).normalize().multiply(0.12)); // swirl
                v.setY(e.isOnGround() ? -0.08 : Math.max(e.getVelocity().getY(), -0.2));
                e.setVelocity(v);
                if (t % 20 == 0 && t > 0) c.combat().damageExact(p, e, dps, DamageType.DROWN);
            }
            return true;
        });
        return true;
    }

    // ------------------------------------------------------------------ Ward: Guard

    public static boolean guard(TrimContext c) {
        Player p = c.player();
        double radius = c.stat("radius"), kb = c.stat("knockback");
        for (LivingEntity e : c.combat().enemiesNear(p, p.getLocation(), radius)) {
            Vector away = e.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
            if (away.lengthSquared() < 1e-4) away = MobilityAbilities.flatLook(p);
            c.combat().launch(e, away.normalize().multiply(kb).setY(0.6));
        }
        int level = (int) c.stat("haste-level");
        if (level > 0) p.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, c.ticks("haste-seconds"), level - 1));
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_SHIELD_BLOCK, 1.5f, 0.6f);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_IRON_GOLEM_REPAIR, 1f, 0.8f);
        for (int i = 0; i < 3; i++) c.fx().ring(p.getLocation().add(0, 0.3 + i * 0.6, 0), radius * (0.5 + i * 0.25), Fx.dust(0x3B4A6B, 1.5f));
        c.fx().shockwave(p.getLocation(), radius, 0x6B8AC8, 6);
        c.fx().sphere(p.getLocation().add(0, 1, 0), 1.3, Fx.dust(0xA0B8E8, 1.1f), 50);
        return true;
    }

    // ------------------------------------------------------------------ Silence: Sonic Screech

    public static boolean sonicScreech(TrimContext c) {
        Player p = c.player();
        int ticks = c.ticks("duration");
        p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, ticks, 0, false, false, true));
        int str = (int) c.stat("strength-level"), spd = (int) c.stat("speed-level");
        if (str > 0) p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, ticks, str - 1, false, false, true));
        if (spd > 0) p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, ticks, spd - 1, false, false, true));
        p.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, ticks, 0, false, false, true));
        c.trims().screech(p, c.stat("duration"));
        double radius = c.stat("roar-radius");
        Location at = p.getLocation().add(0, 1, 0);
        p.getWorld().playSound(at, Sound.ENTITY_WARDEN_SONIC_BOOM, 2f, 1f);
        p.getWorld().playSound(at, Sound.ENTITY_WARDEN_ROAR, 1.5f, 1f);
        for (double r = 1; r <= radius; r += 1.5) {
            for (int i = 0; i < 12; i++) {
                double a = Math.PI * 2 * i / 12;
                at.getWorld().spawnParticle(Particle.SONIC_BOOM, at.clone().add(Math.cos(a) * r, 0, Math.sin(a) * r), 1);
            }
        }
        for (LivingEntity e : c.combat().enemiesNear(p, p.getLocation(), radius)) {
            // magic: ignores armor like a sonic boom, but is not scaled down by difficulty
            c.combat().damageExact(p, e, c.stat("roar-damage"), DamageType.MAGIC);
        }
        return true;
    }
}
