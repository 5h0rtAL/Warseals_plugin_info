package dev.warseals.trim;

import dev.warseals.Warseals;
import dev.warseals.ability.AbilityContext;
import dev.warseals.combat.CombatService;
import dev.warseals.combat.StatusService;
import dev.warseals.fx.Fx;
import dev.warseals.item.Text;
import org.bukkit.entity.Player;

import java.util.function.IntPredicate;

/** What a trim ability gets: its player, its numbers (trims.<id>.ability.*) and the shared helpers. */
public record TrimContext(Warseals plugin, Player player, TrimType type) {
    public double stat(String key) { return plugin.cfg().trimStat(type, "ability." + key); }
    public int ticks(String key) { return (int) Math.round(stat(key) * 20); }
    public boolean flag(String key, boolean def) { return plugin.cfg().trimFlag(type, "ability." + key, def); }

    public CombatService combat() { return plugin.combat(); }
    public StatusService status() { return plugin.status(); }
    public Fx fx() { return plugin.fx(); }
    public TrimService trims() { return plugin.trims(); }

    /** Aiming, ray traces, repeat and later, shared with the seal abilities. */
    public AbilityContext h() { return new AbilityContext(plugin, player, null, null, null); }

    public void repeat(int period, IntPredicate body) { h().repeat(period, body); }
    public void later(int delay, Runnable r) { h().later(delay, r); }

    public void fail(String reason) { plugin.abilities().notice(player, Text.mm("<red>" + reason)); }
}
