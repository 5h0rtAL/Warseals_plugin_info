package dev.warseals.fx;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.concurrent.ThreadLocalRandom;

/**
 * The one place ability effects are spawned. Each call emits the vanilla particle it asks for, then a refined
 * layer on top: embers that trail off flames, crystal dust for frost, mist for smoke, a white-hot core for
 * sparks, and tiny glints on coloured dust. The extra layer is stochastic, so a single-point ring or
 * stream stays sparse rather than doubling everywhere.
 */
public final class Particles {
    /** Hard cap on extra particles per call, so a big burst can't flood a client. */
    private static final int MAX_EXTRA = 48;

    /** Off means only the vanilla particle is emitted, for servers whose players want fewer particles. */
    private static volatile boolean refined = true;

    private Particles() { }

    public static void setRefined(boolean on) { refined = on; }

    /** Where a spawned particle goes: the whole world, or only one player. */
    @FunctionalInterface
    private interface Emit {
        void at(Particle p, double x, double y, double z, int count, double dx, double dy, double dz, double speed, Object data);
    }

    // ------------------------------------------------------------------ world

    public static void spawn(World w, Particle p, Location l, int count) {
        spawn(w, p, l, count, 0, 0, 0, 0, null);
    }

    public static void spawn(World w, Particle p, Location l, int count, double dx, double dy, double dz, double speed) {
        spawn(w, p, l, count, dx, dy, dz, speed, null);
    }

    /** Bukkit's offset-plus-data form (no extra speed), used for block and item particles. */
    public static void spawn(World w, Particle p, Location l, int count, double dx, double dy, double dz, Object data) {
        spawn(w, p, l, count, dx, dy, dz, 0, data);
    }

    public static void spawn(World w, Particle p, Location l, int count, double dx, double dy, double dz, double speed, Object data) {
        spawn(w, p, l.getX(), l.getY(), l.getZ(), count, dx, dy, dz, speed, data);
    }

    public static void spawn(World w, Particle p, double x, double y, double z, int count, double dx, double dy, double dz, double speed) {
        spawn(w, p, x, y, z, count, dx, dy, dz, speed, null);
    }

    public static void spawn(World w, Particle p, double x, double y, double z, int count, double dx, double dy, double dz, double speed, Object data) {
        Emit emit = (pt, ex, ey, ez, c, ddx, ddy, ddz, s, d) -> w.spawnParticle(pt, ex, ey, ez, c, ddx, ddy, ddz, s, d);
        emit.at(p, x, y, z, count, dx, dy, dz, speed, data);
        refine(emit, p, x, y, z, count, dx, dy, dz, speed, data);
    }

    // ------------------------------------------------------------------ one player

    public static void spawnFor(Player pl, Particle p, Location l, int count, double dx, double dy, double dz, double speed) {
        spawnFor(pl, p, l, count, dx, dy, dz, speed, null);
    }

    public static void spawnFor(Player pl, Particle p, Location l, int count, double dx, double dy, double dz, double speed, Object data) {
        Emit emit = (pt, ex, ey, ez, c, ddx, ddy, ddz, s, d) -> pl.spawnParticle(pt, ex, ey, ez, c, ddx, ddy, ddz, s, d);
        emit.at(p, l.getX(), l.getY(), l.getZ(), count, dx, dy, dz, speed, data);
        refine(emit, p, l.getX(), l.getY(), l.getZ(), count, dx, dy, dz, speed, data);
    }

    // ------------------------------------------------------------------ the refined layer

    private static void refine(Emit emit, Particle p, double x, double y, double z, int count, double dx, double dy, double dz, double speed, Object data) {
        if (!refined || count <= 0) return;
        switch (p) {
            case FLAME -> embers(emit, x, y, z, count, dx, dy, dz, 0.35, 0xFFC040, 0x5A1A00);
            case SOUL_FIRE_FLAME -> embers(emit, x, y, z, count, dx, dy, dz, 0.35, 0x8FF0FF, 0x1B3B5A);
            case SNOWFLAKE -> {
                embers(emit, x, y, z, count, dx, dy, dz, 0.5, 0xFFFFFF, 0x7FC8F0);
                glints(emit, x, y, z, count, dx, dy, dz, 0.12);
            }
            case CLOUD, SMOKE, LARGE_SMOKE, POOF, CAMPFIRE_COSY_SMOKE, CAMPFIRE_SIGNAL_SMOKE, WHITE_ASH -> {
                mist(emit, x, y, z, count, dx, dy, dz, 0.4);
            }
            case ELECTRIC_SPARK -> {
                core(emit, x, y, z, count, dx, dy, dz, 0.35, 0xFFFFFF);
                glints(emit, x, y, z, count, dx, dy, dz, 0.15);
            }
            case CRIT -> core(emit, x, y, z, count, dx, dy, dz, 0.3, 0xFFE08A);
            case ENCHANT -> embers(emit, x, y, z, count, dx, dy, dz, 0.35, 0xE6B0FF, 0x2A0A4A);
            case PORTAL, REVERSE_PORTAL, SQUID_INK -> embers(emit, x, y, z, count, dx, dy, dz, 0.3, 0xB070FF, 0x14001F);
            case DUST, DUST_COLOR_TRANSITION -> glints(emit, x, y, z, count, dx, dy, dz, 0.1);
            default -> { }
        }
    }

    /** A fading trail: bright at the base, cooling and darkening as it drifts. */
    private static void embers(Emit emit, double x, double y, double z, int count, double dx, double dy, double dz,
                               double ratio, int from, int to) {
        int n = stochastic(count * ratio);
        if (n == 0) return;
        emit.at(Particle.DUST_COLOR_TRANSITION, x, y, z, n, dx * 0.8, dy * 0.6, dz * 0.8, 0, Fx.fade(from, to, 0.9f));
    }

    /** Pale mist that thins out as it rises. */
    private static void mist(Emit emit, double x, double y, double z, int count, double dx, double dy, double dz, double ratio) {
        int n = stochastic(count * ratio);
        if (n == 0) return;
        emit.at(Particle.DUST_COLOR_TRANSITION, x, y, z, n, dx, dy * 0.5, dz, 0, Fx.fade(0xD8D8D8, 0x5A5A62, 1.0f));
    }

    /** A small hot-white or gold centre inside the main burst, so bursts have a bright core. */
    private static void core(Emit emit, double x, double y, double z, int count, double dx, double dy, double dz, double ratio, int rgb) {
        int n = stochastic(count * ratio);
        if (n == 0) return;
        emit.at(Particle.DUST, x, y, z, n, dx * 0.5, dy * 0.5, dz * 0.5, 0, Fx.dust(rgb, 0.6f));
    }

    /** Sparse white glints, the sparkle that makes coloured dust and crystals read as detailed. */
    private static void glints(Emit emit, double x, double y, double z, int count, double dx, double dy, double dz, double ratio) {
        int n = Math.min(MAX_EXTRA, stochastic(count * ratio));
        if (n == 0) return;
        emit.at(Particle.END_ROD, x, y, z, n, dx, dy, dz, 0.01, null);
    }

    /** Rounds a fractional expected count up or down at random, so the average matches but single points still work. */
    static int stochastic(double expected) {
        double e = Math.min(MAX_EXTRA, expected);
        int base = (int) Math.floor(e);
        return base + (ThreadLocalRandom.current().nextDouble() < e - base ? 1 : 0);
    }

}
