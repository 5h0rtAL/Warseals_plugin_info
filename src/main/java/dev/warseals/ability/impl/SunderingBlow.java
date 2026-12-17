package dev.warseals.ability.impl;

import dev.warseals.fx.Particles;
import dev.warseals.ability.Ability;
import dev.warseals.ability.AbilityContext;
import dev.warseals.fx.Fx;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/**
 * Giantsblood primary: leap and crash down, flinging foes skyward. The further you fall, the harder it
 * lands: every block you drop (including any fall you were already in when you cast it) counts, and
 * damage grows exponentially past a free height, up to a cap.
 */
public final class SunderingBlow implements Ability {
    @Override public boolean activate(AbilityContext c) {
        Player p = c.player();
        Vector dir = p.getLocation().getDirection().setY(0);
        if (dir.lengthSquared() > 1e-4) dir.normalize().multiply(0.4);
        p.setVelocity(dir.setY(c.stat("leap-strength")));
        c.hits().noFall(p.getUniqueId(), 6);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 1f, 1.2f);
        Particles.spawn(p.getWorld(), Particle.CLOUD, p.getLocation(), 20, 0.4, 0.05, 0.4, 0.08);
        c.fx().shockwave(p.getLocation(), 1.8, 0xC8A060, 4);
        // distance fallen: whatever fall you were already in, plus every block you drop from here on
        double[] fallen = {Math.max(0, p.getFallDistance())};
        double[] lastY = {p.getLocation().getY()};
        Particle.DustTransition dust = Fx.fade(0xE8C890, 0x6B5530, 1.5f);
        c.repeat(1, t -> {
            if (p.isDead()) return false;
            double y = p.getLocation().getY();
            double dy = lastY[0] - y;
            if (dy > 0 && dy < 6) fallen[0] += dy;        // a bigger jump is a teleport, not a fall
            lastY[0] = y;
            if (t > 5 && (p.isOnGround() || t > 200)) {
                slam(c, p.getLocation(), fallen[0]);
                return false;
            }
            if (t > 8) {
                // drive down hard, but only once falling and never past a safe speed (a player's server-side
                // velocity doesn't decay, so adding to it every tick would run away)
                Vector v = p.getVelocity();
                if (v.getY() < 0.1 && v.getY() > -1.2) p.setVelocity(v.setY(Math.max(-1.2, v.getY() - 0.12)));
                // a falling-star trail that thickens the longer the drop
                int n = (int) Math.min(10, 2 + fallen[0] / 2);
                Particles.spawn(p.getWorld(), Particle.DUST_COLOR_TRANSITION, p.getLocation().add(0, 0.8, 0), n, 0.25, 0.5, 0.25, 0, dust);
                Particles.spawn(p.getWorld(), Particle.CRIT, p.getLocation().add(0, 0.5, 0), 2, 0.2, 0.3, 0.2, 0.05);
            }
            return true;
        });
        return true;
    }

    /** The multiplier for a fall of this many blocks: 1 up to the free height, then growth^(extra blocks). */
    static double heightMultiplier(double drop, double free, double growth) {
        return Math.pow(growth, Math.max(0, drop - free));
    }

    private void slam(AbilityContext c, Location at, double drop) {
        Player p = c.player();
        double radius = c.stat("radius");
        double mult = heightMultiplier(drop, c.stat("height-free"), c.stat("height-growth"));
        double cap = Math.max(c.stat("max-damage"), c.stat("damage"));
        double damage = Math.min(cap, c.stat("damage") * mult);
        float heavy = (float) Math.max(0.45, 0.8 - (mult - 1) * 0.1);
        at.getWorld().playSound(at, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 2f, heavy);
        at.getWorld().playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 1f + (float) Math.min(1, (mult - 1) * 0.3), 1.1f);
        if (mult > 1.5) at.getWorld().playSound(at, Sound.ENTITY_WARDEN_SONIC_BOOM, 0.8f, 1.6f);
        Particles.spawn(at.getWorld(), Particle.EXPLOSION, at, (int) Math.min(14, 5 * mult), radius / 3, 0.2, radius / 3, 0);
        Particles.spawn(at.getWorld(), Particle.BLOCK, at, (int) Math.min(220, 80 * mult), radius / 2, 0.2, radius / 2,
                at.clone().subtract(0, 1, 0).getBlock().getBlockData());
        Particles.spawn(at.getWorld(), Particle.CAMPFIRE_COSY_SMOKE, at, (int) Math.min(30, 6 * mult), radius / 3, 0.1, radius / 3, 0.02);
        double wave = radius * Math.min(2, 0.9 + (mult - 1) * 0.35);
        c.fx().shockwave(at, wave, 0xC8A060, 7);
        c.fx().spokes(at.clone().add(0, 0.3, 0), radius, 12, 0xF0D8A8, 0x6B5530, 6);
        if (mult > 1.5) c.fx().shockwave(at, wave * 0.6, 0xFFFFFF, 4);
        c.hurtfulDebris(at, radius, (int) Math.min(36, 18 * mult), c.stat("debris-damage"), (int) c.stat("debris-max-hits"));
        for (LivingEntity e : c.combat().enemiesNear(p, at, radius)) {
            c.combat().damageCapped(p, e, damage, cap, DamageType.PLAYER_ATTACK);
            Vector away = e.getLocation().toVector().subtract(at.toVector()).setY(0);
            if (away.lengthSquared() > 1e-4) away.normalize().multiply(0.4);
            c.combat().launch(e, away.setY(c.stat("launch")));
        }
        if (mult > 1.05) {
            boolean capped = damage >= cap - 1e-6;
            c.plugin().abilities().notice(p, dev.warseals.item.Text.mm("<#C8A060>Sundering Blow from " + Math.round(drop)
                    + " blocks: <white>" + String.format(java.util.Locale.ROOT, "%.1f", damage) + " damage"
                    + (capped ? " <gray>(max)" : " <gray>(x" + String.format(java.util.Locale.ROOT, "%.1f", mult) + ")")));
        }
    }
}
