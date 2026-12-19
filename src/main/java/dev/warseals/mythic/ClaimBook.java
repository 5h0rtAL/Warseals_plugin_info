package dev.warseals.mythic;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Who has claimed which Mythical Weapon (pure Java; ClaimStore reads and writes it to mythics.yml).
 * World claims: one per weapon for the whole server. Per-player claims: used when weapons are unique per player.
 * Every claim has an instance id; a weapon item whose instance is no longer live shatters.
 */
public final class ClaimBook {
    public record Claim(String weapon, UUID player, String name, long time, UUID instance) { }

    private final Map<String, Claim> world = new LinkedHashMap<>();
    private final Map<UUID, Map<String, Claim>> perPlayer = new LinkedHashMap<>();
    /** Extra live copies handed out by admins. They never block crafting and don't change who holds the craft claim. */
    private final Map<String, Set<UUID>> spares = new LinkedHashMap<>();

    public Optional<Claim> claim(String weapon) { return Optional.ofNullable(world.get(weapon)); }

    public Optional<Claim> claimBy(UUID player, String weapon) {
        Claim w = world.get(weapon);
        if (w != null && w.player().equals(player)) return Optional.of(w);
        return Optional.ofNullable(perPlayer.getOrDefault(player, Map.of()).get(weapon));
    }

    public Map<String, Claim> worldClaims() { return Map.copyOf(world); }

    public Map<UUID, Map<String, Claim>> playerClaims() { return Map.copyOf(perPlayer); }

    public boolean canClaim(String weapon, UUID player, boolean unique) {
        if (unique) return !world.containsKey(weapon);
        return claimBy(player, weapon).isEmpty();
    }

    public Claim record(String weapon, UUID player, String name, long time, boolean unique) {
        Claim c = new Claim(weapon, player, name, time, UUID.randomUUID());
        if (unique) world.put(weapon, c);
        else perPlayer.computeIfAbsent(player, k -> new LinkedHashMap<>()).put(weapon, c);
        return c;
    }

    /** Adds a spare copy of a weapon. Any number can exist; only one craft claim is ever recorded. */
    public UUID grantSpare(String weapon) {
        UUID instance = UUID.randomUUID();
        spares.computeIfAbsent(weapon, k -> new HashSet<>()).add(instance);
        return instance;
    }

    public boolean isLive(String weapon, UUID instance) {
        Claim w = world.get(weapon);
        if (w != null && w.instance().equals(instance)) return true;
        if (spares.getOrDefault(weapon, Set.of()).contains(instance)) return true;
        for (Map<String, Claim> m : perPlayer.values()) {
            Claim c = m.get(weapon);
            if (c != null && c.instance().equals(instance)) return true;
        }
        return false;
    }

    public int reset(String weapon) {
        int n = world.remove(weapon) != null ? 1 : 0;
        n += spares.remove(weapon) == null ? 0 : 1;
        for (Map<String, Claim> m : perPlayer.values()) if (m.remove(weapon) != null) n++;
        perPlayer.values().removeIf(Map::isEmpty);
        return n;
    }

    public int resetAll() {
        int n = world.size() + spares.values().stream().mapToInt(Set::size).sum();
        for (Map<String, Claim> m : perPlayer.values()) n += m.size();
        world.clear();
        perPlayer.clear();
        spares.clear();
        return n;
    }

    // ------------------------------------------------------------------ plain maps for YAML

    public Map<String, Object> save() {
        Map<String, Object> out = new LinkedHashMap<>();
        Map<String, Object> w = new LinkedHashMap<>();
        world.forEach((k, c) -> w.put(k, write(c)));
        out.put("claims", w);
        Map<String, Object> pp = new LinkedHashMap<>();
        perPlayer.forEach((player, m) -> {
            Map<String, Object> mine = new LinkedHashMap<>();
            m.forEach((k, c) -> mine.put(k, write(c)));
            pp.put(player.toString(), mine);
        });
        out.put("per-player", pp);
        Map<String, Object> sp = new LinkedHashMap<>();
        spares.forEach((weapon, set) -> sp.put(weapon, set.stream().map(UUID::toString).toList()));
        out.put("spares", sp);
        return out;
    }

    private static Map<String, Object> write(Claim c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("player", c.player().toString());
        m.put("name", c.name());
        m.put("time", c.time());
        m.put("instance", c.instance().toString());
        return m;
    }

    public static ClaimBook load(Map<String, ?> data) {
        ClaimBook book = new ClaimBook();
        if (data == null) return book;
        if (data.get("claims") instanceof Map<?, ?> w) {
            w.forEach((k, v) -> read(String.valueOf(k), v).ifPresent(c -> book.world.put(c.weapon(), c)));
        }
        if (data.get("per-player") instanceof Map<?, ?> pp) {
            pp.forEach((player, v) -> {
                if (!(v instanceof Map<?, ?> m)) return;
                m.forEach((k, cv) -> read(String.valueOf(k), cv).ifPresent(c ->
                        book.perPlayer.computeIfAbsent(c.player(), x -> new LinkedHashMap<>()).put(c.weapon(), c)));
            });
        }
        if (data.get("spares") instanceof Map<?, ?> sp) {
            sp.forEach((weapon, v) -> {
                if (!(v instanceof List<?> list)) return;
                Set<UUID> set = new HashSet<>();
                for (Object o : list) {
                    try { set.add(UUID.fromString(String.valueOf(o))); } catch (IllegalArgumentException ignored) { }
                }
                if (!set.isEmpty()) book.spares.put(String.valueOf(weapon), set);
            });
        }
        return book;
    }

    private static Optional<Claim> read(String weapon, Object v) {
        if (!(v instanceof Map<?, ?> m)) return Optional.empty();
        try {
            Map<String, Object> s = new HashMap<>();
            m.forEach((k, x) -> s.put(String.valueOf(k), x));
            return Optional.of(new Claim(weapon, UUID.fromString(String.valueOf(s.get("player"))),
                    String.valueOf(s.getOrDefault("name", "?")),
                    s.get("time") instanceof Number n ? n.longValue() : 0L,
                    UUID.fromString(String.valueOf(s.get("instance")))));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
