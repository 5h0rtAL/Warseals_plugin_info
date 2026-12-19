package dev.warseals.ability.impl;

import dev.warseals.fx.Particles;
import dev.warseals.ability.Ability;
import dev.warseals.ability.AbilityContext;
import dev.warseals.fx.Fx;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Tempest secondary: a ring of lightning that punishes anyone trying to walk out. Ender pearls escape it. */
public final class TourneyRing implements Ability {
    @Override public boolean activate(AbilityContext c) {
        Player p = c.player();
        Location center = p.getLocation();
        double radius = c.stat("radius");
        double shrinkTo = c.champion() ? c.stat("champion-shrink-to") : radius;
        int duration = c.ticks("duration");
        Map<UUID, Integer> trapped = new HashMap<>(); // uuid -> tick of last edge hit
        for (LivingEntity e : c.combat().enemiesNear(p, center, radius)) trapped.put(e.getUniqueId(), -100);
        center.getWorld().playSound(center, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 2f, 1.2f);
        center.getWorld().strikeLightningEffect(center);
        c.fx().shockwave(center, radius, 0x7FD8FF, 6);
        Particle.DustOptions dust = Fx.dust(0xBFF4FF, 1.4f);
        c.repeat(2, t -> {
            double r = radius + (shrinkTo - radius) * Math.min(1, (double) t / duration);
            c.fx().ring(center, r, dust);
            c.fx().ring(center.clone().add(0, 1.2, 0), r, dust);
            if (t % 20 == 0) {
                double a = Math.random() * Math.PI * 2;
                Location bolt = center.clone().add(Math.cos(a) * r, 0, Math.sin(a) * r);
                center.getWorld().strikeLightningEffect(bolt);
                for (LivingEntity e : c.combat().enemiesNear(p, bolt, c.stat("bolt-radius"))) {
                    c.combat().damage(p, e, c.stat("bolt-damage"));
                    e.setFireTicks(Math.max(e.getFireTicks(), 40));
                }
            }
            trapped.entrySet().removeIf(en -> {
                Entity ent = Bukkit.getEntity(en.getKey());
                if (!(ent instanceof LivingEntity le) || le.isDead() || !le.getWorld().equals(center.getWorld())) return true;
                Vector off = le.getLocation().toVector().subtract(center.toVector()).setY(0);
                double dist = off.length();
                if (dist > r + 3) return true; // pearled / teleported out: free
                if (dist > r - 0.4) {
                    Vector in = off.lengthSquared() > 1e-4 ? off.normalize().multiply(-0.9) : new Vector();
                    le.setVelocity(in.setY(0.3));
                    if (t - en.getValue() >= 10) {
                        en.setValue(t);
                        c.combat().damage(p, le, c.stat("edge-damage"));
                        le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, c.ticks("slow-seconds"), 2));
                        Particles.spawn(le.getWorld(), Particle.ELECTRIC_SPARK, le.getLocation().add(0, 1, 0), 25, 0.3, 0.5, 0.3, 0.2);
                        c.fx().spokes(le.getLocation().add(0, 1, 0), 0.8, 8, 0xFFFFFF, 0x7FD8FF, 4);
                        le.getWorld().playSound(le.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 1f, 1.4f);
                    }
                }
                return false;
            });
            return t < duration;
        });
        return true;
    }
}
