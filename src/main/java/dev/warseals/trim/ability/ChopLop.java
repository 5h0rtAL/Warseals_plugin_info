package dev.warseals.trim.ability;

import dev.warseals.fx.Particles;
import dev.warseals.Warseals;
import dev.warseals.trim.TrimContext;
import dev.warseals.trim.TrimType;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Snout: Chop Lop. Throw a spinning golden axe where you look. It breaks the shield of anyone blocking
 * it and hits harder the further it flew. While the ability is ready, a golden axe floats at your side.
 */
public final class ChopLop {
    private static final Particle.DustOptions GOLD = new Particle.DustOptions(Color.fromRGB(0xFFD23F), 1.1f);

    private static final class Throw {
        final UUID owner;
        final ItemDisplay display;
        Location pos;
        Vector vel;
        double travelled;
        int age;
        Throw(UUID owner, ItemDisplay d, Location pos, Vector vel) { this.owner = owner; this.display = d; this.pos = pos; this.vel = vel; }
    }

    private final Warseals plugin;
    private final List<Throw> flying = new ArrayList<>();
    /** The golden axe floating at each ready player's side. */
    private final Map<UUID, ItemDisplay> idle = new HashMap<>();

    public ChopLop(Warseals plugin) { this.plugin = plugin; }

    private double stat(String key) { return plugin.cfg().trimStat(TrimType.SNOUT, "ability." + key); }

    public boolean chopLop(TrimContext c) {
        Player p = c.player();
        dismiss(p);
        Vector dir = p.getEyeLocation().getDirection().normalize();
        Location start = p.getEyeLocation().add(dir.clone().multiply(0.6)).subtract(0, 0.2, 0);
        ItemDisplay d = p.getWorld().spawn(start, ItemDisplay.class, e -> {
            e.setItemStack(new ItemStack(Material.GOLDEN_AXE));
            e.setPersistent(false);
            e.setTeleportDuration(1);
            e.setGlowing(true);
        });
        c.fx().track(d, 200);
        flying.add(new Throw(p.getUniqueId(), d, start, dir.multiply(stat("throw-speed"))));
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_TRIDENT_THROW, 1.2f, 0.7f);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 0.6f);
        p.swingMainHand();
        return true;
    }

    public void tick(long tick) {
        tickIdle(tick);
        if (flying.isEmpty()) return;
        double maxDist = stat("max-distance");
        double base = stat("base-damage"), per = stat("damage-per-block"), cap = stat("max-damage");
        double gravity = stat("gravity");
        int shieldTicks = (int) Math.round(stat("shield-disable-seconds") * 20);
        Iterator<Throw> it = flying.iterator();
        while (it.hasNext()) {
            Throw t = it.next();
            Player p = Bukkit.getPlayer(t.owner);
            t.age++;
            if (p == null || !t.display.isValid() || t.age > 200) { t.display.remove(); it.remove(); continue; }
            // move in a few small steps so a fast axe can't skip through a target
            double speed = t.vel.length();
            int steps = Math.max(1, (int) Math.ceil(speed / 0.5));
            Vector step = t.vel.clone().multiply(1.0 / steps);
            boolean done = false;
            for (int i = 0; i < steps && !done; i++) {
                Location next = t.pos.clone().add(step);
                t.travelled += step.length();
                LivingEntity hit = null;
                for (LivingEntity e : next.getNearbyLivingEntities(0.9)) {
                    if (e.equals(p) || !plugin.combat().canHarm(p, e)) continue;
                    hit = e;
                    break;
                }
                if (hit != null) {
                    strike(p, hit, Math.min(cap, base + per * t.travelled), shieldTicks, t.travelled);
                    done = true;
                } else if (next.getBlock().getType().isSolid() || t.travelled >= maxDist) {
                    next.getWorld().playSound(next, Sound.ITEM_TRIDENT_HIT_GROUND, 1f, 1.2f);
                    shatter(t.pos);
                    done = true;
                } else {
                    t.pos = next;
                }
            }
            if (done) { t.display.remove(); it.remove(); continue; }
            t.vel.setY(t.vel.getY() - gravity);
            Location l = t.pos.clone();
            l.setYaw(0);
            l.setPitch(0);
            t.display.teleport(l);
            float yaw = (float) Math.atan2(-t.vel.getX(), t.vel.getZ());
            t.display.setTransformation(new Transformation(new Vector3f(),
                    new Quaternionf().rotateY(yaw).rotateX((float) (t.age * 0.9)), new Vector3f(1.1f, 1.1f, 1.1f), new Quaternionf()));
            Particles.spawn(t.pos.getWorld(), Particle.DUST, t.pos, 2, 0.05, 0.05, 0.05, 0, GOLD);
            if (t.age % 3 == 0) t.pos.getWorld().playSound(t.pos, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.4f, 1.8f);
        }
    }

    private void strike(Player p, LivingEntity hit, double damage, int shieldTicks, double travelled) {
        if (hit instanceof Player v && v.isBlocking()) {
            v.clearActiveItem();
            v.setCooldown(Material.SHIELD, shieldTicks);
            v.getWorld().playSound(v.getLocation(), Sound.ITEM_SHIELD_BREAK, 1.2f, 0.9f);
            Particles.spawn(v.getWorld(), Particle.ITEM, v.getLocation().add(0, 1.2, 0), 20, 0.3, 0.3, 0.3, 0.1, new ItemStack(Material.SHIELD));
        }
        // a tick later, so the dropped guard can't still catch the blow
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!hit.isValid() || !p.isOnline()) return;
            plugin.combat().damageExact(p, hit, damage, DamageType.PLAYER_ATTACK);
        });
        Location at = hit.getLocation().add(0, 1, 0);
        at.getWorld().playSound(at, Sound.ITEM_AXE_STRIP, 1.5f, 0.6f);
        at.getWorld().playSound(at, Sound.BLOCK_ANVIL_LAND, 0.5f, 1.6f);
        Particles.spawn(at.getWorld(), Particle.CRIT, at, 18, 0.3, 0.4, 0.3, 0.3);
        shatter(at);
        if (travelled >= 15) {
            plugin.abilities().notice(p, dev.warseals.item.Text.mm("<#FFD23F>Chop Lop from " + Math.round(travelled)
                    + " blocks: <white>" + String.format(java.util.Locale.ROOT, "%.1f", damage) + " damage"));
        }
    }

    private static void shatter(Location at) {
        Particles.spawn(at.getWorld(), Particle.ITEM, at, 14, 0.2, 0.2, 0.2, 0.12, new ItemStack(Material.GOLDEN_AXE));
        Particles.spawn(at.getWorld(), Particle.DUST, at, 12, 0.35, 0.35, 0.35, 0, GOLD);
    }

    /** A golden axe hovers at the hip of every Snout player whose Chop Lop is ready. */
    private void tickIdle(long tick) {
        Iterator<Map.Entry<UUID, ItemDisplay>> it = idle.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, ItemDisplay> en = it.next();
            Player p = Bukkit.getPlayer(en.getKey());
            if (p == null || p.isDead() || !ready(p) || !en.getValue().isValid()
                    || !en.getValue().getWorld().equals(p.getWorld())) {
                en.getValue().remove();
                it.remove();
            }
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.isDead() || !ready(p) || p.isInvisible()) continue;
            ItemDisplay d = idle.get(p.getUniqueId());
            float yawRad = (float) Math.toRadians(p.getLocation().getYaw());
            // beside the right hip, bobbing gently
            double side = 0.55;
            Location at = p.getLocation().add(-Math.cos(yawRad) * side, 0.95 + Math.sin(tick * 0.12) * 0.06, -Math.sin(yawRad) * side);
            at.setYaw(0);
            at.setPitch(0);
            if (d == null) {
                d = p.getWorld().spawn(at, ItemDisplay.class, e -> {
                    e.setItemStack(new ItemStack(Material.GOLDEN_AXE));
                    e.setPersistent(false);
                    e.setTeleportDuration(2);
                });
                idle.put(p.getUniqueId(), d);
            } else {
                d.teleport(at);
            }
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf().rotateY(-yawRad).rotateZ((float) Math.toRadians(-35)),
                    new Vector3f(0.6f, 0.6f, 0.6f), new Quaternionf()));
        }
    }

    private boolean ready(Player p) {
        return plugin.trims().has(p, TrimType.SNOUT) && plugin.trims().remainingMillis(p) <= 0;
    }

    /** Removes the floating axe (death, losing the trim, quitting). Thrown axes finish their flight. */
    public void dismiss(Player p) {
        ItemDisplay d = idle.remove(p.getUniqueId());
        if (d != null) d.remove();
    }
}
