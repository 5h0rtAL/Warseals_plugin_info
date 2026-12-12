package dev.warseals.ability;

import dev.warseals.Warseals;
import dev.warseals.ability.impl.*;
import dev.warseals.item.Text;
import dev.warseals.model.AbilitySlot;
import dev.warseals.model.SealType;
import dev.warseals.model.Tier;
import dev.warseals.rules.Cooldowns;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Activation rules, cooldowns and the action-bar HUD. */
public final class AbilityService {
    private final Warseals plugin;
    private final Cooldowns cooldowns = new Cooldowns();
    private final Map<SealType, Ability[]> registry = new EnumMap<>(SealType.class);
    private final Map<UUID, Long> noticeUntil = new HashMap<>();

    public AbilityService(Warseals plugin) {
        this.plugin = plugin;
        registry.put(SealType.PYREBRAND, new Ability[]{new PyreCharge(), new Siegefire()});
        registry.put(SealType.TEMPEST, new Ability[]{new HeraldsArc(), new TourneyRing()});
        registry.put(SealType.BLOODTITHE, new Ability[]{new BarbedEdge(), new TitheOfBlood()});
        registry.put(SealType.GIANTSBLOOD, new Ability[]{new SunderingBlow(), new Mailbreaker()});
        registry.put(SealType.NIGHTSHROUD, new Ability[]{new KnavesStep(), new AbyssMaw()});
        registry.put(SealType.WINTERBOUND, new Ability[]{new HoarfrostPikes(), new RimeShackles()});
    }

    public void activate(Player p, AbilitySlot slot) {
        if (!p.hasPermission("warseals.use") || !plugin.cfg().sealsOn()) return;
        SealType type = plugin.store().type(p);
        Tier tier = plugin.store().tier(p);
        if (plugin.store().tarnished(p)) { notice(p, Text.mm("<gray>Your seal is Tarnished. Earn back Valor with a Writ of Absolution.")); return; }
        if (!plugin.cfg().enabled(type)) { notice(p, Text.mm("<red>The " + type.displayName() + " is disabled on this server.")); return; }
        if (slot == AbilitySlot.SECONDARY && !tier.atLeast(Tier.KNIGHT)) {
            notice(p, Text.mm("<red>" + type.abilityName(slot) + " unlocks at Knight rank (Accolade Scroll)."));
            return;
        }
        long now = System.currentTimeMillis();
        long left = cooldowns.remainingMillis(p.getUniqueId(), slot.configKey(), now);
        if (left > 0 && !p.hasPermission("warseals.bypass.cooldown")) {
            notice(p, Text.mm("<red>" + type.abilityName(slot) + " is ready in " + seconds(left) + "s."));
            return;
        }
        AbilityContext ctx = new AbilityContext(plugin, p, type, tier, slot);
        boolean fired;
        try {
            fired = registry.get(type)[slot.ordinal()].activate(ctx);
        } catch (RuntimeException e) {
            plugin.getLogger().warning("Ability " + type.abilityName(slot) + " failed for " + p.getName() + ": " + e);
            fired = false;
        }
        if (!fired) return;
        double secs = plugin.cfg().cooldownSeconds(type, slot, tier)
                * plugin.cfg().valorRules().cooldownMultiplier(plugin.store().valor(p));
        cooldowns.start(p.getUniqueId(), slot.configKey(), (long) (secs * 1000), now);
    }

    public long remainingMillis(Player p, AbilitySlot slot) {
        return cooldowns.remainingMillis(p.getUniqueId(), slot.configKey(), System.currentTimeMillis());
    }

    public void resetCooldowns(Player p) { cooldowns.clear(p.getUniqueId()); }

    /** Shows a message on the action bar and holds the HUD back briefly so it can be read. */
    public void notice(Player p, Component c) {
        p.sendActionBar(c);
        noticeUntil.put(p.getUniqueId(), System.currentTimeMillis() + 1500);
    }

    public void startHud() {
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            long now = System.currentTimeMillis();
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (noticeUntil.getOrDefault(p.getUniqueId(), 0L) > now) continue;
                boolean seal = plugin.cfg().sealsOn() && plugin.store().sealInOffhand(p);
                String trim = plugin.trims().hud(p);
                if (!seal && trim == null) continue;
                if (!seal) { p.sendActionBar(Text.mm(trim)); continue; }
                Component bar = hud(p);
                p.sendActionBar(trim == null ? bar : bar.append(Text.mm(" <dark_gray>| " + trim)));
            }
        }, 20, 10);
    }

    private Component hud(Player p) {
        int valor = plugin.store().valor(p);
        if (plugin.store().tarnished(p)) return Text.mm("<gray>Tarnished seal <dark_gray>| <red>Valor 0");
        SealType type = plugin.store().type(p);
        Tier tier = plugin.store().tier(p);
        String c = type.color().asHexString();
        StringBuilder sb = new StringBuilder();
        sb.append("<").append(c).append(">⚔ ").append(type.abilityName(AbilitySlot.PRIMARY)).append(" ")
                .append(state(p, AbilitySlot.PRIMARY)).append("</").append(c).append(">");
        sb.append(" <dark_gray>| ");
        if (tier.atLeast(Tier.KNIGHT)) {
            sb.append("<").append(c).append(">✦ ").append(type.abilityName(AbilitySlot.SECONDARY)).append(" ")
                    .append(state(p, AbilitySlot.SECONDARY)).append("</").append(c).append(">");
        } else {
            sb.append("<dark_gray>✦ locked");
        }
        sb.append(" <dark_gray>| <red>❤ ").append(valor);
        if (type == SealType.NIGHTSHROUD) {
            if (plugin.hits().exposed(p.getUniqueId())) sb.append(" <dark_gray>| <yellow>◉ Exposed");
            else if (plugin.passives().sunlit(p)) sb.append(" <dark_gray>| <gold>☀ Sunlit");
        }
        long mark = plugin.combat().markRemainingMillis(p);
        if (mark > 0) sb.append(" <dark_gray>| <gold>⚑ ").append(seconds(mark)).append("s");
        return Text.mm(sb.toString());
    }

    private String state(Player p, AbilitySlot slot) {
        long left = remainingMillis(p, slot);
        return left > 0 ? "<gray>" + seconds(left) + "s" : "<green>READY";
    }

    private static long seconds(long millis) { return (millis + 999) / 1000; }

    public void forget(UUID id) { noticeUntil.remove(id); }
}
