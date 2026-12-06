package dev.warseals.ability;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** "Armed" empowered-hit states and short immunities, per player. */
public final class HitState {
    private static final class Armed {
        int barbedCharges; long barbedUntil;
        long mailUntil;
        double knaveBonus; long knaveUntil;
        long critUntil;
        long noFallUntil;
        long exposedUntil; double exposedExtra;
    }

    private final Map<UUID, Armed> state = new HashMap<>();

    private Armed get(UUID id) { return state.computeIfAbsent(id, k -> new Armed()); }
    private static long now() { return System.currentTimeMillis(); }

    public void armBarbed(UUID id, int charges, double seconds) { Armed a = get(id); a.barbedCharges = charges; a.barbedUntil = now() + (long) (seconds * 1000); }
    public boolean barbedArmed(UUID id) { Armed a = state.get(id); return a != null && a.barbedCharges > 0 && a.barbedUntil > now(); }
    public boolean useBarbed(UUID id) { if (!barbedArmed(id)) return false; get(id).barbedCharges--; return true; }

    public void armMail(UUID id, double seconds) { get(id).mailUntil = now() + (long) (seconds * 1000); }
    public boolean mailArmed(UUID id) { Armed a = state.get(id); return a != null && a.mailUntil > now(); }
    public boolean useMail(UUID id) { if (!mailArmed(id)) return false; get(id).mailUntil = 0; return true; }

    public void armKnave(UUID id, double bonus, double seconds) { Armed a = get(id); a.knaveBonus = bonus; a.knaveUntil = now() + (long) (seconds * 1000); }
    public double useKnave(UUID id) {
        Armed a = state.get(id);
        if (a == null || a.knaveUntil <= now()) return 0;
        a.knaveUntil = 0;
        return a.knaveBonus;
    }

    public void armCrit(UUID id, double seconds) { get(id).critUntil = now() + (long) (seconds * 1000); }
    public boolean useCrit(UUID id) { Armed a = state.get(id); if (a == null || a.critUntil <= now()) return false; a.critUntil = 0; return true; }

    public void noFall(UUID id, double seconds) { get(id).noFallUntil = now() + (long) (seconds * 1000); }
    public boolean noFall(UUID id) { Armed a = state.get(id); return a != null && a.noFallUntil > now(); }

    public void expose(UUID id, double seconds, double extraDamageTaken) {
        Armed a = get(id); a.exposedUntil = now() + (long) (seconds * 1000); a.exposedExtra = extraDamageTaken;
    }
    /** Multiplier for damage this entity takes (1.0 when not Exposed). */
    public double incomingMultiplier(UUID id) {
        Armed a = state.get(id);
        return a != null && a.exposedUntil > now() ? 1 + a.exposedExtra : 1.0;
    }
    public boolean exposed(UUID id) { Armed a = state.get(id); return a != null && a.exposedUntil > now(); }

    public void clear(UUID id) { state.remove(id); }
}
