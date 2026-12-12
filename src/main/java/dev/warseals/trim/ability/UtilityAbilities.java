package dev.warseals.trim.ability;

import dev.warseals.Warseals;
import dev.warseals.fx.Fx;
import dev.warseals.item.Keys;
import dev.warseals.trim.TrimContext;
import dev.warseals.trim.TrimType;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.List;

/** Shaper, Host, Tide, Ward and Silence abilities. */
public final class UtilityAbilities {
    private UtilityAbilities() { }

    // ------------------------------------------------------------------ Shaper: Flashbang

    public static boolean flashbang(TrimContext c) {
        Player p = c.player();
        Snowball sb = p.launchProjectile(Snowball.class, p.getEyeLocation().getDirection().multiply(1.3));
        sb.setItem(new ItemStack(Material.FIREWORK_STAR));
        sb.getPersistentDataContainer().set(Keys.FLASHBANG, PersistentDataType.BYTE, (byte) 1);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_SNOWBALL_THROW, 1f, 0.6f);
        c.later(Math.max(1, c.ticks("fuse")), () -> {
            if (sb.isValid()) { detonate(c.plugin(), p, sb.getLocation()); sb.remove(); }
        });
        return true;
    }

    /** Everyone who can see the flash is blinded: longer if they were looking toward it. */
    public static void detonate(Warseals plugin, Player shooter, Location at) {
        double radius = plugin.cfg().trimStat(TrimType.SHAPER, "ability.radius");
        int blind = (int) Math.round(plugin.cfg().trimStat(TrimType.SHAPER, "ability.blind-seconds") * 20);
        int glance = (int) Math.round(plugin.cfg().trimStat(TrimType.SHAPER, "ability.glance-seconds") * 20);
        at.getWorld().spawnParticle(Particle.FLASH, at, 3, 0.2, 0.2, 0.2, 0, Color.WHITE);
        at.getWorld().spawnParticle(Particle.END_ROD, at, 80, 0.5, 0.5, 0.5, 0.4);
        at.getWorld().spawnParticle(Particle.DUST, at, 60, 1.5, 1.5, 1.5, 0, Fx.dust(0xFFFFFF, 2.5f));
        at.getWorld().playSound(at, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 3f, 1.8f);
        at.getWorld().playSound(at, Sound.BLOCK_BELL_RESONATE, 1.5f, 2f);
        if (shooter == null) return;
        for (LivingEntity e : plugin.combat().enemiesNear(shooter, at, radius)) {
            Location eye = e.getEyeLocation();
            Vector to = at.toVector().subtract(eye.toVector());
            double dist = to.length();
            if (dist > 0.3 && eye.getWorld().rayTraceBlocks(eye, to.clone().normalize(), dist, FluidCollisionMode.NEVER, true) != null) continue;
            // too close to look away from, or facing it
            boolean looking = dist <= 2.0 || eye.getDirection().dot(to.normalize()) > 0.4;
            int ticks = looking ? blind : glance;
            if (ticks <= 0) continue;
            e.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, ticks, 0));
            if (looking) {
                e.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, ticks, 0));
                e.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, ticks, 0));
            }
        }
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
