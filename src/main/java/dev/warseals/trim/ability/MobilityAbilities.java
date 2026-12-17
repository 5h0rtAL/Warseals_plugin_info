package dev.warseals.trim.ability;

import dev.warseals.fx.Particles;
import dev.warseals.trim.TrimContext;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;

/** Flow's Heavenscent, Spire's dash, and the steering every dash shares. */
public final class MobilityAbilities {
    private MobilityAbilities() { }

    /**
     * Moves the player by setting their velocity every tick for {@code ticks} ticks.
     * Stops early at a wall, or when onTick returns false.
     */
    public static void drive(TrimContext c, int ticks, IntFunction<Vector> velocity, IntPredicate onTick) {
        Player p = c.player();
        c.repeat(1, t -> {
            if (t >= ticks || p.isDead()) return false;
            Vector v = velocity.apply(t);
            Vector flat = v.clone().setY(0);
            if (flat.lengthSquared() > 1e-4 && blocked(p.getLocation(), flat)) {
                p.setVelocity(new Vector(0, Math.min(0, v.getY()), 0));
                return false;
            }
            p.setVelocity(v);
            p.setFallDistance(0);
            return onTick.test(t);
        });
    }

    /** True if a wall is right in front of the player (feet or head height). */
    static boolean blocked(Location feet, Vector flatStep) {
        Location next = feet.clone().add(flatStep.clone().normalize().multiply(Math.min(1.0, flatStep.length() + 0.4)));
        Block f = next.getBlock();
        Block h = f.getRelative(0, 1, 0);
        return (!f.isPassable() && f.getBoundingBox().getMaxY() - f.getY() > 0.6) || !h.isPassable();
    }

    static Vector flatLook(Player p) {
        Vector dir = p.getLocation().getDirection().setY(0);
        return dir.lengthSquared() < 1e-4 ? new Vector(0, 0, 1) : dir.normalize();
    }

    /** Flow: fly high up and forward a random 25-45 blocks. */
    public static boolean heavenscent(TrimContext c) {
        Player p = c.player();
        double min = c.stat("min-distance"), max = Math.max(min, c.stat("max-distance"));
        double dist = min + ThreadLocalRandom.current().nextDouble() * (max - min);
        double height = c.stat("height");
        int ticks = (int) Math.max(20, Math.round(dist / 1.4));
        Vector dir = flatLook(p);
        Vector step = dir.clone().multiply(dist / ticks);
        if (c.flag("safe-landing", true)) c.plugin().hits().noFall(p.getUniqueId(), ticks / 20.0 + 8);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BREEZE_WIND_BURST, 1.2f, 0.8f);
        Particles.spawn(p.getWorld(), Particle.GUST_EMITTER_LARGE, p.getLocation(), 1);
        c.fx().shockwave(p.getLocation(), 3, 0x7FD6E8, 5);
        c.fx().vortex(p.getLocation().add(0, 0.2, 0), 1.6, 0xE8FBFF, 0x7FD6E8, 12);
        p.sendMessage(dev.warseals.item.Text.msg("<aqua>Heavenscent carries you " + Math.round(dist) + " blocks."));
        drive(c, ticks, t -> {
            double s = (t + 0.5) / ticks;
            double vy = 4 * height * (1 - 2 * s) / ticks;   // derivative of a parabola peaking at "height"
            return step.clone().setY(vy);
        }, t -> {
            Particles.spawn(p.getWorld(), Particle.CLOUD, p.getLocation(), 4, 0.2, 0.1, 0.2, 0.01);
            if (t % 4 == 0) Particles.spawn(p.getWorld(), Particle.GUST, p.getLocation(), 1);
            return true;
        });
        return true;
    }

    /** Spire: dash up 6 blocks and forward 9 blocks. */
    public static boolean spireDash(TrimContext c) {
        Player p = c.player();
        int ticks = 8;
        Vector v = flatLook(p).multiply(c.stat("forward") / ticks).setY(c.stat("up") / ticks);
        if (c.flag("safe-landing", true)) c.plugin().hits().noFall(p.getUniqueId(), 6);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_SHULKER_SHOOT, 1.2f, 0.7f);
        Particles.spawn(p.getWorld(), Particle.REVERSE_PORTAL, p.getLocation(), 40, 0.3, 0.3, 0.3, 0.1);
        c.fx().shockwave(p.getLocation(), 2, 0xB98AD8, 4);
        c.fx().spokes(p.getLocation().add(0, 0.5, 0), 2, 8, 0xE0C8FF, 0xB98AD8, 5);
        drive(c, ticks, t -> v, t -> {
            Particles.spawn(p.getWorld(), Particle.END_ROD, p.getLocation().add(0, 0.5, 0), 3, 0.2, 0.2, 0.2, 0.01);
            return true;
        });
        return true;
    }
}
