package dev.warseals.ability.impl;

import dev.warseals.fx.Particles;
import dev.warseals.ability.Ability;
import dev.warseals.ability.AbilityContext;
import dev.warseals.fx.Fx;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.List;

/** Bloodtithe secondary: rip life from everyone nearby after a short wind-up. */
public final class TitheOfBlood implements Ability {
    @Override public boolean activate(AbilityContext c) {
        Player p = c.player();
        double radius = c.stat("radius");
        int windup = Math.max(4, c.ticks("windup"));
        c.fx().warningRing(p.getLocation(), radius, Fx.dust(0xB0102A, 1.8f), windup);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 2f, 0.8f);
        c.later(windup, () -> {
            if (!p.isOnline() || p.isDead()) return;
            Location at = p.getLocation();
            List<LivingEntity> victims = c.combat().enemiesNear(p, at, radius);
            for (LivingEntity e : victims) {
                c.combat().trueDamage(p, e, c.stat("drain"));
                c.fx().stream(e.getLocation().add(0, 1, 0), p.getLocation().add(0, 1.1, 0), Fx.dust(0xB0102A, 1.3f), 1.2, 10);
                Particles.spawn(e.getWorld(), Particle.DAMAGE_INDICATOR, e.getLocation().add(0, 1, 0), 6, 0.3, 0.4, 0.3, 0.1);
            }
            at.getWorld().playSound(at, Sound.ENTITY_PLAYER_HURT, 1.5f, 0.5f);
            Particles.spawn(at.getWorld(), Particle.CRIMSON_SPORE, at.clone().add(0, 1, 0), 80, radius / 2, 1, radius / 2, 0);
            c.fx().shockwave(at, radius, 0xB0102A, 6);
            c.fx().vortex(at.clone().add(0, 0.2, 0), radius, 0xFF3050, 0x3A0008, 14);
            double heal = victims.size() * c.stat("heal-per-enemy");
            if (heal <= 0) return;
            c.later(10, () -> Particles.spawn(p.getWorld(), Particle.HEART, p.getLocation().add(0, 2.1, 0), Math.min(6, victims.size() * 2), 0.4, 0.2, 0.4, 0));
            double max = p.getAttribute(Attribute.MAX_HEALTH).getValue();
            double newHealth = p.getHealth() + heal;
            if (newHealth > max && c.champion()) {
                double extra = newHealth - max;
                p.setAbsorptionAmount(Math.min(c.stat("champion-max-absorption"), p.getAbsorptionAmount() + extra));
            }
            p.setHealth(Math.min(max, newHealth));
        });
        return true;
    }
}
