package dev.warseals.ability.impl;

import dev.warseals.ability.Ability;
import dev.warseals.ability.AbilityContext;
import dev.warseals.combat.StatusService;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Pyrebrand primary: dash forward, scorching anyone in the way and leaving a burning trail. */
public final class PyreCharge implements Ability {
    @Override public boolean activate(AbilityContext c) {
        Player p = c.player();
        Vector dir = p.getLocation().getDirection().setY(0);
        if (dir.lengthSquared() < 1e-4) dir = new Vector(0, 0, 1);
        p.setVelocity(dir.normalize().multiply(c.stat("dash-strength")).setY(0.25));
        c.hits().noFall(p.getUniqueId(), 2);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 1.2f, 0.8f);
        p.getWorld().spawnParticle(Particle.FLAME, p.getLocation(), 40, 0.4, 0.4, 0.4, 0.08);
        long until = c.status().now() + c.ticks("trail-seconds");
        double dps = c.stat("trail-dps");
        double impact = c.stat("dash-damage");
        Set<UUID> struck = new HashSet<>();
        c.repeat(2, t -> {
            Location at = p.getLocation().add(0, 0.1, 0);
            for (LivingEntity e : c.combat().enemiesNear(p, p.getLocation(), 1.8)) {
                if (!struck.add(e.getUniqueId())) continue;
                c.combat().damage(p, e, impact);
                e.setFireTicks(Math.max(e.getFireTicks(), 80));
                e.getWorld().spawnParticle(Particle.FLAME, e.getLocation().add(0, 1, 0), 25, 0.3, 0.5, 0.3, 0.05);
            }
            c.status().addField(new StatusService.Field(p.getUniqueId(), at, 1.3, dps, until, Particle.FLAME, null, 40, 0));
            p.getWorld().spawnParticle(Particle.LAVA, at, 2, 0.2, 0, 0.2, 0);
            return t < 12;
        });
        return true;
    }
}
