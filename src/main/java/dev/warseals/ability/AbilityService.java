package dev.warseals.ability;

import dev.warseals.fx.Particles;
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
    private final Map<String, Long> cooldownTotal = new HashMap<>();   // "uuid:slot" -> full cooldown, for the HUD bar
    private final java.util.Set<String> cooling = new java.util.HashSet<>(); // keys on cooldown at the last HUD tick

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
        if (plugin.cfg().trimsOn() && plugin.trims().warden().active(p)) {
            notice(p, Text.mm(dev.warseals.trim.ability.WardenMode.silencedMessage()));
            return;
        }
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
        cooldownTotal.put(p.getUniqueId() + ":" + slot.configKey(), (long) (secs * 1000));
        if (plugin.cfg().visual("cast-flourish")) plugin.fx().cast(p.getLocation(), type.color().value());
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
                readyPings(p);
                combatNotice(p);
                if (noticeUntil.getOrDefault(p.getUniqueId(), 0L) > now) continue;
                boolean seal = plugin.cfg().sealsOn() && plugin.store().sealInOffhand(p);
                String trim = joinHud(plugin.mythicPowers().hud(p), plugin.trims().hud(p));
                long mark = plugin.combat().markRemainingMillis(p);
                if (!seal) {
                    String combat = mark > 0 && plugin.cfg().combatTimerShown() ? "<red>⚔ Combat " + seconds(mark) + "s" : null;
                    if (trim == null && combat == null) continue;
                    p.sendActionBar(Text.mm(trim == null ? combat : combat == null ? trim : trim + " <dark_gray>| " + combat));
                    continue;
                }
                Component bar = hud(p);
                p.sendActionBar(trim == null ? bar : bar.append(Text.mm(" <dark_gray>| " + trim)));
            }
        }, 20, 10);
    }

    private static String joinHud(String a, String b) {
        if (a == null) return b;
        return b == null ? a : a + " <dark_gray>| " + b;
    }

    private final java.util.Set<java.util.UUID> inCombat = new java.util.HashSet<>();

    /** Tells a player when they enter and leave combat (the combat timer). */
    private void combatNotice(Player p) {
        boolean now = plugin.combat().isMarked(p);
        boolean was = inCombat.contains(p.getUniqueId());
        if (now == was) return;
        if (now) inCombat.add(p.getUniqueId()); else inCombat.remove(p.getUniqueId());
        if (!plugin.cfg().combatMessages()) return;
        if (now) {
            p.sendMessage(Text.msg("<red>⚔ You are in combat. <gray>" + (plugin.cfg().combatLogKills()
                    ? "Logging out before the timer runs out kills you." : "The timer resets every time you fight.")));
            p.playSound(p.getLocation(), org.bukkit.Sound.ITEM_ARMOR_EQUIP_IRON, 0.6f, 0.8f);
        } else {
            p.sendMessage(Text.msg("<green>You are no longer in combat."));
        }
    }

    public void forgetCombat(java.util.UUID id) { inCombat.remove(id); }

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
        if (mark > 0 && plugin.cfg().combatTimerShown()) sb.append(" <dark_gray>| <red>⚔ Combat ").append(seconds(mark)).append("s");
        return Text.mm(sb.toString());
    }

    private String state(Player p, AbilitySlot slot) {
        long left = remainingMillis(p, slot);
        if (left <= 0) return "<green>READY";
        long total = cooldownTotal.getOrDefault(p.getUniqueId() + ":" + slot.configKey(), left);
        return bar(left, total) + " <gray>" + seconds(left) + "s";
    }

    /** A 10-segment cooldown bar: filled part is the time already waited. */
    public static String bar(long left, long total) {
        int filled = total <= 0 ? 10 : (int) Math.round(10.0 * (total - left) / total);
        filled = Math.max(0, Math.min(10, filled));
        return "<white>" + "|".repeat(filled) + "<dark_gray>" + "|".repeat(10 - filled);
    }

    /** A soft chime and sparkle, for the player only, when one of their abilities comes off cooldown. */
    private void readyPings(Player p) {
        if (!plugin.cfg().visual("ready-ping")) return;
        String id = p.getUniqueId().toString();
        if (plugin.cfg().sealsOn() && plugin.store().sealInOffhand(p) && !plugin.store().tarnished(p)) {
            SealType type = plugin.store().type(p);
            for (AbilitySlot slot : AbilitySlot.values()) ping(p, id + ":" + slot.configKey(), remainingMillis(p, slot), type.color().value());
        }
        dev.warseals.trim.TrimType t = plugin.cfg().trimsOn() ? plugin.trims().trim(p) : null;
        if (t != null) ping(p, id + ":trim", plugin.trims().remainingMillis(p), t.rgb());
    }

    private void ping(Player p, String key, long left, int rgb) {
        if (left > 0) { cooling.add(key); return; }
        if (!cooling.remove(key)) return;
        p.playSound(p.getLocation(), org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f, 1.7f);
        org.bukkit.Location at = p.getLocation().add(0, 1, 0);
        Particles.spawnFor(p, org.bukkit.Particle.DUST, at, 12, 0.45, 0.5, 0.45, 0, dev.warseals.fx.Fx.dust(rgb, 1.0f));
        Particles.spawnFor(p, org.bukkit.Particle.END_ROD, at, 4, 0.3, 0.4, 0.3, 0.01, null);
    }

    private static long seconds(long millis) { return (millis + 999) / 1000; }

    public void forget(UUID id) {
        noticeUntil.remove(id);
        cooling.removeIf(k -> k.startsWith(id.toString()));
        cooldownTotal.keySet().removeIf(k -> k.startsWith(id.toString()));
    }
}
