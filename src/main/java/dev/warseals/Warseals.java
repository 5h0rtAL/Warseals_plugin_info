package dev.warseals;

import dev.warseals.ability.AbilityService;
import dev.warseals.ability.HitState;
import dev.warseals.ability.Passives;
import dev.warseals.combat.CombatService;
import dev.warseals.combat.StatusService;
import dev.warseals.command.SealAdminCommand;
import dev.warseals.command.SealCommand;
import dev.warseals.config.SealsConfig;
import dev.warseals.data.PlayerStore;
import dev.warseals.data.ValorService;
import dev.warseals.fx.Fx;
import dev.warseals.gui.AdminMenus;
import dev.warseals.gui.GuiListener;
import dev.warseals.gui.Menu;
import dev.warseals.gui.PlayerMenus;
import dev.warseals.item.Keys;
import dev.warseals.listener.CombatListener;
import dev.warseals.listener.SealListener;
import dev.warseals.recipe.Recipes;
import dev.warseals.resourcepack.ResourcePackHost;
import dev.warseals.trim.TrimListener;
import dev.warseals.trim.TrimService;
import dev.warseals.command.TrimCommand;
import dev.warseals.keys.KeyAction;
import dev.warseals.keys.KeybindListener;
import dev.warseals.keys.Keybinds;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class Warseals extends JavaPlugin {
    private SealsConfig cfg;
    private PlayerStore store;
    private CombatService combat;
    private dev.warseals.secret.SecretBlade secret;
    private StatusService status;
    private Fx fx;
    private HitState hits;
    private AbilityService abilities;
    private Passives passives;
    private ValorService valor;
    private Recipes recipes;
    private PlayerMenus playerMenus;
    private AdminMenus adminMenus;
    private ResourcePackHost packHost;
    private TrimService trims;
    private Keybinds keybinds;
    private dev.warseals.data.StartState startState;

    @Override
    public void onEnable() {
        addTopToggles();
        saveDefaultConfig();
        migrateConfig();
        Keys.init(this);
        dev.warseals.lang.Lang.init(this);
        cfg = new SealsConfig(getConfig(), getLogger());
        dev.warseals.fx.Particles.setRefined(cfg.visual("refined-particles"));
        startState = new dev.warseals.data.StartState(this);
        store = new PlayerStore(() -> cfg);
        store.setStarted(startState::started);
        keybinds = new Keybinds(this);
        store.setKeyLabels((p, slot) -> keybinds.label(p, KeyAction.of(slot)));
        combat = new CombatService(() -> cfg, store);
        fx = new Fx(this);
        status = new StatusService(this, combat, fx);
        hits = new HitState();
        combat.setIncomingMultiplier(e -> hits.incomingMultiplier(e.getUniqueId()));
        abilities = new AbilityService(this);
        passives = new Passives(this);
        secret = new dev.warseals.secret.SecretBlade(this);
        trims = new TrimService(this);
        valor = new ValorService(this);
        recipes = new Recipes(this);
        playerMenus = new PlayerMenus(this);
        adminMenus = new AdminMenus(this);
        recipeEditor = new dev.warseals.gui.RecipeEditor(this);
        packHost = new ResourcePackHost(this);
        if (cfg.packSelfHost()) packHost.start(cfg.packSelfHostPort());

        status.start();
        passives.start();
        abilities.startHud();
        trims.start();
        recipes.register(cfg);

        var pm = getServer().getPluginManager();
        pm.registerEvents(new SealListener(this), this);
        pm.registerEvents(new CombatListener(this), this);
        pm.registerEvents(new GuiListener(), this);
        pm.registerEvents(new TrimListener(this), this);
        pm.registerEvents(new dev.warseals.perk.GrindPerks(this), this);
        pm.registerEvents(new dev.warseals.perk.SentryBow(this), this);
        pm.registerEvents(new dev.warseals.trim.OwnerTags(this), this);
        pm.registerEvents(new dev.warseals.trim.TemplateUses(this), this);
        exchange = new dev.warseals.perk.Exchange(this);
        mythics = new dev.warseals.mythic.MythicService(this);
        pm.registerEvents(new dev.warseals.mythic.AltarBlocks(this), this);
        mythicGuard = new dev.warseals.mythic.MythicGuard(this);
        pm.registerEvents(mythicGuard, this);
        mythicPowers = new dev.warseals.mythic.MythicPowers(this);
        pm.registerEvents(mythicPowers, this);
        pm.registerEvents(new KeybindListener(this), this);
        bind("seal", new SealCommand(this));
        bind("sealadmin", new SealAdminCommand(this));
        bind("sealed", new dev.warseals.command.SealedCommand(this));
        bind("trim", new TrimCommand(this));
        bind("exchange", new TrimCommand(this));
        bind("mythical", new dev.warseals.command.MythicCommand(this));
        bind("sexytime", new dev.warseals.command.SexyTimeCommand(this));
        bind("give", new dev.warseals.command.GiveCommand(this));

        // Players already online after a /reload.
        for (Player p : Bukkit.getOnlinePlayers()) { store.ensureSeal(p); trims.recompute(p); }
        if (!cfg.packSelfHost() && cfg.packUrl().isBlank()) {
            getLogger().warning("No resource pack: self-host is off and resource-pack.url is empty. See README.");
        }
        getLogger().info("Warseals enabled: 6 seals, 3 ranks, 18 trims (mode: " + cfg.mode() + ").");
    }

    private void bind(String name, TabExecutor exec) {
        PluginCommand c = getCommand(name);
        if (c == null) throw new IllegalStateException("Command missing from plugin.yml: " + name);
        c.setExecutor(exec);
        c.setTabCompleter(exec);
    }

    @Override
    public void onDisable() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof Menu) p.closeInventory();
            if (passives != null) passives.remove(p);
        }
        if (trims != null) trims.shutdown();
        if (status != null) status.stop();
        if (fx != null) fx.removeAll();
        if (recipes != null) recipes.unregister();
        if (mythics != null) mythics.claims().save();
        if (packHost != null) packHost.stop();
    }

    /** An existing config.yml gets the Mythical Weapons switches at the very top, where people look first. */
    private void addTopToggles() {
        java.nio.file.Path file = getDataFolder().toPath().resolve("config.yml");
        if (!java.nio.file.Files.exists(file)) return;
        try {
            String text = java.nio.file.Files.readString(file);
            String updated = dev.warseals.mythic.ConfigHeader.ensureTopToggles(text);
            if (!updated.equals(text)) {
                java.nio.file.Files.writeString(file, updated);
                getLogger().info("Added the Mythical Weapons switches to the top of config.yml.");
            }
        } catch (java.io.IOException e) {
            getLogger().warning("Couldn't update config.yml: " + e.getMessage());
        }
    }

    /** Re-reads config.yml and re-registers recipes. */
    /**
     * When a trim's ability is replaced, an existing config.yml still holds the old ability's numbers under
     * the same keys. Each entry is (section, a key only the old ability had): if that key is there, the
     * section is reset to the new defaults.
     */
    private void migrateConfig() {
        String[][] replaced = {
                {"trims.snout.ability", "axes"},        // Quad Chops -> Chop Lop
                {"trims.dune.ability", "distance"},     // Sand Slip -> Reed Javelins
                {"trims.vex.ability", "boost-power"},   // Wings -> Vex Swarm
                {"trims.wild.ability", "pull-speed"},   // Vine -> Tiger Bite
                {"trims.silence.ability", "roar-radius"}, // Sonic Screech -> Warden Mode
                {"trims.eye.ability", "damage"},        // Eye Beam -> Void Gaze
                {"trims.sentry.ability", "explosion-power"}, // Explosive Arrows -> Sniper Shot
                {"trims.raiser.ability", "duration"},   // Reverse Knockback -> Uprising
        };
        org.bukkit.configuration.file.FileConfiguration c = getConfig();
        org.bukkit.configuration.Configuration defaults = c.getDefaults();
        boolean changed = false;
        for (String[] r : replaced) {
            org.bukkit.configuration.ConfigurationSection old = c.getConfigurationSection(r[0]);
            if (old == null || !old.contains(r[1], true) || defaults == null) continue;
            org.bukkit.configuration.ConfigurationSection fresh = defaults.getConfigurationSection(r[0]);
            if (fresh == null) continue;
            c.set(r[0], null);
            for (String key : fresh.getKeys(true)) {
                if (!fresh.isConfigurationSection(key)) c.set(r[0] + "." + key, fresh.get(key));
            }
            getLogger().info("Updated " + r[0] + " in config.yml for the new ability (the old ability's numbers no longer apply).");
            changed = true;
        }
        // numbers whose default changed: replaced only if the file still holds the old default
        Object[][] retuned = {
                {"seals.giantsblood.primary.height-growth", "1.15"},
                {"seals.giantsblood.primary.max-damage", "[16, 20, 24]"},
                {"trims.shaper.ability.damage", "7"},
                {"trims.shaper.ability.cooldown", "35"},
                {"trims.bolt.ability.distance", "14"},
                {"trims.bolt.ability.damage", "12"},
                {"trims.host.effects", "[regeneration:1]"},
                {"trims.ward.ability.radius", "6"},
                {"trims.ward.ability.knockback", "2.0"},
                {"trims.ward.ability.haste-level", "2"},
                {"trims.eye.pearl-cooldown", "3"},
                {"trims.wayfinder.ability.cooldown", "30"},
                {"trims.wayfinder.ability.track-seconds", "60"},
        };
        for (Object[] r : retuned) {
            String path = (String) r[0];
            if (!c.contains(path, true) || defaults == null || !String.valueOf(c.get(path)).equals(r[1])) continue;
            c.set(path, defaults.get(path));
            getLogger().info("Updated " + path + " in config.yml to the new default " + defaults.get(path) + ".");
            changed = true;
        }
        // whole sections added in later versions: an older config.yml gets them copied in, comments and all
        String[] added = {"mythics", "altar-recipes", "recipes.warheart", "recipes.altar"};
        for (String path : added) {
            if (c.contains(path, true) || defaults == null || !defaults.isConfigurationSection(path)) continue;
            org.bukkit.configuration.ConfigurationSection fresh = defaults.getConfigurationSection(path);
            for (String key : fresh.getKeys(true)) {
                if (!fresh.isConfigurationSection(key)) c.set(path + "." + key, fresh.get(key));
            }
            getLogger().info("Added " + path + " to config.yml.");
            changed = true;
        }
        // single settings added in later versions: an older config.yml gets the default written in
        String[] addedKeys = {"combat.ender-pearl-cooldown"};
        for (String path : addedKeys) {
            if (c.contains(path, true) || defaults == null || !defaults.contains(path)) continue;
            c.set(path, defaults.get(path));
            getLogger().info("Added " + path + " to config.yml.");
            changed = true;
        }
        if (changed) saveConfig();
    }

    public void reload() {
        addTopToggles();
        reloadConfig();
        dev.warseals.lang.Lang.init(this);
        migrateConfig();
        cfg = new SealsConfig(getConfig(), getLogger());
        dev.warseals.fx.Particles.setRefined(cfg.visual("refined-particles"));
        recipes.register(cfg);
        if (mythics != null) mythics.reload();
        if (cfg.packSelfHost()) packHost.start(cfg.packSelfHostPort()); else packHost.stop();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (cfg.sealsOn()) { store.refreshSeal(p); store.ensureSeal(p); }
            trims.recompute(p);
        }
    }

    private dev.warseals.perk.Exchange exchange;
    private dev.warseals.mythic.MythicService mythics;

    public dev.warseals.mythic.MythicService mythics() { return mythics; }
    private dev.warseals.mythic.MythicGuard mythicGuard;
    public dev.warseals.mythic.MythicGuard mythicGuard() { return mythicGuard; }
    private dev.warseals.mythic.MythicPowers mythicPowers;
    public dev.warseals.mythic.MythicPowers mythicPowers() { return mythicPowers; }
    public dev.warseals.perk.Exchange exchange() { return exchange; }
    public SealsConfig cfg() { return cfg; }
    public PlayerStore store() { return store; }
    public CombatService combat() { return combat; }
    public StatusService status() { return status; }
    public Fx fx() { return fx; }
    public HitState hits() { return hits; }
    public AbilityService abilities() { return abilities; }
    public Passives passives() { return passives; }

    public dev.warseals.secret.SecretBlade secret() { return secret; }
    public ValorService valor() { return valor; }
    public Recipes recipes() { return recipes; }
    public PlayerMenus playerMenus() { return playerMenus; }
    public AdminMenus adminMenus() { return adminMenus; }
    private dev.warseals.gui.RecipeEditor recipeEditor;
    public dev.warseals.gui.RecipeEditor recipeEditor() { return recipeEditor; }
    public ResourcePackHost packHost() { return packHost; }
    public TrimService trims() { return trims; }
    public Keybinds keybinds() { return keybinds; }
    public dev.warseals.data.StartState startState() { return startState; }
}
