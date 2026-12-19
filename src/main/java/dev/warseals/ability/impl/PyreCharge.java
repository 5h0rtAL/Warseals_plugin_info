package dev.warseals.ability.impl;

import dev.warseals.fx.Particles;
import dev.warseals.ability.Ability;
import dev.warseals.ability.AbilityContext;
import dev.warseals.combat.StatusService;
import dev.warseals.fx.Fx;
import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Pyrebrand primary: dash in any direction, scorching anyone in the way and leaving a burning trail.
 * The direction follows the movement keys held (forward, back, strafe, diagonals); forward or no key
 * dashes where the player looks, up and down included.
 */
public final class PyreCharge implements Ability {
    @Override public boolean activate(AbilityContext c) {
        Player p = c.player();
        Vector dir = direction(p, c.plugin().cfg().sealFlag(dev.warseals.model.SealType.PYREBRAND, "primary.omnidirectional", true));
        double strength = c.stat("dash-strength");
        Vector v = dir.clone().multiply(strength);
        if (p.isOnGround() && v.getY() < 0.25) v.setY(0.25); // a little lift so the ground doesn't eat the dash
        p.setVelocity(v);
        c.hits().noFall(p.getUniqueId(), 3);

        Location start = p.getLocation();
        p.getWorld().playSound(start, Sound.ENTITY_BLAZE_SHOOT, 1.2f, 0.8f);
        p.getWorld().playSound(start, Sound.ITEM_FIRECHARGE_USE, 1f, 0.7f);
        Particles.spawn(p.getWorld(), Particle.FLAME, start.clone().add(0, 1, 0), 50, 0.35, 0.5, 0.35, 0.12);
        Particles.spawn(p.getWorld(), Particle.LARGE_SMOKE, start.clone().add(0, 0.5, 0), 15, 0.3, 0.2, 0.3, 0.03);
        c.fx().shockwave(start, 2.2, 0xFF7A1F, 5);
        c.fx().spokes(start.clone().add(0, 0.5, 0), 2.4, 10, 0xFFE08A, 0xFF5A1F, 6);
        c.fx().embers(start, 1.2, 36, 0xFFC040, 0x5A1A00, 10);

        long until = c.status().now() + c.ticks("trail-seconds");
        double dps = c.stat("trail-dps");
        double impact = c.stat("dash-damage");
        Particle.DustTransition ember = Fx.fade(0xFFB040, 0x5A1A00, 1.4f);
        Set<UUID> struck = new HashSet<>();
        c.repeat(1, t -> {
            Location at = p.getLocation();
            for (LivingEntity e : c.combat().enemiesNear(p, at, 1.8)) {
                if (!struck.add(e.getUniqueId())) continue;
                c.combat().damage(p, e, impact);
                e.setFireTicks(Math.max(e.getFireTicks(), 80));
                Particles.spawn(e.getWorld(), Particle.FLAME, e.getLocation().add(0, 1, 0), 30, 0.3, 0.5, 0.3, 0.08);
                Particles.spawn(e.getWorld(), Particle.EXPLOSION, e.getLocation().add(0, 1, 0), 1);
                e.getWorld().playSound(e.getLocation(), Sound.ENTITY_BLAZE_HURT, 1f, 0.6f);
            }
            // the comet: a hot core, embers that cool as they fall behind
            Location body = at.clone().add(0, 0.9, 0);
            Particles.spawn(p.getWorld(), Particle.FLAME, body, 6, 0.25, 0.4, 0.25, 0.02);
            Particles.spawn(p.getWorld(), Particle.DUST_COLOR_TRANSITION, body, 6, 0.3, 0.45, 0.3, 0, ember);
            if (t % 2 == 0) {
                c.status().addField(new StatusService.Field(p.getUniqueId(), at.clone().add(0, 0.1, 0), 1.3, dps, until, Particle.FLAME, null, 40, 0));
                Particles.spawn(p.getWorld(), Particle.LAVA, at, 1, 0.2, 0, 0.2, 0);
                Particles.spawn(p.getWorld(), Particle.SMALL_FLAME, at.clone().add(0, 0.1, 0), 8, 0.4, 0.05, 0.4, 0.01);
            }
            return t < 12;
        });
        return true;
    }

    /** Where the dash goes: the held movement keys relative to the view, or the view itself. */
    static Vector direction(Player p, boolean omni) {
        Vector look = p.getLocation().getDirection();
        Vector flat = look.clone().setY(0);
        if (flat.lengthSquared() < 1e-4) flat = new Vector(0, 0, 1);
        flat.normalize();
        if (!omni) return flat;
        Input in = p.getCurrentInput();
        int fwd = (in.isForward() ? 1 : 0) - (in.isBackward() ? 1 : 0);
        int side = (in.isRight() ? 1 : 0) - (in.isLeft() ? 1 : 0);
        if (side == 0 && fwd >= 0) return look.clone().normalize(); // forward, or no key: straight where you look
        Vector right = new Vector(-flat.getZ(), 0, flat.getX());
        Vector h = flat.clone().multiply(fwd).add(right.multiply(side)).normalize();
        if (fwd > 0) {
            // forward diagonals keep the view's pitch, so you can still dash up a slope or into the air
            double y = look.getY();
            return h.multiply(Math.sqrt(Math.max(0, 1 - y * y))).add(new Vector(0, y, 0));
        }
        return h;
    }
}
