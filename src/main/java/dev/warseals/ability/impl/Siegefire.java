package dev.warseals.ability.impl;

import dev.warseals.fx.Particles;
import dev.warseals.ability.Ability;
import dev.warseals.ability.AbilityContext;
import dev.warseals.combat.StatusService;
import dev.warseals.fx.Fx;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.joml.Vector3f;

/** Pyrebrand secondary: a flaming trebuchet stone chases the targeted foe, locks on half a second before landing, then crashes down. */
public final class Siegefire implements Ability {
    private static final int DROP_HEIGHT = 20;

    @Override public boolean activate(AbilityContext c) {
        Player p = c.player();
        double range = c.stat("range");
        LivingEntity foe = c.aimEntity(range);
        Location first = foe != null ? c.groundUnder(foe) : c.lookBlock(range);
        if (first == null) { c.fail("No target within range."); return false; }
        double radius = c.stat("radius");
        int warn = Math.max(10, c.ticks("warning-seconds"));
        // The stone chases a foe under the crosshair, then locks this long before it lands: the dodge window.
        int lockAt = foe == null ? 0 : Math.max(0, warn - Math.max(0, c.ticks("lock-seconds")));
        Location[] at = { first };
        first.getWorld().playSound(first, Sound.ITEM_FIRECHARGE_USE, 2f, 0.5f);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WITHER_SHOOT, 1f, 0.6f);

        BlockDisplay stone = c.fx().display(first.clone().add(0, DROP_HEIGHT, 0), Material.MAGMA_BLOCK.createBlockData(),
                new Vector3f(1.6f, 1.6f, 1.6f), 0.6f, warn + 5);
        stone.setTeleportDuration(1);
        double step = (double) DROP_HEIGHT / warn;
        boolean[] chasing = { foe != null };
        c.repeat(1, t -> {
            if (t < warn) {
                if (chasing[0]) {
                    if (t < lockAt && stillChaseable(p, foe, range + radius)) {
                        at[0] = c.groundUnder(foe);
                    } else {
                        chasing[0] = false;   // locked: this is where it will land
                        at[0].getWorld().playSound(at[0], Sound.BLOCK_ANVIL_PLACE, 1.5f, 0.6f);
                    }
                }
                Location target = at[0];
                if (t % 3 == 0) {
                    Particle.DustOptions dust = Fx.dust(chasing[0] ? 0xFF8800 : 0xFF1100, 1.6f);
                    c.fx().ring(target, radius, dust);
                    c.fx().ring(target, radius * (1 - (double) t / warn), dust);
                }
                Location l = target.clone().add(0, DROP_HEIGHT - step * (t + 1), 0);
                stone.teleport(l);
                Particles.spawn(l.getWorld(), Particle.FLAME, l.clone().add(0, 0.8, 0), 10, 0.5, 0.5, 0.5, 0.02);
                Particles.spawn(l.getWorld(), Particle.LARGE_SMOKE, l.clone().add(0, 1.4, 0), 4, 0.3, 0.3, 0.3, 0.01);
                return true;
            }
            stone.remove();
            impact(c, at[0], radius);
            return false;
        });
        return true;
    }

    /** Keep chasing while the foe is alive, in this world, and hasn't escaped (e.g. by ender pearl) out of reach. */
    private static boolean stillChaseable(Player caster, LivingEntity foe, double reach) {
        return foe.isValid() && !foe.isDead() && foe.getWorld().equals(caster.getWorld())
                && foe.getLocation().distanceSquared(caster.getLocation()) <= reach * reach;
    }

    private void impact(AbilityContext c, Location at, double radius) {
        Player p = c.player();
        Particles.spawn(at.getWorld(), Particle.EXPLOSION_EMITTER, at, 1);
        Particles.spawn(at.getWorld(), Particle.FLAME, at, 120, radius / 2, 0.5, radius / 2, 0.15);
        at.getWorld().playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 2.5f, 0.7f);
        Particles.spawn(at.getWorld(), Particle.LAVA, at, 30, radius / 2, 0.3, radius / 2, 0);
        c.fx().shockwave(at, radius * 1.3, 0xFF5A1F, 7);
        c.fx().spokes(at.clone().add(0, 0.3, 0), radius * 1.2, 14, 0xFFF0A0, 0x5A1A00, 8);
        c.fx().embers(at, radius, 60, 0xFFC040, 0x3A0A00, 24);
        c.hurtfulDebris(at, radius, 16, c.stat("debris-damage"), (int) c.stat("debris-max-hits"));
        int ignite = c.ticks("ignite-seconds");
        java.util.List<LivingEntity> hit = c.combat().enemiesNear(p, at, radius);
        for (LivingEntity e : hit) {
            // falling_anvil: a crushing blow that shields can't block (armor still counts).
            c.combat().damage(p, e, c.stat("damage"), org.bukkit.damage.DamageType.FALLING_ANVIL);
            Vector away = e.getLocation().toVector().subtract(at.toVector()).setY(0);
            if (away.lengthSquared() > 1e-4) away.normalize().multiply(0.5);
            c.combat().launch(e, away.setY(0.8));
            e.setFireTicks(Math.max(e.getFireTicks(), ignite));
        }
        if (hit.isEmpty()) c.explainMiss("Siegefire", at, radius);
        // Burning ground: keeps hurting anyone standing in the area (armor-piercing).
        if (c.stat("ruin-seconds") > 0) {
            c.status().addField(new StatusService.Field(p.getUniqueId(), at.clone().add(0, 0.1, 0), radius,
                    c.stat("ruin-dps"), c.status().now() + c.ticks("ruin-seconds"),
                    Particle.LAVA, Material.MAGMA_BLOCK.createBlockData(), 0, 40));
        }
    }
}
