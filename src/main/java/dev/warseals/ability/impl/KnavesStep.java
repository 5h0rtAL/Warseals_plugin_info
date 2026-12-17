package dev.warseals.ability.impl;

import dev.warseals.fx.Particles;
import dev.warseals.ability.Ability;
import dev.warseals.ability.AbilityContext;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import dev.warseals.fx.Fx;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

/** Nightshroud primary: blink behind a foe (or forward) and empower the next hit. */
public final class KnavesStep implements Ability {
    @Override public boolean activate(AbilityContext c) {
        Player p = c.player();
        Location dest;
        LivingEntity target = c.lookTarget(c.stat("range"));
        if (target != null) {
            Vector back = target.getLocation().getDirection().setY(0);
            if (back.lengthSquared() < 1e-4) back = new Vector(0, 0, 1);
            dest = target.getLocation().subtract(back.normalize().multiply(1.5));
            dest.setDirection(target.getLocation().toVector().subtract(dest.toVector()));
            dest = findSafe(dest);
            if (dest == null) { c.fail("No room behind your foe."); return false; }
        } else {
            Location eye = p.getEyeLocation();
            Vector dir = eye.getDirection();
            double dist = c.stat("blink-distance");
            RayTraceResult r = p.getWorld().rayTraceBlocks(eye, dir, dist, FluidCollisionMode.NEVER, true);
            double travel = r == null ? dist : Math.max(0, r.getHitPosition().distance(eye.toVector()) - 0.8);
            Location feet = eye.clone().add(dir.clone().multiply(travel)).subtract(0, 1.62, 0);
            feet.setYaw(p.getLocation().getYaw());
            feet.setPitch(p.getLocation().getPitch());
            dest = findSafe(feet);
            if (dest == null) { c.fail("Nowhere to step."); return false; }
        }
        Location from = p.getLocation();
        burst(from);
        // a shadow streak between where you were and where you land
        c.fx().stream(from.clone().add(0, 1, 0), dest.clone().add(0, 1, 0), Fx.dust(0x3A1466, 1.4f), 0.3, 4);
        c.fx().vortex(from.clone().add(0, 0.1, 0), 1.1, 0x8A3CFF, 0x0A0010, 10);
        c.fx().sphere(from.clone().add(0, 1, 0), 0.8, Fx.dust(0x1A0A2E, 1.5f), 40);
        p.teleport(dest);
        burst(dest);
        c.fx().spokes(dest.clone().add(0, 0.3, 0), 1.6, 10, 0xC9A0FF, 0x1A0A2E, 5);
        c.fx().ring(dest.clone().add(0, 0.05, 0), 1.2, Fx.dust(0x8A3CFF, 1.3f));
        c.hits().armKnave(p.getUniqueId(), c.stat("bonus-damage"), c.stat("bonus-window"));
        if (c.champion() && !c.plugin().passives().sunlit(p)) c.hits().armCrit(p.getUniqueId(), c.passive("crit-window"));
        // Drawback: stepping out of the shadows leaves you Exposed.
        double exposed = c.passive("exposed-seconds");
        if (exposed > 0) {
            c.hits().expose(p.getUniqueId(), exposed, c.passive("exposed-damage-taken"));
            p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.GLOWING, (int) (exposed * 20), 0, false, false, true));
        }
        return true;
    }

    private static void burst(Location at) {
        Particles.spawn(at.getWorld(), Particle.REVERSE_PORTAL, at.clone().add(0, 1, 0), 40, 0.3, 0.6, 0.3, 0.05);
        Particles.spawn(at.getWorld(), Particle.SQUID_INK, at.clone().add(0, 1, 0), 10, 0.3, 0.5, 0.3, 0.02);
        at.getWorld().playSound(at, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.7f);
    }

    /** Snap to block centre and look up to 2 blocks up/down for a spot with floor and headroom. */
    private static Location findSafe(Location feet) {
        Location base = feet.clone();
        base.setX(Math.floor(base.getX()) + 0.5);
        base.setZ(Math.floor(base.getZ()) + 0.5);
        base.setY(Math.floor(base.getY()));
        for (int dy : new int[]{0, 1, -1, 2, -2}) {
            Location l = base.clone().add(0, dy, 0);
            if (AbilityContext.safeSpot(l)) return l;
        }
        return null;
    }
}
