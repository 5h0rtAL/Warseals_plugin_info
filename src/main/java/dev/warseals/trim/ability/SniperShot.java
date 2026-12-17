package dev.warseals.trim.ability;

import dev.warseals.fx.Particles;
import dev.warseals.fx.Fx;
import dev.warseals.item.Text;
import dev.warseals.trim.TrimContext;
import net.kyori.adventure.title.Title;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.time.Duration;

/**
 * Sentry: Sniper Shot. You shoulder your bow and zoom in while a red laser sight shows everyone where you aim.
 * After a moment the shot fires along your crosshair: a hitscan round that crosses the map, pierces armor and
 * deals extra damage on a headshot.
 */
public final class SniperShot {
    private SniperShot() { }

    private static final String[] SCOPE = {"[        ◎        ]", "[      ◎      ]", "[    ◎    ]", "[  ◎  ]", "[◎]"};

    public static boolean fire(TrimContext c) {
        Player p = c.player();
        int charge = Math.max(5, c.ticks("charge-seconds"));
        double range = c.stat("range");
        p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, charge + 4, 5, false, false, false));
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_SPYGLASS_USE, 1.5f, 0.8f);
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_CROSSBOW_LOADING_START, 1.2f, 0.6f);
        Particle.DustOptions laser = Fx.dust(0xFF1E1E, 0.6f);
        c.repeat(1, t -> {
            if (!p.isOnline() || p.isDead()) return false;
            Location eye = p.getEyeLocation();
            Vector dir = eye.getDirection();
            if (t < charge) {
                // laser sight: everyone can see where the sniper aims
                RayTraceResult r = trace(p, eye, dir, range);
                double len = r == null ? Math.min(range, 60) : r.getHitPosition().distance(eye.toVector());
                for (double s = 1.0; s < len; s += 0.5) Particles.spawn(p.getWorld(), Particle.DUST, eye.clone().add(dir.clone().multiply(s)), 1, 0, 0, 0, 0, laser);
                if (r != null) Particles.spawn(p.getWorld(), Particle.DUST, r.getHitPosition().toLocation(p.getWorld()), 4, 0.05, 0.05, 0.05, 0, Fx.dust(0xFF1E1E, 1.4f));
                int frame = Math.min(SCOPE.length - 1, t * SCOPE.length / charge);
                p.showTitle(Title.title(Text.mm(" "), Text.mm("<red>" + SCOPE[frame]),
                        Title.Times.times(Duration.ZERO, Duration.ofMillis(300), Duration.ZERO)));
                if (t % 5 == 0) p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.6f, 0.8f + t * 1.0f / charge);
                return true;
            }
            shoot(c, eye, dir, range);
            return false;
        });
        return true;
    }

    private static RayTraceResult trace(Player p, Location eye, Vector dir, double range) {
        return p.getWorld().rayTrace(eye, dir, range, FluidCollisionMode.NEVER, true, 0.25,
                e -> e instanceof LivingEntity && !e.equals(p) && !(e instanceof Player pl && pl.getGameMode() == org.bukkit.GameMode.SPECTATOR));
    }

    private static void shoot(TrimContext c, Location eye, Vector dir, double range) {
        Player p = c.player();
        p.removePotionEffect(PotionEffectType.SLOWNESS);
        RayTraceResult r = trace(p, eye, dir, range);
        Location end = r == null ? eye.clone().add(dir.clone().multiply(range)) : r.getHitPosition().toLocation(p.getWorld());
        double len = end.distance(eye);
        // the crack of the shot, heard far away
        p.getWorld().playSound(eye, Sound.ENTITY_GENERIC_EXPLODE, 1.4f, 1.8f);
        p.getWorld().playSound(eye, Sound.ITEM_TRIDENT_THUNDER, 1.2f, 2f);
        p.getWorld().playSound(eye, Sound.ENTITY_FIREWORK_ROCKET_LARGE_BLAST_FAR, 3f, 0.6f);
        Particles.spawn(p.getWorld(), Particle.FLASH, eye.clone().add(dir.clone().multiply(1.2)), 1, 0, 0, 0, 0, org.bukkit.Color.WHITE);
        Particles.spawn(p.getWorld(), Particle.SMOKE, eye.clone().add(dir.clone().multiply(1.2)), 15, 0.1, 0.1, 0.1, 0.05);
        p.setVelocity(p.getVelocity().add(dir.clone().multiply(-c.stat("recoil")).setY(0.1)));
        p.resetTitle();
        // the tracer streaks out over a few ticks, then the hit lands
        int flight = (int) Math.max(1, Math.min(6, len / 20));
        Particle.DustOptions trail = Fx.dust(0xFFFFFF, 0.8f), hot = Fx.dust(0xFFB347, 1.1f);
        c.repeat(1, t -> {
            double from = len * t / flight, to = len * (t + 1) / flight;
            for (double s = Math.max(1, from); s < to; s += 0.4) {
                Location l = eye.clone().add(dir.clone().multiply(s));
                Particles.spawn(p.getWorld(), Particle.DUST, l, 1, 0, 0, 0, 0, trail);
                if ((int) (s / 0.4) % 4 == 0) Particles.spawn(p.getWorld(), Particle.DUST, l, 1, 0.03, 0.03, 0.03, 0, hot);
                if ((int) (s / 0.4) % 7 == 0) Particles.spawn(p.getWorld(), Particle.CRIT, l, 1, 0, 0, 0, 0);
            }
            if (t + 1 < flight) return true;
            impact(c, r, end, dir);
            return false;
        });
    }

    private static void impact(TrimContext c, RayTraceResult r, Location end, Vector dir) {
        Player p = c.player();
        Particles.spawn(end.getWorld(), Particle.EXPLOSION, end, 1);
        Particles.spawn(end.getWorld(), Particle.CRIT, end, 30, 0.2, 0.2, 0.2, 0.6);
        c.fx().spokes(end, 1.4, 10, 0xFFFFFF, 0xFF1E1E, 5);
        if (r == null || !(r.getHitEntity() instanceof LivingEntity target)) {
            if (r != null && r.getHitBlock() != null) {
                Particles.spawn(end.getWorld(), Particle.BLOCK, end, 30, 0.15, 0.15, 0.15, r.getHitBlock().getBlockData());
                end.getWorld().playSound(end, Sound.BLOCK_STONE_BREAK, 1.5f, 0.6f);
            }
            p.showTitle(Title.title(Text.mm(" "), Text.mm("<gray>Missed."), Title.Times.times(Duration.ZERO, Duration.ofMillis(700), Duration.ofMillis(300))));
            return;
        }
        if (!c.combat().canHarm(p, target)) {
            c.h().explainMiss("Sniper Shot", target.getLocation(), 1);
            return;
        }
        double eyeY = target.getEyeLocation().getY();
        boolean head = r.getHitPosition().getY() >= eyeY - 0.3;
        double damage = c.stat("damage") * (head ? c.stat("headshot-multiplier") : 1);
        c.combat().damageExact(p, target, damage, DamageType.ARROW);
        c.combat().launch(target, dir.clone().setY(0).normalize().multiply(c.stat("knockback")).setY(0.25));
        Particles.spawn(end.getWorld(), Particle.BLOCK, end, 40, 0.2, 0.3, 0.2, Material.REDSTONE_BLOCK.createBlockData());
        end.getWorld().playSound(end, Sound.ENTITY_PLAYER_ATTACK_CRIT, 1.5f, 0.6f);
        p.playSound(p.getLocation(), Sound.ENTITY_ARROW_HIT_PLAYER, 1f, head ? 0.6f : 1f);
        if (head) {
            end.getWorld().playSound(end, Sound.BLOCK_ANVIL_LAND, 1.2f, 1.8f);
            p.showTitle(Title.title(Text.mm("<red><bold>HEADSHOT"), Text.mm("<gray>" + Math.round(damage) / 2.0 + " hearts"),
                    Title.Times.times(Duration.ZERO, Duration.ofMillis(1200), Duration.ofMillis(400))));
        } else {
            p.showTitle(Title.title(Text.mm(" "), Text.mm("<gold>Hit <gray>" + Math.round(damage) / 2.0 + " hearts"),
                    Title.Times.times(Duration.ZERO, Duration.ofMillis(900), Duration.ofMillis(300))));
        }
    }
}
