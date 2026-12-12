package dev.warseals.trim.ability;

import dev.warseals.Warseals;
import dev.warseals.item.Text;
import dev.warseals.trim.TrimContext;
import dev.warseals.trim.TrimType;
import org.bukkit.Bukkit;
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
 * Snout: axes float around the player. Each punch throws one; it flies straight, hits harder the
 * further it went, then comes back like a loyalty trident and can be thrown again.
 */
public final class QuadChops {
    private enum Mode { ORBIT, FLYING, RETURNING }

    private static final class Axe {
        final ItemDisplay display;
        Mode mode = Mode.ORBIT;
        Location pos;
        Vector dir;
        double travelled;
        Axe(ItemDisplay d, Location pos) { this.display = d; this.pos = pos; }
    }

    private static final class State {
        final List<Axe> axes = new ArrayList<>();
        long until;
        long lastThrow;
    }

    private final Warseals plugin;
    private final Map<UUID, State> states = new HashMap<>();

    public QuadChops(Warseals plugin) { this.plugin = plugin; }

    public boolean summon(TrimContext c) {
        Player p = c.player();
        dismiss(p);
        State s = new State();
        s.until = System.currentTimeMillis() + (long) (c.stat("duration") * 1000);
        int n = Math.max(1, (int) c.stat("axes"));
        for (int i = 0; i < n; i++) {
            Location at = p.getLocation().add(0, 1, 0);
            ItemDisplay d = p.getWorld().spawn(at, ItemDisplay.class, e -> {
                e.setItemStack(new ItemStack(Material.IRON_AXE));
                e.setPersistent(false);
                e.setTeleportDuration(1);
            });
            c.fx().track(d, (int) (c.stat("duration") * 20) + 200);
            s.axes.add(new Axe(d, at));
        }
        states.put(p.getUniqueId(), s);
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_TRIDENT_RETURN, 1.5f, 0.6f);
        plugin.abilities().notice(p, Text.mm("<#8B5A3C>" + n + " axes for " + (int) c.stat("duration") + "s. Punch to throw."));
        return true;
    }

    /** A punch: throw the next axe that is floating around the player. */
    public void punch(Player p) {
        State s = states.get(p.getUniqueId());
        if (s == null) return;
        long now = System.currentTimeMillis();
        if (now - s.lastThrow < 200) return;
        for (Axe a : s.axes) {
            if (a.mode != Mode.ORBIT) continue;
            a.mode = Mode.FLYING;
            a.dir = p.getEyeLocation().getDirection().normalize();
            a.pos = p.getEyeLocation().add(a.dir.clone().multiply(0.8));
            a.travelled = 0;
            s.lastThrow = now;
            p.getWorld().playSound(p.getLocation(), Sound.ITEM_TRIDENT_THROW, 1f, 0.8f);
            return;
        }
    }

    public void tick(long tick) {
        if (states.isEmpty()) return;
        double speed = plugin.cfg().trimStat(TrimType.SNOUT, "ability.throw-speed");
        double maxDist = plugin.cfg().trimStat(TrimType.SNOUT, "ability.max-distance");
        double base = plugin.cfg().trimStat(TrimType.SNOUT, "ability.base-damage");
        double per = plugin.cfg().trimStat(TrimType.SNOUT, "ability.damage-per-block");
        double cap = plugin.cfg().trimStat(TrimType.SNOUT, "ability.max-damage");
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, State>> it = states.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, State> en = it.next();
            Player p = Bukkit.getPlayer(en.getKey());
            State s = en.getValue();
            if (p == null || p.isDead() || s.until <= now) {
                s.axes.forEach(a -> a.display.remove());
                it.remove();
                continue;
            }
            int orbiting = 0;
            for (Axe a : s.axes) if (a.mode == Mode.ORBIT) orbiting++;
            int slot = 0;
            for (Axe a : s.axes) {
                switch (a.mode) {
                    case ORBIT -> {
                        double ang = tick * 0.15 + (Math.PI * 2 * slot++ / Math.max(1, orbiting));
                        a.pos = p.getLocation().add(Math.cos(ang) * 1.3, 1.1, Math.sin(ang) * 1.3);
                        place(a, (float) -ang, 0f);
                    }
                    case FLYING -> {
                        Location next = a.pos.clone().add(a.dir.clone().multiply(speed));
                        a.travelled += speed;
                        LivingEntity hit = null;
                        for (LivingEntity e : next.getNearbyLivingEntities(1.2)) {
                            if (e.equals(p) || !plugin.combat().canHarm(p, e)) continue;
                            hit = e;
                            break;
                        }
                        if (hit != null) {
                            plugin.combat().damageExact(p, hit, Math.min(cap, base + per * a.travelled), DamageType.PLAYER_ATTACK);
                            hit.getWorld().playSound(hit.getLocation(), Sound.ITEM_AXE_STRIP, 1.5f, 0.6f);
                            hit.getWorld().spawnParticle(Particle.CRIT, hit.getLocation().add(0, 1, 0), 15, 0.3, 0.4, 0.3, 0.2);
                            a.mode = Mode.RETURNING;
                        } else if (next.getBlock().getType().isSolid() || a.travelled >= maxDist) {
                            a.mode = Mode.RETURNING;
                            if (next.getBlock().getType().isSolid()) next.getWorld().playSound(next, Sound.ITEM_TRIDENT_HIT_GROUND, 1f, 0.8f);
                        } else {
                            a.pos = next;
                        }
                        place(a, 0f, (float) (tick * 0.8));
                    }
                    case RETURNING -> {
                        Location home = p.getLocation().add(0, 1.1, 0);
                        Vector to = home.toVector().subtract(a.pos.toVector());
                        if (to.length() < 1.3 || !home.getWorld().equals(a.pos.getWorld())) {
                            a.mode = Mode.ORBIT;
                            p.playSound(p.getLocation(), Sound.ITEM_TRIDENT_RETURN, 0.8f, 1.2f);
                        } else {
                            a.pos = a.pos.clone().add(to.normalize().multiply(Math.min(speed * 1.3, to.length())));
                        }
                        place(a, 0f, (float) (tick * 0.8));
                    }
                }
            }
        }
    }

    private static void place(Axe a, float yaw, float spin) {
        Location l = a.pos.clone();
        l.setYaw(0);
        l.setPitch(0);
        a.display.teleport(l);
        a.display.setTransformation(new Transformation(new Vector3f(),
                new Quaternionf().rotateY(yaw).rotateZ(spin), new Vector3f(0.9f, 0.9f, 0.9f), new Quaternionf()));
    }

    public String hud(Player p, long now) {
        State s = states.get(p.getUniqueId());
        if (s == null || s.until <= now) return null;
        long ready = s.axes.stream().filter(a -> a.mode == Mode.ORBIT).count();
        return "<#8B5A3C>🪓 " + ready + "/" + s.axes.size() + " " + (s.until - now + 999) / 1000 + "s";
    }

    public void dismiss(Player p) {
        State s = states.remove(p.getUniqueId());
        if (s != null) s.axes.forEach(a -> a.display.remove());
    }
}
