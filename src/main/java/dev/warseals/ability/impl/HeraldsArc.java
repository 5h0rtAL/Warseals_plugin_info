package dev.warseals.ability.impl;

import dev.warseals.fx.Particles;
import dev.warseals.ability.Ability;
import dev.warseals.ability.AbilityContext;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Tempest primary: a bolt that leaps from foe to foe. */
public final class HeraldsArc implements Ability {
    @Override public boolean activate(AbilityContext c) {
        Player p = c.player();
        LivingEntity first = c.lookTarget(c.stat("range"));
        if (first == null) { c.fail("No foe in sight."); return false; }
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_TRIDENT_THUNDER, 0.8f, 1.6f);
        Particles.spawn(p.getWorld(), Particle.ELECTRIC_SPARK, p.getLocation().add(0, 1, 0), 30, 0.4, 0.6, 0.4, 0.1);
        c.fx().helix(p.getLocation(), 0.7, 2.2, 0x7FD8FF, 8); // charging up during the wind-up
        c.later(8, () -> {
            if (!p.isOnline()) return;
            int jumps = (int) c.stat("chains");
            double dmg = c.stat("damage");
            double radius = c.stat("chain-radius");
            Set<UUID> hit = new HashSet<>();
            LivingEntity cur = first;
            Location from = p.getEyeLocation();
            for (int i = 0; i <= jumps && cur != null; i++) {
                if (cur.isDead() || !cur.isValid()) break;
                Location to = cur.getLocation().add(0, 1, 0);
                c.fx().bolt(from, to, 0xBFF0FF);
                c.fx().spokes(to, 0.9, 8, 0xFFFFFF, 0x7FD8FF, 4);
                Particles.spawn(cur.getWorld(), Particle.ELECTRIC_SPARK, to, 25, 0.35, 0.5, 0.35, 0.25);
                cur.getWorld().strikeLightningEffect(cur.getLocation());
                c.combat().damage(p, cur, dmg);
                hit.add(cur.getUniqueId());
                dmg = Math.max(1, dmg - c.stat("falloff"));
                from = to;
                cur = nearest(c, cur.getLocation(), radius, hit);
            }
        });
        return true;
    }

    private LivingEntity nearest(AbilityContext c, Location at, double radius, Set<UUID> exclude) {
        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (LivingEntity e : c.combat().enemiesNear(c.player(), at, radius)) {
            if (exclude.contains(e.getUniqueId())) continue;
            double d = e.getLocation().distanceSquared(at);
            if (d < bestD) { bestD = d; best = e; }
        }
        return best;
    }
}
