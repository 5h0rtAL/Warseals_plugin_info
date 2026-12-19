package dev.warseals.config;

import dev.warseals.model.AbilitySlot;
import dev.warseals.model.SealType;
import dev.warseals.model.Tier;
import dev.warseals.rules.StatValue;
import dev.warseals.rules.ValorRules;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.HashMap;
import java.util.Map;
import java.util.logging.Logger;

/** Typed, cached view over config.yml. Rebuilt on /sealadmin reload. */
public final class SealsConfig {
    private final FileConfiguration cfg;
    private final Logger log;
    private final Map<String, StatValue> cache = new HashMap<>();
    private final ValorRules valorRules;

    public SealsConfig(FileConfiguration cfg, Logger log) {
        this.cfg = cfg;
        this.log = log;
        this.valorRules = new ValorRules(cfg.getInt("valor.start", 5), cfg.getInt("valor.max", 10));
    }

    public FileConfiguration raw() { return cfg; }

    // ---- Mythical Weapons ----
    public boolean mythicsEnabled() { return cfg.getBoolean("enable-mythical-weapons", true); }
    public boolean mythicsUnique() { return cfg.getBoolean("mythical-weapons-unique-per-world", true); }
    public boolean altarGuiTexture() { return cfg.getBoolean("mythics.altar-gui-texture", true); }
    /** A number for one weapon: mythics.weapons.<weapon>.<key>. */
    public double mythicNum(String weapon, String key, double def) { return cfg.getDouble("mythics.weapons." + weapon + "." + key, def); }
    /** A global mythic setting: mythics.<key>. */
    public double mythicGlobal(String key, double def) { return cfg.getDouble("mythics." + key, def); }
    public ConfigurationSection altarRecipes() { return cfg.getConfigurationSection("altar-recipes"); }
    public ValorRules valorRules() { return valorRules; }

    // ---- per-seal stats ----
    public boolean enabled(SealType type) { return cfg.getBoolean("seals." + type.id() + ".enabled", true); }
    /** A yes/no setting under seals.<seal>.<path>. */
    public boolean sealFlag(SealType type, String path, boolean def) { return cfg.getBoolean("seals." + type.id() + "." + path, def); }
    /** Whether the gameplay perk of this seal or trim (by id) is on: perks.<id>. */
    public boolean perk(String id) { return cfg.getBoolean("perks." + id, true); }
    /** A number for a gameplay perk: perks.numbers.<key>. */
    public double perkNum(String key, double def) { return cfg.getDouble("perks.numbers." + key, def); }
    /** A yes/no setting under visuals.<key>. */
    public boolean visual(String key) { return cfg.getBoolean("visuals." + key, true); }

    public double stat(SealType type, AbilitySlot slot, String key, Tier tier) {
        return stat(type, slot.configKey(), key, tier);
    }

    public double passive(SealType type, String key, Tier tier) { return stat(type, "passive", key, tier); }

    public double stat(SealType type, String section, String key, Tier tier) {
        String path = "seals." + type.id() + "." + section + "." + key;
        StatValue v = cache.computeIfAbsent(path, p -> {
            Object raw = cfg.get(p);
            if (raw == null) {
                log.warning("Missing config value " + p + ", using 0");
                return StatValue.of(0);
            }
            try {
                return StatValue.of(raw);
            } catch (IllegalArgumentException e) {
                log.warning("Bad config value at " + p + ": " + e.getMessage() + " (using 0)");
                return StatValue.of(0);
            }
        });
        return v.forTier(tier.index());
    }

    public double cooldownSeconds(SealType type, AbilitySlot slot, Tier tier) { return stat(type, slot, "cooldown", tier); }

    // ---- valor ----
    public long repeatKillWindowMillis() { return cfg.getLong("valor.repeat-kill-cooldown-minutes", 30) * 60_000L; }
    public boolean sameIpBlock() { return cfg.getBoolean("valor.same-ip-block", true); }
    public boolean withdrawEnabled() { return cfg.getBoolean("valor.withdraw-enabled", true); }
    public int emberMinVictimValor() { return cfg.getInt("valor.ember-min-victim-valor", 5); }

    // ---- combat ----
    public int battleMarkSeconds() { return cfg.getInt("combat.battle-mark-seconds", 15); }
    public double damageCap() { return cfg.getDouble("combat.damage-cap", 12.0); }
    /** Every ability hit ignores armor, Protection and shields (on by default). */
    public boolean abilitiesPierceArmor() { return cfg.getBoolean("combat.abilities-pierce-armor", true); }
    public boolean combatTimerShown() { return cfg.getBoolean("combat.combat-timer-hud", true); }
    public boolean combatMessages() { return cfg.getBoolean("combat.combat-messages", true); }
    public boolean combatLogKills() { return cfg.getBoolean("combat.combat-log-kills", true); }
    public double trueDamageCap() { return cfg.getDouble("combat.true-damage-cap", 6.0); }
    public int spawnProtectionRadius() { return cfg.getInt("combat.spawn-protection-radius", 50); }
    public boolean hitMobs() { return cfg.getBoolean("combat.abilities-hit-mobs", true); }
    /** Seconds between ender pearl throws; the vanilla value is 1. */
    public double enderPearlCooldown() { return Math.max(0, cfg.getDouble("combat.ender-pearl-cooldown", 1)); }
    public boolean bleedClearedByMilkOrApple() { return cfg.getBoolean("combat.bleed-cleared-by-milk-or-golden-apple", true); }

    // ---- resource pack ----
    public boolean packSelfHost() { return cfg.getBoolean("resource-pack.self-host", true); }
    public int packSelfHostPort() { return cfg.getInt("resource-pack.self-host-port", 8163); }
    public String packUrl() { return cfg.getString("resource-pack.url", ""); }
    public String packSha1() { return cfg.getString("resource-pack.sha1", ""); }
    public boolean packRequired() { return cfg.getBoolean("resource-pack.required", true); }
    public String packPrompt() { return cfg.getString("resource-pack.prompt", "Warseals needs its resource pack."); }

    // ---- systems ----
    /** "both", "seals" or "trims". */
    public String mode() {
        String m = cfg.getString("mode", "both").toLowerCase(java.util.Locale.ROOT);
        return m.equals("seals") || m.equals("trims") ? m : "both";
    }
    public boolean sealsOn() { return !mode().equals("trims"); }
    public boolean trimsOn() { return !mode().equals("seals"); }

    // ---- trims ----
    public boolean trimEnabled(dev.warseals.trim.TrimType t) { return cfg.getBoolean("trims." + t.id() + ".enabled", true); }

    // ---- keybinds ----
    public boolean keybindsCustom() { return cfg.getBoolean("keybinds.allow-custom", true); }

    /** The server's default key id for "seal-primary", "seal-secondary" or "trim". */
    public String defaultBind(String action, String fallback) {
        // Older configs set the trim key as trims.key: honour it unless keybinds.trim is set in the file.
        if (action.equals("trim") && cfg.contains("trims.key", true) && !cfg.contains("keybinds.trim", true)) {
            return cfg.getString("trims.key", fallback);
        }
        return cfg.getString("keybinds." + action, fallback);
    }
    /** How many trims one armor trim smithing template applies before it's used up (1 = vanilla). */
    public int trimTemplateUses() { return Math.max(1, cfg.getInt("trims.template-uses", 4)); }
    public int trimPiecesNeeded() { return Math.max(1, Math.min(4, cfg.getInt("trims.pieces-needed", 4))); }
    public boolean trimFlag(dev.warseals.trim.TrimType t, String key, boolean def) { return cfg.getBoolean("trims." + t.id() + "." + key, def); }
    public java.util.List<String> trimList(dev.warseals.trim.TrimType t, String key) { return cfg.getStringList("trims." + t.id() + "." + key); }

    public double trimStat(dev.warseals.trim.TrimType t, String key) {
        String path = "trims." + t.id() + "." + key;
        StatValue v = cache.computeIfAbsent(path, p -> {
            Object raw = cfg.get(p);
            if (raw == null) {
                log.warning("Missing config value " + p + ", using 0");
                return StatValue.of(0);
            }
            try {
                return StatValue.of(raw);
            } catch (IllegalArgumentException e) {
                log.warning("Bad config value at " + p + ": " + e.getMessage() + " (using 0)");
                return StatValue.of(0);
            }
        });
        return v.forTier(0);
    }

    public ConfigurationSection recipes() { return cfg.getConfigurationSection("recipes"); }
}
