package dev.warseals.ability.impl;

import dev.warseals.fx.Particles;
import dev.warseals.ability.Ability;
import dev.warseals.ability.AbilityContext;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/** Nightshroud secondary: a black hole drags foes in, then implodes. */
public final class AbyssMaw implements Ability {
    @Override public boolean activate(AbilityContext c) {
        Player p = c.player();
        Location hit = c.aimPoint(c.stat("range"));
        if (hit == null) { c.fail("No target within range."); return false; }
        Location center = hit.add(0, 1.0, 0);
        double pullR = c.stat("pull-radius"), strength = c.stat("pull-speed");
        int duration = c.ticks("pull-seconds");
        center.getWorld().playSound(center, Sound.BLOCK_PORTAL_TRIGGER, 1.5f, 0.6f);
        c.repeat(1, t -> {
            if (t % 2 == 0) {
                // vortex
                for (int i = 0; i < 3; i++) {
                    double a = t * 0.35 + i * (Math.PI * 2 / 3);
                    double rr = pullR * (1 - (t % 20) / 20.0);
                    Particles.spawn(center.getWorld(), Particle.REVERSE_PORTAL,
                            center.clone().add(Math.cos(a) * rr, 0.2 * Math.sin(t * 0.2), Math.sin(a) * rr), 3, 0.05, 0.05, 0.05, 0);
                }
                Particles.spawn(center.getWorld(), Particle.SQUID_INK, center, 6, 0.25, 0.25, 0.25, 0.01);
            }
            if (t % 20 == 0) center.getWorld().playSound(center, Sound.BLOCK_PORTAL_TRIGGER, 0.6f, 1.6f);
            if (t < duration) {
                boolean tear = t % 10 == 0 && t > 0;
                for (LivingEntity e : c.combat().enemiesNear(p, center, pullR)) {
                    if (tear) {
                        c.combat().trueDamage(p, e, c.stat("pull-dps") / 2);
                        Particles.spawn(e.getWorld(), Particle.REVERSE_PORTAL, e.getLocation().add(0, 1, 0), 8, 0.3, 0.5, 0.3, 0.02);
                    }
                    // Set (not add) the velocity every tick: a player's own running can't cancel it out,
                    // and it no longer depends on the server's estimate of their velocity.
                    Vector flat = center.toVector().subtract(e.getLocation().toVector()).setY(0);
                    double dist = flat.length();
                    if (dist < 0.05) { e.setVelocity(new Vector(0, e.isOnGround() ? -0.08 : -0.1, 0)); continue; }
                    double speed = Math.min(strength, dist * 0.35);          // ease off at the core, no overshoot
                    Vector v = flat.multiply(speed / dist);
                    v.setY(e.isOnGround() ? -0.08 : -0.1);                   // keep them down: no jumping out
                    e.setVelocity(v);
                }
                return true;
            }
            Particles.spawn(center.getWorld(), Particle.SONIC_BOOM, center, 1);
            c.fx().sphere(center, c.stat("implode-radius"), dev.warseals.fx.Fx.dust(0x8A3CFF, 1.6f), 70);
            c.fx().shockwave(center.clone().subtract(0, 0.9, 0), pullR, 0x5A1FAA, 6);
            Particles.spawn(center.getWorld(), Particle.EXPLOSION, center, 5, 1, 1, 1, 0);
            center.getWorld().playSound(center, Sound.ENTITY_WARDEN_SONIC_BOOM, 2f, 0.8f);
            for (LivingEntity e : c.combat().enemiesNear(p, center, c.stat("implode-radius"))) {
                c.combat().damage(p, e, c.stat("damage"));
            }
            return false;
        });
        return true;
    }
}
