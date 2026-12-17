package dev.warseals.trim.ability;

import dev.warseals.fx.Particles;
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
import org.bukkit.entity.LargeFireball;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Rib, Wild, Bolt, Eye and Coast abilities. */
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
        Particles.spawn(at.getWorld(), Particle.EXPLOSION_EMITTER, at, 1);
        Particles.spawn(at.getWorld(), Particle.FLAME, at, 80, radius / 2, 0.6, radius / 2, 0.1);
        Particles.spawn(at.getWorld(), Particle.LAVA, at, 20, radius / 2, 0.3, radius / 2, 0);
        at.getWorld().playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 2f, 0.8f);
        plugin.fx().shockwave(at, radius * 1.2, TrimType.RIB.rgb(), 6);
        plugin.fx().spokes(at.clone().add(0, 0.3, 0), radius, 14, 0xFFE08A, 0x7A2A00, 7);
        plugin.fx().embers(at, radius, 50, 0xFFB040, 0x3A0A00, 20);
        if (shooter == null) return;
        List<LivingEntity> hit = plugin.combat().enemiesNear(shooter, at, radius);
        for (LivingEntity e : hit) plugin.combat().trueDamageExact(shooter, e, damage);
        if (hit.isEmpty()) new AbilityContext(plugin, shooter, null, null, null).explainMiss("Ghast Bomb", at, radius);
    }

    // ------------------------------------------------------------------ Wild: vine grapple (perk) and Tiger Bite

    /**
     * Wild's perk: shoot a vine. It damages the player it hits and pulls you to them, or pulls you to the block it hits.
     * Returns false when nothing was in reach.
     */
    public static boolean grapple(TrimContext c, double range, double damage, double speed) {
        Player p = c.player();
        Location eye = p.getEyeLocation();
        RayTraceResult r = p.getWorld().rayTrace(eye, eye.getDirection(), range, FluidCollisionMode.NEVER, true, 0.5,
                e -> e instanceof LivingEntity && !e.equals(p)
                        && !(e instanceof Player pl && pl.getGameMode() == org.bukkit.GameMode.SPECTATOR));
        if (r == null) { c.fail("The vine found nothing to grab within " + (int) range + " blocks."); return false; }
        LivingEntity target = r.getHitEntity() instanceof LivingEntity le ? le : null;
        Location fixed = r.getHitPosition().toLocation(p.getWorld());
        if (target != null && damage > 0 && c.combat().canHarm(p, target)) {
            c.combat().damageExact(p, target, damage, DamageType.PLAYER_ATTACK);
        }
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
                Particles.spawn(p.getWorld(), Particle.DUST, p.getLocation().add(0, 1, 0), 3, 0.2, 0.2, 0.2, 0, green);
            }
            if (dist < 1.8 || t > 60) {
                p.setVelocity(p.getVelocity().multiply(0.3));
                return false;
            }
            p.setVelocity(d.normalize().multiply(Math.min(speed, dist * 0.5)).add(new Vector(0, 0.06, 0)));
            p.setFallDistance(0);
            return true;
        });
        return true;
    }

    /**
     * Wild: Tiger Bite. Pounce at the enemy under your crosshair and sink your teeth in: armor-piercing damage,
     * bleeding and a short slow.
     */
    public static boolean tigerBite(TrimContext c) {
        Player p = c.player();
        double range = c.stat("range");
        LivingEntity target = c.h().lookTarget(range);
        if (target == null) { c.fail("No enemy under your crosshair within " + (int) range + " blocks."); return false; }
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 1.2f, 1.6f);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_CAT_HISS, 1.5f, 0.6f);
        c.plugin().hits().noFall(p.getUniqueId(), 3);
        Particle.DustOptions orange = Fx.dust(0xE07B1A, 1.3f), black = Fx.dust(0x1A1A1A, 1.3f);
        c.repeat(1, t -> {
            if (!p.isOnline() || p.isDead() || !target.isValid() || target.isDead() || !target.getWorld().equals(p.getWorld())) return false;
            Location to = target.getLocation().add(0, target.getHeight() * 0.5, 0);
            Vector d = to.toVector().subtract(p.getLocation().add(0, 0.9, 0).toVector());
            double dist = d.length();
            Particles.spawn(p.getWorld(), Particle.DUST, p.getLocation().add(0, 1, 0), 3, 0.25, 0.3, 0.25, 0, t % 2 == 0 ? orange : black);
            if (dist <= 2.3) {
                bite(c, target);
                p.setVelocity(d.normalize().multiply(-0.35).setY(0.25));
                return false;
            }
            if (t > 20) { c.fail(target.getName() + " got away."); return false; }
            p.setVelocity(d.normalize().multiply(Math.min(c.stat("pounce-speed"), dist * 0.6)).add(new Vector(0, t == 0 ? 0.35 : 0.04, 0)));
            p.setFallDistance(0);
            return true;
        });
        return true;
    }

    private static void bite(TrimContext c, LivingEntity target) {
        Player p = c.player();
        Location at = target.getLocation().add(0, target.getHeight() * 0.6, 0);
        c.combat().damageExact(p, target, c.stat("damage"), DamageType.PLAYER_ATTACK);
        int bleed = (int) c.stat("bleed-seconds");
        if (bleed > 0) c.status().addBleed(p, target, bleed, c.stat("bleed-damage-per-second"), 1);
        target.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SLOWNESS, c.ticks("slow-seconds"), 1));
        p.getWorld().playSound(at, Sound.ENTITY_FOX_BITE, 1.6f, 0.5f);
        p.getWorld().playSound(at, Sound.ENTITY_PLAYER_ATTACK_CRIT, 1.2f, 0.7f);
        p.getWorld().playSound(at, Sound.ENTITY_PANDA_BITE, 1.2f, 0.6f);
        // three claw slashes
        Vector look = MobilityAbilities.flatLook(p);
        Vector side = new Vector(-look.getZ(), 0, look.getX());
        Particle.DustOptions red = Fx.dust(0xB0102A, 1.2f), orange = Fx.dust(0xE07B1A, 1.0f);
        for (int k = -1; k <= 1; k++) {
            for (double s = -0.8; s <= 0.8; s += 0.1) {
                Location l = at.clone().add(side.clone().multiply(s + k * 0.25)).add(0, -s * 0.9, 0).subtract(look.clone().multiply(0.4));
                Particles.spawn(p.getWorld(), Particle.DUST, l, 1, 0, 0, 0, 0, k == 0 ? red : orange);
            }
        }
        Particles.spawn(p.getWorld(), Particle.CRIT, at, 25, 0.4, 0.4, 0.4, 0.3);
        c.fx().spokes(at.clone().add(0, 0.3, 0), 1.0, 8, 0xFFF0C0, 0xB0102A, 4);
        Particles.spawn(p.getWorld(), Particle.BLOCK, at, 20, 0.3, 0.3, 0.3, Material.REDSTONE_BLOCK.createBlockData());
    }

    // ------------------------------------------------------------------ Bolt: Conduct

    /**
     * Dash forward behind a spear made of lightning. The spear jolts ahead of you in bursts; everyone it or you
     * pass through is struck by lightning.
     */
    public static boolean conduct(TrimContext c) {
        Player p = c.player();
        int ticks = Math.max(4, c.ticks("dash-seconds"));
        Vector dir = MobilityAbilities.flatLook(p);
        Vector step = dir.clone().multiply(c.stat("distance") / ticks);
        double damage = c.stat("damage");
        Set<UUID> struck = new HashSet<>();
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_TRIDENT_THUNDER, 1f, 1.3f);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 1.2f, 1.6f);
        c.plugin().hits().noFall(p.getUniqueId(), 3);
        MobilityAbilities.drive(c, ticks, t -> step, t -> {
            // the spear jolts: it surges ahead, snaps back, surges again
            double lead = 1.8 + (t % 3 == 0 ? 1.4 : t % 3 == 1 ? 0.7 : 0.2);
            Location tip = p.getEyeLocation().subtract(0, 0.45, 0).add(dir.clone().multiply(lead));
            drawSpear(c, tip, dir);
            if (t % 2 == 0) p.getWorld().playSound(tip, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.35f, 2f);
            for (LivingEntity e : c.combat().enemiesNear(p, tip, 2.0)) strike(c, e, damage, struck);
            for (LivingEntity e : c.combat().enemiesNear(p, p.getLocation().add(0, 1, 0), 1.6)) strike(c, e, damage, struck);
            return true;
        });
        return true;
    }

    /** A trident-shaped spear drawn in lightning: a crackling shaft, three prongs, and arcs jumping off it. */
    private static void drawSpear(TrimContext c, Location tip, Vector dir) {
        org.bukkit.World w = tip.getWorld();
        Vector side = new Vector(-dir.getZ(), 0, dir.getX()).normalize();
        Particle.DustOptions core = Fx.dust(0xFFF6A8, 0.9f), glow = Fx.dust(0xF2D43A, 1.3f);
        java.util.concurrent.ThreadLocalRandom r = java.util.concurrent.ThreadLocalRandom.current();
        // shaft
        for (double s = 0; s <= 2.8; s += 0.13) {
            Location l = tip.clone().subtract(dir.clone().multiply(s));
            l.add(r.nextDouble(-0.04, 0.04), r.nextDouble(-0.04, 0.04), r.nextDouble(-0.04, 0.04));
            Particles.spawn(w, Particle.DUST, l, 1, 0, 0, 0, 0, s < 0.5 ? glow : core);
            if (r.nextInt(4) == 0) Particles.spawn(w, Particle.ELECTRIC_SPARK, l, 1, 0.05, 0.05, 0.05, 0.02);
        }
        // crossbar and three prongs
        Location base = tip.clone().subtract(dir.clone().multiply(0.45));
        for (double s = -0.32; s <= 0.32; s += 0.08) Particles.spawn(w, Particle.DUST, base.clone().add(side.clone().multiply(s)), 1, 0, 0, 0, 0, glow);
        for (int k = -1; k <= 1; k++) {
            double len = k == 0 ? 0.75 : 0.5;
            for (double s = 0; s <= len; s += 0.08) {
                Location l = base.clone().add(side.clone().multiply(k * 0.3)).add(dir.clone().multiply(s));
                Particles.spawn(w, Particle.DUST, l, 1, 0, 0, 0, 0, glow);
            }
        }
        Particles.spawn(w, Particle.END_ROD, tip.clone().add(dir.clone().multiply(0.3)), 1, 0, 0, 0, 0);
        Particles.spawn(w, Particle.ELECTRIC_SPARK, tip, 10, 0.25, 0.25, 0.25, 0.15);
        // an arc of lightning jumping off the shaft
        Location from = tip.clone().subtract(dir.clone().multiply(r.nextDouble(0.3, 2.5)));
        Location to = from.clone().add(r.nextDouble(-1.1, 1.1), r.nextDouble(-0.7, 0.9), r.nextDouble(-1.1, 1.1));
        c.fx().bolt(from, to, 0xF2D43A);
    }

    private static void strike(TrimContext c, LivingEntity e, double damage, Set<UUID> struck) {
        if (!struck.add(e.getUniqueId())) return;
        e.getWorld().strikeLightningEffect(e.getLocation());
        c.fx().bolt(e.getLocation().add(0, 12, 0), e.getLocation().add(0, 1, 0), 0xF2D43A);
        c.combat().damageExact(c.player(), e, damage, DamageType.LIGHTNING_BOLT);
    }

    // ------------------------------------------------------------------ Eye: Void Gaze

    /**
     * Eye: Void Gaze. Lock your eyes on an enemy: a beam of the void burns them for as long as you keep looking
     * (up to a few seconds), slowing them and making them glow. Hold the gaze to the end and they are ripped through
     * the void to stand right in front of you, blinded.
     */
    public static boolean voidGaze(TrimContext c) {
        Player p = c.player();
        double range = c.stat("range");
        LivingEntity target = c.h().lookTarget(range);
        if (target == null) { c.fail("No enemy under your crosshair within " + (int) range + " blocks."); return false; }
        int ticks = c.ticks("gaze-seconds");
        int every = Math.max(1, c.ticks("tick-interval"));
        double perTick = c.stat("damage-per-tick");
        double breakAngle = Math.cos(Math.toRadians(c.stat("break-angle")));
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ENDER_EYE_LAUNCH, 1.5f, 0.6f);
        p.getWorld().playSound(target.getLocation(), Sound.ENTITY_ENDERMAN_STARE, 1.5f, 1f);
        target.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.GLOWING, ticks + 20, 0));
        if (target instanceof Player tp) {
            c.plugin().abilities().notice(tp, dev.warseals.item.Text.mm("<#8A2BE2>Something in the void is staring at you. Break its line of sight!"));
        }
        Particle.DustOptions purple = Fx.dust(0x8A2BE2, 1.3f), dark = Fx.dust(0x2A0A40, 1.6f);
        c.repeat(1, t -> {
            if (!p.isOnline() || p.isDead() || !target.isValid() || target.isDead() || !target.getWorld().equals(p.getWorld())) return false;
            Location eye = p.getEyeLocation();
            Location mid = target.getLocation().add(0, target.getHeight() * 0.6, 0);
            Vector to = mid.toVector().subtract(eye.toVector());
            double dist = to.length();
            boolean looking = dist <= range + 4 && eye.getDirection().dot(to.clone().normalize()) >= breakAngle;
            boolean seen = looking && p.hasLineOfSight(target);
            if (!seen) {
                c.fail("Your gaze broke.");
                p.getWorld().playSound(eye, Sound.BLOCK_GLASS_BREAK, 0.8f, 0.6f);
                return false;
            }
            Vector n = to.clone().normalize();
            for (double s = 0.6; s < dist; s += 0.35) {
                Location l = eye.clone().add(n.clone().multiply(s));
                Particles.spawn(p.getWorld(), Particle.DUST, l, 1, 0.03, 0.03, 0.03, 0, (int) (s / 0.35) % 3 == 0 ? dark : purple);
            }
            Particles.spawn(p.getWorld(), Particle.REVERSE_PORTAL, mid, 6, 0.3, 0.4, 0.3, 0.02);
            target.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SLOWNESS, 15, 1));
            if (t % every == 0 && t > 0) {
                c.combat().damageExact(p, target, perTick, DamageType.MAGIC);
                p.getWorld().playSound(mid, Sound.ENTITY_ENDERMAN_HURT, 0.6f, 1.6f);
            }
            if (t >= ticks) {
                rip(c, target);
                return false;
            }
            return true;
        });
        return true;
    }

    /** The gaze held: the target is pulled through the void to just in front of the caster, blinded. */
    private static void rip(TrimContext c, LivingEntity target) {
        Player p = c.player();
        Vector look = MobilityAbilities.flatLook(p);
        Location dest = null;
        for (double ahead : new double[]{1.8, 1.3, 2.5}) {
            Location l = p.getLocation().add(look.clone().multiply(ahead));
            if (AbilityContext.safeSpot(l)) { dest = l; break; }
        }
        Particles.spawn(target.getWorld(), Particle.REVERSE_PORTAL, target.getLocation().add(0, 1, 0), 60, 0.4, 0.8, 0.4, 0.1);
        c.fx().vortex(target.getLocation().add(0, 0.2, 0), 1.2, 0xB070FF, 0x14001F, 12);
        if (dest != null) {
            dest.setDirection(look.clone().multiply(-1));
            target.teleport(dest);
        }
        c.combat().damageExact(p, target, c.stat("rip-damage"), DamageType.MAGIC);
        target.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.BLINDNESS, c.ticks("blind-seconds"), 0));
        Particles.spawn(target.getWorld(), Particle.PORTAL, target.getLocation().add(0, 1, 0), 80, 0.4, 0.8, 0.4, 0.6);
        p.getWorld().playSound(target.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.5f, 0.6f);
        p.getWorld().playSound(target.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.6f, 1.6f);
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
                    Particles.spawn(col.getWorld(), Particle.SPLASH, col.clone().add(0, h, 0), 3, 0.15, 0.1, 0.15, 0.1);
                }
                Particles.spawn(col.getWorld(), Particle.FALLING_WATER, col.clone().add(0, height, 0), 2, 0.2, 0.1, 0.2, 0);
                Particles.spawn(col.getWorld(), Particle.BUBBLE_POP, col.clone().add(0, 0.3, 0), 1, 0.2, 0.1, 0.2, 0.02);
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
