package dev.warseals.rules;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Remembers who killed whom, to stop Valor farming through repeat kills. */
public final class KillLedger {
    private final long repeatWindowMillis;
    private final Map<String, Long> lastKill = new HashMap<>();

    public KillLedger(long repeatWindowMillis) { this.repeatWindowMillis = repeatWindowMillis; }

    public boolean rewardable(UUID killer, UUID victim, long now) {
        if (killer.equals(victim)) return false;
        Long last = lastKill.get(key(killer, victim));
        return last == null || now - last >= repeatWindowMillis;
    }

    public void record(UUID killer, UUID victim, long now) {
        lastKill.put(key(killer, victim), now);
        lastKill.values().removeIf(t -> now - t >= repeatWindowMillis);
    }

    private static String key(UUID killer, UUID victim) { return killer + ">" + victim; }
}
