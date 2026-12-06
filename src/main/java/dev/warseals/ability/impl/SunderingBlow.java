package dev.warseals.ability.impl;

import dev.warseals.ability.Ability;
import dev.warseals.ability.AbilityContext;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/** Giantsblood primary: leap and crash down, flinging foes skyward. */
public final class SunderingBlow implements Ability {
    @Override public boolean activate(AbilityContext c) {
        Player p = c.player();
        Vector dir = p.getLocation().getDirection().setY(0);
        if (dir.lengthSquared() > 1e-4) dir.normalize().multiply(0.4);
        p.setVelocity(dir.setY(c.stat("leap-strength")));
        c.hits().noFall(p.getUniqueId(), 5);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 1f, 1.2f);
        c.repeat(1, t -> {
            if (p.isDead()) return false;
            if (t > 5 && (p.isOnGround() || t > 80)) {
                slam(c, p.getLocation());
                return false;
            }
            if (t > 8) p.setVelocity(p.getVelocity().add(new Vector(0, -0.12, 0))); // drive down hard
            return true;
        });
        return true;
    }

    private void slam(AbilityContext c, Location at) {
        Player p = c.player();
        double radius = c.stat("radius");
        at.getWorld().playSound(at, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 2f, 0.7f);
        at.getWorld().playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 1f, 1.3f);
        at.getWorld().spawnParticle(Particle.EXPLOSION, at, 6, radius / 3, 0.2, radius / 3, 0);
        at.getWorld().spawnParticle(Particle.BLOCK, at, 80, radius / 2, 0.2, radius / 2,
                at.clone().subtract(0, 1, 0).getBlock().getBlockData());
        c.hurtfulDebris(at, radius, 18, c.stat("debris-damage"), (int) c.stat("debris-max-hits"));
        for (LivingEntity e : c.combat().enemiesNear(p, at, radius)) {
            c.combat().damage(p, e, c.stat("damage"));
            Vector away = e.getLocation().toVector().subtract(at.toVector()).setY(0);
            if (away.lengthSquared() > 1e-4) away.normalize().multiply(0.4);
            c.combat().launch(e, away.setY(c.stat("launch")));
        }
    }
}
