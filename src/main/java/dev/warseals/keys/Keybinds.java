package dev.warseals.keys;

import dev.warseals.Warseals;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Which key fires which ability, per player. Choices are kept on the player (PDC);
 * anything not chosen uses the server default. No two abilities ever share a key.
 */
public final class Keybinds {
    private final Warseals plugin;
    private final Map<KeyAction, NamespacedKey> pdcKeys = new EnumMap<>(KeyAction.class);
    private final Map<UUID, Long> lastSneak = new HashMap<>();
    private final Map<UUID, Boolean> jumpHeld = new HashMap<>();

    public Keybinds(Warseals plugin) {
        this.plugin = plugin;
        for (KeyAction a : KeyAction.values()) pdcKeys.put(a, new NamespacedKey(plugin, "bind_" + a.id().replace('-', '_')));
    }

    /** The abilities this server runs, in menu order. */
    public List<KeyAction> actions() {
        List<KeyAction> out = new ArrayList<>();
        if (plugin.cfg().sealsOn()) { out.add(KeyAction.SEAL_PRIMARY); out.add(KeyAction.SEAL_SECONDARY); }
        if (plugin.cfg().trimsOn()) out.add(KeyAction.TRIM);
        return out;
    }

    public Bind defaultBind(KeyAction a) {
        return Bind.parse(plugin.cfg().defaultBind(a.id(), a.fallback().id())).orElse(a.fallback());
    }

    private Bind stored(Player p, KeyAction a) {
        if (!plugin.cfg().keybindsCustom()) return null;
        return Bind.parse(p.getPersistentDataContainer().get(pdcKeys.get(a), PersistentDataType.STRING)).orElse(null);
    }

    /** Every ability's key for this player, with clashes resolved: chosen keys win over defaults. */
    public Map<KeyAction, Bind> all(Player p) {
        Map<KeyAction, Bind> out = new EnumMap<>(KeyAction.class);
        Set<Bind> used = EnumSet.noneOf(Bind.class);
        List<KeyAction> later = new ArrayList<>();
        for (KeyAction a : KeyAction.values()) {
            Bind b = stored(p, a);
            if (b != null && used.add(b)) out.put(a, b); else later.add(a);
        }
        for (KeyAction a : later) {
            Bind b = defaultBind(a);
            while (used.contains(b)) b = b.next();
            used.add(b);
            out.put(a, b);
        }
        return out;
    }

    public Bind get(Player p, KeyAction a) { return all(p).get(a); }

    public String label(Player p, KeyAction a) { return get(p, a).label(); }

    /** Puts the ability on that key. Whatever had the key takes this ability's old key. Returns the ability swapped, or null. */
    public KeyAction set(Player p, KeyAction a, Bind b) {
        Map<KeyAction, Bind> now = all(p);
        KeyAction clash = null;
        for (Map.Entry<KeyAction, Bind> en : now.entrySet()) if (en.getKey() != a && en.getValue() == b) clash = en.getKey();
        if (clash != null) now.put(clash, now.get(a));
        now.put(a, b);
        for (Map.Entry<KeyAction, Bind> en : now.entrySet()) {
            p.getPersistentDataContainer().set(pdcKeys.get(en.getKey()), PersistentDataType.STRING, en.getValue().id());
        }
        changed(p);
        return clash;
    }

    public void reset(Player p) {
        for (NamespacedKey k : pdcKeys.values()) p.getPersistentDataContainer().remove(k);
        changed(p);
    }

    /** The seal item's description lists the keys, so refresh it. */
    private void changed(Player p) {
        if (plugin.cfg().sealsOn() && plugin.store().hasSeal(p) && plugin.store().findOwnSealSlot(p) >= 0) plugin.store().refreshSeal(p);
    }

    /**
     * The player pressed this key: fire the ability on it, if it can fire right now.
     * Returns true when the key was used up (the caller cancels the normal action).
     */
    public boolean press(Player p, Bind b) {
        if (!p.hasPermission("warseals.use")) return false;
        for (Map.Entry<KeyAction, Bind> en : all(p).entrySet()) {
            if (en.getValue() != b) continue;
            KeyAction a = en.getKey();
            // Silence's Warden Mode takes over all three keys
            if (plugin.cfg().trimsOn() && plugin.trims().warden().active(p)) {
                plugin.trims().warden().use(p, switch (a) {
                    case SEAL_PRIMARY -> dev.warseals.trim.ability.WardenMode.Move.SLAM;
                    case SEAL_SECONDARY -> dev.warseals.trim.ability.WardenMode.Move.SHRIEK;
                    default -> dev.warseals.trim.ability.WardenMode.Move.SCREECH;
                });
                return true;
            }
            if (a.seal()) {
                if (!plugin.cfg().sealsOn() || !plugin.store().sealInOffhand(p)) return false;
                plugin.abilities().activate(p, a.slot());
                return true;
            }
            if (!plugin.cfg().trimsOn() || plugin.trims().trim(p) == null) return false;
            plugin.trims().activate(p);
            return true;
        }
        return false;
    }

    /** True on the second sneak tap within 350 ms. */
    public boolean doubleSneak(Player p) {
        long now = System.currentTimeMillis();
        Long last = lastSneak.put(p.getUniqueId(), now);
        if (last != null && now - last < 350) { lastSneak.remove(p.getUniqueId()); return true; }
        return false;
    }

    /** Tracks the jump key; true only on the moment it goes down. */
    public boolean jumpPressed(Player p, boolean jumpNow) {
        Boolean before = jumpHeld.put(p.getUniqueId(), jumpNow);
        return jumpNow && (before == null || !before);
    }

    public void forget(UUID id) { lastSneak.remove(id); jumpHeld.remove(id); }
}
