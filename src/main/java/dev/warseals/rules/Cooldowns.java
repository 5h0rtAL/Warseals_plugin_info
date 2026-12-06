package dev.warseals.rules;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Per-player, per-key cooldown timers. */
public final class Cooldowns {
    private final Map<UUID, Map<String, Long>> readyAt = new HashMap<>();

    public long remainingMillis(UUID player, String key, long now) {
        Map<String, Long> m = readyAt.get(player);
        if (m == null) return 0;
        Long t = m.get(key);
        return t == null ? 0 : Math.max(0, t - now);
    }

    public void start(UUID player, String key, long durationMillis, long now) {
        readyAt.computeIfAbsent(player, k -> new HashMap<>()).put(key, now + durationMillis);
    }

    public void clear(UUID player) { readyAt.remove(player); }
}
