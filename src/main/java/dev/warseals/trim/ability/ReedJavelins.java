package dev.warseals.trim.ability;

import dev.warseals.fx.Particles;
import dev.warseals.Warseals;
import dev.warseals.item.Text;
import dev.warseals.trim.TrimContext;
import dev.warseals.trim.TrimType;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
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
 * Dune: Reed Javelins. Draw 6 sugar cane rods that fan out behind your shoulders; every punch throws one
 * like a javelin. A hit deals armor-piercing damage and sends the target flying. Thrown rods don't come back.
 */
public final class ReedJavelins {
    private static final Particle.DustOptions SAND = new Particle.DustOptions(Color.fromRGB(0xD9C27E), 1.0f);
    private static final Particle.DustOptions CANE = new Particle.DustOptions(Color.fromRGB(0x8FC24A), 0.9f);

    private static final class Javelin {
        final UUID owner;
        final ItemDisplay display;
        Location pos;
        Vector vel;
        double travelled;
        int age;
        int stuck = -1;           // ticks left stuck in the ground, or -1 while flying
        Javelin(UUID owner, ItemDisplay d, Location pos, Vector vel) { this.owner = owner; this.display = d; this.pos = pos; this.vel = vel; }
    }

    private static final class Quiver {
        final List<ItemDisplay> rods = new ArrayList<>();
        final int total;
        long until;
        long lastThrow;
        Quiver(int total) { this.total = total; }
    }

    private final Warseals plugin;
    private final Map<UUID, Quiver> quivers = new HashMap<>();
    private final List<Javelin> flying = new ArrayList<>();

    public ReedJavelins(Warseals plugin) { this.plugin = plugin; }

    private double stat(String key) { return plugin.cfg().trimStat(TrimType.DUNE, "ability." + key); }

    public boolean draw(TrimContext c) {
        Player p = c.player();
        dismiss(p);
        int n = Math.max(1, (int) c.stat("javelins"));
        Quiver q = new Quiver(n);
        q.until = System.currentTimeMillis() + (long) (c.stat("duration") * 1000);
        for (int i = 0; i < n; i++) {
            ItemDisplay d = p.getWorld().spawn(p.getLocation().add(0, 1.2, 0), ItemDisplay.class, e -> {
                e.setItemStack(new ItemStack(Material.SUGAR_CANE));
                e.setPersistent(false);
                e.setTeleportDuration(1);
            });
            c.fx().track(d, (int) (c.stat("duration") * 20) + 200);
            q.rods.add(d);
        }
        quivers.put(p.getUniqueId(), q);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BAMBOO_PLACE, 1.4f, 0.8f);
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_ARMOR_EQUIP_LEATHER, 1f, 0.7f);
        Particles.spawn(p.getWorld(), Particle.BLOCK, p.getLocation().add(0, 1, 0), 30, 0.5, 0.5, 0.5, Material.SAND.createBlockData());
        plugin.abilities().notice(p, Text.mm("<#D9C27E>" + n + " reed javelins for " + (int) c.stat("duration") + "s. Punch to throw."));
        return true;
    }

    /** A punch: throw the next javelin. */
    public void punch(Player p) {
        Quiver q = quivers.get(p.getUniqueId());
        if (q == null || q.rods.isEmpty()) return;
        long now = System.currentTimeMillis();
        if (now - q.lastThrow < (long) (stat("throw-delay") * 1000)) return;
        q.lastThrow = now;
        ItemDisplay rod = q.rods.remove(q.rods.size() - 1);
        Vector dir = p.getEyeLocation().getDirection().normalize();
        Location start = p.getEyeLocation().add(dir.clone().multiply(0.7)).subtract(0, 0.15, 0);
        rod.setTeleportDuration(1);
        flying.add(new Javelin(p.getUniqueId(), rod, start, dir.multiply(stat("throw-speed"))));
        p.swingMainHand();
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_TRIDENT_THROW, 1.2f, 1.3f);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ARROW_SHOOT, 0.8f, 0.6f);
        if (q.rods.isEmpty()) quivers.remove(p.getUniqueId());
    }

    public void tick(long tick) {
        tickQuivers(tick);
        if (flying.isEmpty()) return;
        double damage = stat("damage"), knock = stat("knockback"), lift = stat("knockback-lift");
        double maxDist = stat("max-distance"), gravity = stat("gravity");
        int stickTicks = (int) Math.round(stat("stuck-seconds") * 20);
        Iterator<Javelin> it = flying.iterator();
        while (it.hasNext()) {
            Javelin j = it.next();
            j.age++;
            if (!j.display.isValid() || j.age > 400) { j.display.remove(); it.remove(); continue; }
            if (j.stuck >= 0) {                                   // stuck in the ground: wait, then crumble
                if (j.stuck-- == 0) {
                    Particles.spawn(j.pos.getWorld(), Particle.DUST, j.pos, 8, 0.15, 0.3, 0.15, 0, CANE);
                    j.display.remove();
                    it.remove();
                }
                continue;
            }
            Player p = Bukkit.getPlayer(j.owner);
            if (p == null) { j.display.remove(); it.remove(); continue; }
            double speed = j.vel.length();
            int steps = Math.max(1, (int) Math.ceil(speed / 0.5));
            Vector step = j.vel.clone().multiply(1.0 / steps);
            boolean done = false;
            for (int i = 0; i < steps && !done; i++) {
                Location next = j.pos.clone().add(step);
                j.travelled += step.length();
                LivingEntity hit = null;
                for (LivingEntity e : next.getNearbyLivingEntities(0.8)) {
                    if (e.equals(p) || !plugin.combat().canHarm(p, e)) continue;
                    hit = e;
                    break;
                }
                if (hit != null) {
                    impale(p, hit, j.vel.clone().normalize(), damage, knock, lift);
                    j.display.remove();
                    it.remove();
                    done = true;
                } else if (next.getBlock().getType().isSolid() || j.travelled >= maxDist) {
                    boolean ground = next.getBlock().getType().isSolid();
                    if (ground) {
                        next.getWorld().playSound(next, Sound.ITEM_TRIDENT_HIT_GROUND, 1f, 1.4f);
                        Particles.spawn(next.getWorld(), Particle.BLOCK, j.pos, 12, 0.2, 0.1, 0.2, next.getBlock().getBlockData());
                        j.stuck = stickTicks;                     // leave it standing in the ground
                    } else {
                        j.display.remove();
                        it.remove();
                    }
                    done = true;
                } else {
                    j.pos = next;
                }
            }
            if (done) continue;
            j.vel.setY(j.vel.getY() - gravity);
            orient(j);
            Particles.spawn(j.pos.getWorld(), Particle.DUST, j.pos, 1, 0.03, 0.03, 0.03, 0, SAND);
        }
    }

    private void impale(Player p, LivingEntity hit, Vector dir, double damage, double knock, double lift) {
        plugin.combat().trueDamageExact(p, hit, damage);
        Vector push = dir.clone().setY(0);
        if (push.lengthSquared() < 1e-4) push = new Vector(0, 0, 0);
        else push.normalize().multiply(knock);
        // set (not add) so a target that is already moving still gets thrown the full distance
        hit.setVelocity(push.setY(lift));
        Location at = hit.getLocation().add(0, 1, 0);
        at.getWorld().playSound(at, Sound.ITEM_TRIDENT_HIT, 1.4f, 0.8f);
        at.getWorld().playSound(at, Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1.4f, 0.7f);
        Particles.spawn(at.getWorld(), Particle.BLOCK, at, 25, 0.3, 0.4, 0.3, Material.SAND.createBlockData());
        Particles.spawn(at.getWorld(), Particle.DUST, at, 12, 0.3, 0.4, 0.3, 0, CANE);
        Particles.spawn(at.getWorld(), Particle.SWEEP_ATTACK, at, 1, 0, 0, 0, 0);
    }

    /** Points a flying javelin along its path. */
    private static void orient(Javelin j) {
        Location l = j.pos.clone();
        l.setYaw(0);
        l.setPitch(0);
        j.display.teleport(l);
        Vector v = j.vel;
        float yaw = (float) Math.atan2(-v.getX(), v.getZ());
        float pitch = (float) Math.atan2(-v.getY(), Math.hypot(v.getX(), v.getZ()));
        // the cane sprite stands upright: tip it forward onto its flight line
        j.display.setTransformation(new Transformation(new Vector3f(),
                new Quaternionf().rotateY(-yaw).rotateX((float) (Math.PI / 2) + pitch).rotateZ((float) (Math.PI / 4)),
                new Vector3f(0.5f, 1.6f, 0.5f), new Quaternionf()));
    }

    /** Rods fan out behind the shoulders, like a quiver of spears, until thrown. */
    private void tickQuivers(long tick) {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, Quiver>> it = quivers.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Quiver> en = it.next();
            Player p = Bukkit.getPlayer(en.getKey());
            Quiver q = en.getValue();
            if (p == null || p.isDead() || q.until <= now || !plugin.trims().has(p, TrimType.DUNE)) {
                q.rods.forEach(ItemDisplay::remove);
                it.remove();
                continue;
            }
            double yaw = Math.toRadians(p.getLocation().getYaw());
            Vector forward = new Vector(-Math.sin(yaw), 0, Math.cos(yaw));
            Vector right = new Vector(-forward.getZ(), 0, forward.getX());
            int n = q.rods.size();
            for (int i = 0; i < n; i++) {
                double spread = n == 1 ? 0 : (i / (double) (n - 1)) * 2 - 1;      // -1 .. 1 across the back
                double sway = Math.sin(tick * 0.1 + i) * 0.03;
                Location at = p.getLocation().add(forward.clone().multiply(-0.35))
                        .add(right.clone().multiply(spread * 0.55))
                        .add(0, 1.35 + (1 - Math.abs(spread)) * 0.15 + sway, 0);
                at.setYaw(0);
                at.setPitch(0);
                ItemDisplay d = q.rods.get(i);
                d.teleport(at);
                d.setTransformation(new Transformation(new Vector3f(),
                        new Quaternionf().rotateY((float) -yaw).rotateZ((float) (-spread * 0.45)).rotateX(-0.25f),
                        new Vector3f(0.45f, 1.4f, 0.45f), new Quaternionf()));
            }
        }
    }

    public String hud(Player p, long now) {
        Quiver q = quivers.get(p.getUniqueId());
        if (q == null || q.until <= now) return null;
        return "<#D9C27E>➶ " + q.rods.size() + "/" + q.total + " " + (q.until - now + 999) / 1000 + "s";
    }

    /** Puts away any javelins still held (death, losing the trim). Thrown ones finish their flight. */
    public void dismiss(Player p) {
        Quiver q = quivers.remove(p.getUniqueId());
        if (q != null) q.rods.forEach(ItemDisplay::remove);
    }
}
