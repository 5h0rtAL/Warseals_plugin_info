package dev.warseals.trim.ability;

import dev.warseals.Warseals;
import dev.warseals.ability.AbilityContext;
import dev.warseals.fx.Fx;
import dev.warseals.item.Keys;
import dev.warseals.trim.TrimContext;
import dev.warseals.trim.TrimType;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LargeFireball;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Rib, Wild, Bolt, Dune, Eye and Coast abilities. */
public final class OffenseAbilities {
    private OffenseAbilities() { }

    // ------------------------------------------------------------------ Rib: Ghast Bomb

    public static boolean ghastBomb(TrimContext c) {
        Player p = c.player();
        Vector dir = p.getEyeLocation().getDirection();
        LargeFireball fb = p.launchProjectile(LargeFireball.class, dir.clone().multiply(c.stat("speed")));
        fb.setYield(0);
        fb.setIsIncendiary(false);
        fb.getPersistentDataContainer().set(Keys.GHAST_BOMB, PersistentDataType.BYTE, (byte) 1);
        c.fx().track(fb, 200);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_GHAST_SHOOT, 1.5f, 0.8f);
        return true;
    }

    /** The meteor landed: 4 hearts of armor-piercing damage to everyone in the radius. */
    public static void ghastBombHit(Warseals plugin, Entity bomb, Player shooter) {
        Location at = bomb.getLocation();
        double radius = plugin.cfg().trimStat(TrimType.RIB, "ability.radius");
        double damage = plugin.cfg().trimStat(TrimType.RIB, "ability.damage");
        at.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, at, 1);
        at.getWorld().spawnParticle(Particle.FLAME, at, 80, radius / 2, 0.6, radius / 2, 0.1);
        at.getWorld().spawnParticle(Particle.LAVA, at, 20, radius / 2, 0.3, radius / 2, 0);
        at.getWorld().playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 2f, 0.8f);
        plugin.fx().shockwave(at, radius * 1.2, TrimType.RIB.rgb(), 6);
        if (shooter == null) return;
        List<LivingEntity> hit = plugin.combat().enemiesNear(shooter, at, radius);
        for (LivingEntity e : hit) plugin.combat().trueDamageExact(shooter, e, damage);
        if (hit.isEmpty()) new AbilityContext(plugin, shooter, null, null, null).explainMiss("Ghast Bomb", at, radius);
    }

    // ------------------------------------------------------------------ Wild: Vine

    public static boolean vine(TrimContext c) {
        Player p = c.player();
        double range = c.stat("range");
        Location eye = p.getEyeLocation();
        RayTraceResult r = p.getWorld().rayTrace(eye, eye.getDirection(), range, FluidCollisionMode.NEVER, true, 0.5,
                e -> e instanceof LivingEntity && !e.equals(p)
                        && !(e instanceof Player pl && pl.getGameMode() == org.bukkit.GameMode.SPECTATOR));
        if (r == null) { c.fail("The vine found nothing to grab within " + (int) range + " blocks."); return false; }
        LivingEntity target = r.getHitEntity() instanceof LivingEntity le ? le : null;
        Location fixed = r.getHitPosition().toLocation(p.getWorld());
        if (target != null && c.combat().canHarm(p, target)) {
            c.combat().damageExact(p, target, c.stat("damage"), DamageType.PLAYER_ATTACK);
        }
        double speed = c.stat("pull-speed");
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_CAVE_VINES_PLACE, 1.5f, 0.7f);
        p.getWorld().playSound(fixed, Sound.ENTITY_FISHING_BOBBER_THROW, 1f, 0.6f);
        c.plugin().hits().noFall(p.getUniqueId(), 3);
        Particle.DustOptions green = Fx.dust(0x3F7F1F, 1.0f);
        c.repeat(1, t -> {
            Location to = target != null && target.isValid() ? target.getLocation().add(0, 0.5, 0) : fixed;
            if (!to.getWorld().equals(p.getWorld())) return false;
            Vector d = to.toVector().subtract(p.getLocation().toVector());
            double dist = d.length();
            if (t % 2 == 0) {
                c.fx().line(p.getLocation().add(0, 1, 0), to, Particle.HAPPY_VILLAGER, 0.6);
                p.getWorld().spawnParticle(Particle.DUST, p.getLocation().add(0, 1, 0), 3, 0.2, 0.2, 0.2, 0, green);
            }
            if (dist < 1.8 || t > 40) {
                p.setVelocity(p.getVelocity().multiply(0.3));
                return false;
            }
            p.setVelocity(d.normalize().multiply(Math.min(speed, dist * 0.5)).add(new Vector(0, 0.06, 0)));
            p.setFallDistance(0);
            return true;
        });
        return true;
    }

    // ------------------------------------------------------------------ Bolt: Conduct

    public static boolean conduct(TrimContext c) {
        Player p = c.player();
        int ticks = 10;
        Vector dir = MobilityAbilities.flatLook(p);
        Vector step = dir.clone().multiply(c.stat("distance") / ticks);
        double damage = c.stat("damage");
        ItemDisplay spear = p.getWorld().spawn(spearSpot(p, dir), ItemDisplay.class, d -> {
            d.setItemStack(new ItemStack(Material.TRIDENT));
            d.setPersistent(false);
            d.setTeleportDuration(1);
            float yaw = (float) Math.atan2(-dir.getX(), dir.getZ());
            d.setTransformation(new Transformation(new Vector3f(),
                    new Quaternionf().rotateY(-yaw).rotateX((float) Math.toRadians(90)), new Vector3f(1.4f, 1.4f, 1.4f), new Quaternionf()));
        });
        c.fx().track(spear, ticks + 10);
        Set<UUID> struck = new HashSet<>();
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_TRIDENT_THUNDER, 1f, 1.2f);
        c.plugin().hits().noFall(p.getUniqueId(), 3);
        MobilityAbilities.drive(c, ticks, t -> step, t -> {
            Location tip = spearSpot(p, dir);
            spear.teleport(tip);
            p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, tip, 12, 0.3, 0.3, 0.3, 0.05);
            for (LivingEntity e : c.combat().enemiesNear(p, tip, 1.8)) strike(c, e, damage, struck);
            for (LivingEntity e : c.combat().enemiesNear(p, p.getLocation().add(0, 1, 0), 1.4)) strike(c, e, damage, struck);
            return true;
        });
        c.later(ticks + 1, spear::remove);
        return true;
    }

    private static void strike(TrimContext c, LivingEntity e, double damage, Set<UUID> struck) {
        if (!struck.add(e.getUniqueId())) return;
        e.getWorld().strikeLightningEffect(e.getLocation());
        c.combat().damageExact(c.player(), e, damage, DamageType.LIGHTNING_BOLT);
    }

    private static Location spearSpot(Player p, Vector dir) {
        Location l = p.getEyeLocation().subtract(0, 0.4, 0).add(dir.clone().multiply(1.6));
        l.setYaw(0);
        l.setPitch(0);
        return l;
    }

    // ------------------------------------------------------------------ Dune: Sand Slip

    public static boolean sandSlip(TrimContext c) {
        Player p = c.player();
        int ticks = 14;
        Vector step = MobilityAbilities.flatLook(p).multiply(c.stat("distance") / ticks);
        double damage = c.stat("damage");
        Set<UUID> struck = new HashSet<>();
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_SAND_BREAK, 1.5f, 0.6f);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_HUSK_AMBIENT, 0.6f, 1.6f);
        c.plugin().hits().noFall(p.getUniqueId(), 3);
        MobilityAbilities.drive(c, ticks, t -> step.clone().setY(-0.05), t -> {
            Location at = p.getLocation();
            at.getWorld().spawnParticle(Particle.BLOCK, at, 25, 0.5, 0.2, 0.5, Material.SAND.createBlockData());
            at.getWorld().spawnParticle(Particle.DUST_PLUME, at, 4, 0.3, 0.1, 0.3, 0.02);
            for (LivingEntity e : c.combat().enemiesNear(p, at.clone().add(0, 1, 0), 2.0)) {
                if (!struck.add(e.getUniqueId())) continue;
                c.combat().damageExact(p, e, damage, DamageType.PLAYER_ATTACK);
                e.getWorld().spawnParticle(Particle.BLOCK, e.getLocation().add(0, 1, 0), 20, 0.3, 0.5, 0.3, Material.SAND.createBlockData());
            }
            return true;
        });
        return true;
    }

    // ------------------------------------------------------------------ Eye: Eye Beam

    public static boolean eyeBeam(TrimContext c) {
        Player p = c.player();
        double range = c.stat("range");
        LivingEntity target = c.h().lookTarget(range);
        if (target == null) { c.fail("No enemy under your crosshair within " + (int) range + " blocks."); return false; }
        Vector facing = target.getLocation().getDirection().setY(0);
        if (facing.lengthSquared() < 1e-4) facing = new Vector(0, 0, 1);
        facing.normalize();
        Location behind = null;
        for (double back : new double[]{1.6, 1.0, 2.2}) {
            for (double up : new double[]{0, 1}) {
                Location l = target.getLocation().subtract(facing.clone().multiply(back)).add(0, up, 0);
                if (AbilityContext.safeSpot(l)) { behind = l; break; }
            }
            if (behind != null) break;
        }
        if (behind == null) { c.fail("No room behind " + target.getName() + "."); return false; }
        Location eyes = target.getEyeLocation();
        behind.setDirection(eyes.toVector().subtract(behind.clone().add(0, p.getEyeHeight(), 0).toVector()));
        p.getWorld().spawnParticle(Particle.REVERSE_PORTAL, p.getLocation().add(0, 1, 0), 40, 0.3, 0.6, 0.3, 0.05);
        p.teleport(behind);
        Location from = p.getEyeLocation();
        Location to = eyes.clone().subtract(0, 0.3, 0);
        c.fx().line(from, to, Particle.END_ROD, 0.25);
        Particle.DustOptions purple = Fx.dust(0x8A2BE2, 1.4f);
        Vector d = to.toVector().subtract(from.toVector());
        for (double s = 0; s <= d.length(); s += 0.3) {
            p.getWorld().spawnParticle(Particle.DUST, from.clone().add(d.clone().normalize().multiply(s)), 2, 0.05, 0.05, 0.05, 0, purple);
        }
        p.getWorld().playSound(behind, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.2f);
        p.getWorld().playSound(behind, Sound.ENTITY_GUARDIAN_ATTACK, 1.2f, 1.4f);
        c.combat().damageExact(p, target, c.stat("damage"), DamageType.PLAYER_ATTACK);
        return true;
    }

    // ------------------------------------------------------------------ Coast: Wave

    public static boolean wave(TrimContext c) {
        Player p = c.player();
        Location origin = p.getLocation();
        Vector dir = MobilityAbilities.flatLook(p);
        Vector side = new Vector(-dir.getZ(), 0, dir.getX());
        double length = c.stat("length"), half = c.stat("width") / 2;
        double base = c.stat("base-damage"), per = c.stat("damage-per-block"), kb = c.stat("knockback");
        Set<UUID> struck = new HashSet<>();
        p.getWorld().playSound(origin, Sound.ENTITY_GENERIC_SPLASH, 2f, 0.5f);
        p.getWorld().playSound(origin, Sound.ITEM_TRIDENT_RIPTIDE_3, 1.5f, 0.6f);
        c.repeat(1, t -> {
            double along = t + 1;
            if (along > length) return false;
            Location front = origin.clone().add(dir.clone().multiply(along));
            if (front.clone().add(0, 1, 0).getBlock().getType().isSolid() && front.clone().add(0, 2, 0).getBlock().getType().isSolid()) return false;
            double height = 1.2 + Math.min(1.8, along / 8);   // the wave builds as it rolls
            for (double s = -half; s <= half; s += 0.5) {
                Location col = front.clone().add(side.clone().multiply(s));
                for (double h = 0; h <= height; h += 0.5) {
                    col.getWorld().spawnParticle(Particle.SPLASH, col.clone().add(0, h, 0), 3, 0.15, 0.1, 0.15, 0.1);
                }
                col.getWorld().spawnParticle(Particle.FALLING_WATER, col.clone().add(0, height, 0), 2, 0.2, 0.1, 0.2, 0);
                col.getWorld().spawnParticle(Particle.BUBBLE_POP, col.clone().add(0, 0.3, 0), 1, 0.2, 0.1, 0.2, 0.02);
            }
            if (t % 4 == 0) front.getWorld().playSound(front, Sound.WEATHER_RAIN, 1.2f, 0.6f);
            for (LivingEntity e : c.combat().enemiesNear(p, front.clone().add(0, 1, 0), half + 2)) {
                Vector rel = e.getLocation().toVector().subtract(origin.toVector());
                double a = rel.dot(dir), lat = Math.abs(rel.dot(side)), dy = Math.abs(rel.getY());
                if (a < along - 1.5 || a > along + 1 || lat > half + 0.5 || dy > 3) continue;
                if (!struck.add(e.getUniqueId())) continue;
                c.combat().damageExact(p, e, base + per * Math.max(0, a), DamageType.PLAYER_ATTACK);
                c.combat().launch(e, dir.clone().multiply(kb).setY(0.4));
            }
            return true;
        });
        return true;
    }
}
