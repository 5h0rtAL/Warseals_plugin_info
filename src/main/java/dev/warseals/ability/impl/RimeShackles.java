package dev.warseals.ability.impl;

import dev.warseals.ability.Ability;
import dev.warseals.ability.AbilityContext;
import dev.warseals.fx.Fx;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

/** Winterbound secondary: shackle nearby foes in ice. The next hit on them shatters it (Passives.onMelee). */
public final class RimeShackles implements Ability {
    @Override public boolean activate(AbilityContext c) {
        Player p = c.player();
        double radius = c.stat("radius");
        int windup = Math.max(4, c.ticks("windup"));
        c.fx().warningRing(p.getLocation(), radius, Fx.dust(0xA8E6FF, 1.6f), windup);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_POWDER_SNOW_STEP, 2f, 0.5f);
        c.later(windup, () -> {
            if (!p.isOnline() || p.isDead()) return;
            Location at = p.getLocation();
            at.getWorld().spawnParticle(Particle.SNOWFLAKE, at.clone().add(0, 1, 0), 120, radius / 2, 0.8, radius / 2, 0.05);
            at.getWorld().playSound(at, Sound.ENTITY_PLAYER_HURT_FREEZE, 1.5f, 0.6f);
            at.getWorld().playSound(at, Sound.BLOCK_GLASS_PLACE, 1.5f, 0.5f);
            int ticks = c.ticks("duration");
            for (LivingEntity e : c.combat().enemiesNear(p, at, radius)) {
                c.status().shackle(p, e, ticks);
                e.setVelocity(new org.bukkit.util.Vector());
            }
        });
        return true;
    }
}
