package dev.warseals.trim;

import dev.warseals.Warseals;
import dev.warseals.combat.StatusService;
import dev.warseals.fx.Fx;
import dev.warseals.item.Keys;
import dev.warseals.keys.KeyAction;
import dev.warseals.item.Text;
import dev.warseals.rules.Cooldowns;
import dev.warseals.trim.ability.MobilityAbilities;
import dev.warseals.trim.ability.OffenseAbilities;
import dev.warseals.trim.ability.ChopLop;
import dev.warseals.trim.ability.ReedJavelins;
import dev.warseals.trim.ability.UtilityAbilities;
import dev.warseals.trim.ability.WayfinderCompass;
import dev.warseals.trim.ability.Wings;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionEffectTypeCategory;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Works out each player's trim from their armor, keeps its passives on, and runs trim abilities. */
public final class TrimService {
    private static final int SHORT = 60;      // effect ticks, refreshed every half second
    private static final int NIGHT = 400;     // night vision flickers below 10 s
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final EquipmentSlot[] SHOWN = {EquipmentSlot.HAND, EquipmentSlot.OFF_HAND, EquipmentSlot.HEAD,
            EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private final Warseals plugin;
    private final Cooldowns cooldowns = new Cooldowns();
    private final Map<TrimType, TrimAbility> abilities = new EnumMap<>(TrimType.class);
    private final Map<UUID, TrimType> current = new HashMap<>();
    private final Map<UUID, Set<PotionEffectType>> given = new HashMap<>();

    // timed states, in System.currentTimeMillis()
    private final Map<UUID, Long> explosiveUntil = new HashMap<>();
    private final Map<UUID, Long> reverseUntil = new HashMap<>();
    private final Map<UUID, Long> screechUntil = new HashMap<>();
    private final Map<UUID, Long> trappedUntil = new HashMap<>();

    // Flow triple jump
    private final Map<UUID, Integer> jumpsLeft = new HashMap<>();
    // Coast: blocks shown to that player as water you can stand on
    private final Map<UUID, Set<Block>> fakeWater = new HashMap<>();
    // Dune TNT and Sentry homing arrows
    private final Map<TNTPrimed, UUID> liveTnt = new HashMap<>();
    private final List<AbstractArrow> homing = new ArrayList<>();

    private final Wings wings;
    private final ChopLop chops;
    private final ReedJavelins javelins;
    private final WayfinderCompass compass;
    private BlockData waterFloor;
    private long tick;

    public TrimService(Warseals plugin) {
        this.plugin = plugin;
        this.wings = new Wings(plugin);
        this.chops = new ChopLop(plugin);
        this.javelins = new ReedJavelins(plugin);
        this.compass = new WayfinderCompass(plugin);
        abilities.put(TrimType.RIB, OffenseAbilities::ghastBomb);
        abilities.put(TrimType.VEX, wings::activate);
        abilities.put(TrimType.WILD, OffenseAbilities::vine);
        abilities.put(TrimType.BOLT, OffenseAbilities::conduct);
        abilities.put(TrimType.FLOW, MobilityAbilities::heavenscent);
        abilities.put(TrimType.DUNE, javelins::draw);
        abilities.put(TrimType.SHAPER, UtilityAbilities::earthSpikes);
        abilities.put(TrimType.HOST, UtilityAbilities::trap);
        abilities.put(TrimType.WAYFINDER, compass::open);
        abilities.put(TrimType.TIDE, UtilityAbilities::whirlpool);
        abilities.put(TrimType.WARD, UtilityAbilities::guard);
        abilities.put(TrimType.SILENCE, UtilityAbilities::sonicScreech);
        abilities.put(TrimType.EYE, OffenseAbilities::eyeBeam);
        abilities.put(TrimType.SENTRY, c -> { armExplosive(c.player(), c.stat("duration")); return true; });
        abilities.put(TrimType.COAST, OffenseAbilities::wave);
        abilities.put(TrimType.RAISER, c -> { armReverse(c.player(), c.stat("duration")); return true; });
        abilities.put(TrimType.SNOUT, chops::chopLop);
        abilities.put(TrimType.SPIRE, MobilityAbilities::spireDash);
        try {
            waterFloor = Material.BARRIER.createBlockData("[waterlogged=true]");
        } catch (IllegalArgumentException e) {
            waterFloor = Material.BARRIER.createBlockData();
        }
    }

    public void start() { Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1, 1); }

    public Wings wings() { return wings; }
    public ChopLop chops() { return chops; }
    public ReedJavelins javelins() { return javelins; }
    public WayfinderCompass compass() { return compass; }

    // ------------------------------------------------------------------ which trim

    /** The trim this player has right now, or null. */
    public TrimType trim(Player p) { return current.get(p.getUniqueId()); }

    public boolean has(Player p, TrimType t) { return current.get(p.getUniqueId()) == t; }

    /** Works the trim out from the armor worn, now. */
    public TrimType compute(Player p) {
        if (!plugin.cfg().trimsOn() || !p.hasPermission("warseals.use")) return null;
        Map<TrimType, Integer> count = new EnumMap<>(TrimType.class);
        for (EquipmentSlot slot : ARMOR) {
            ItemStack it = p.getInventory().getItem(slot);
            if (it == null || !(it.getItemMeta() instanceof ArmorMeta am) || !am.hasTrim()) continue;
            TrimType.of(am.getTrim().getPattern()).ifPresent(t -> count.merge(t, 1, Integer::sum));
        }
        int need = plugin.cfg().trimPiecesNeeded();
        TrimType best = null;
        int bestN = 0;
        for (Map.Entry<TrimType, Integer> en : count.entrySet()) {
            if (en.getValue() > bestN) { best = en.getKey(); bestN = en.getValue(); }
        }
        if (best == null || bestN < need || !plugin.cfg().trimEnabled(best)) return null;
        return best;
    }

    /** Re-reads the armor and switches powers if the trim changed. */
    public void recompute(Player p) {
        TrimType now = p.isOnline() ? compute(p) : null;
        TrimType before = current.get(p.getUniqueId());
        if (now == before) return;
        if (before != null) lose(p, before);
        if (now == null) current.remove(p.getUniqueId()); else current.put(p.getUniqueId(), now);
        if (now != null) gain(p, now);
    }

    public void recomputeLater(Player p) {
        Bukkit.getScheduler().runTask(plugin, () -> { if (p.isOnline()) recompute(p); });
    }

    private void gain(Player p, TrimType t) {
        plugin.abilities().notice(p, Text.mm("<" + t.hex() + ">◆ " + t.displayName() + " trim awakened. "
                + "<gray>" + t.abilityName() + ": " + plugin.keybinds().label(p, KeyAction.TRIM)));
        if (t == TrimType.SILENCE && plugin.cfg().trimFlag(t, "hide-from-tablist", true)) {
            for (Player o : Bukkit.getOnlinePlayers()) if (!o.equals(p)) o.unlistPlayer(p);
        }
    }

    private void lose(Player p, TrimType t) {
        removeEffects(p);
        StatusService.removeMod(p, Attribute.MAX_HEALTH, Keys.MOD_WARD_HEALTH);
        StatusService.removeMod(p, Attribute.ATTACK_SPEED, Keys.MOD_SNOUT_AXE);
        StatusService.removeMod(p, Attribute.KNOCKBACK_RESISTANCE, Keys.MOD_RAISER_KB);
        StatusService.removeMod(p, Attribute.SUBMERGED_MINING_SPEED, Keys.MOD_COAST_MINING);
        AttributeInstance max = p.getAttribute(Attribute.MAX_HEALTH);
        if (max != null && p.getHealth() > max.getValue()) p.setHealth(max.getValue());
        if (t == TrimType.SILENCE) for (Player o : Bukkit.getOnlinePlayers()) if (!o.equals(p)) o.listPlayer(p);
        releaseFlight(p);
        clearFakeWater(p);
        endScreech(p);
        wings.end(p);
        chops.dismiss(p);
        javelins.dismiss(p);
        compass.stop(p);
        explosiveUntil.remove(p.getUniqueId());
        reverseUntil.remove(p.getUniqueId());
    }


    // ------------------------------------------------------------------ activation

    /** Fires this player's trim ability. Returns false when they have no trim (the key should do its normal thing). */
    public boolean activate(Player p) {
        TrimType t = trim(p);
        if (t == null) return false;
        long now = System.currentTimeMillis();
        long left = cooldowns.remainingMillis(p.getUniqueId(), "trim", now);
        if (left > 0 && !p.hasPermission("warseals.bypass.cooldown")) {
            plugin.abilities().notice(p, Text.mm("<red>" + t.abilityName() + " is ready in " + (left + 999) / 1000 + "s."));
            return true;
        }
        boolean fired;
        try {
            fired = abilities.get(t).activate(new TrimContext(plugin, p, t));
        } catch (RuntimeException e) {
            plugin.getLogger().warning("Trim ability " + t.abilityName() + " failed for " + p.getName() + ": " + e);
            fired = false;
        }
        if (fired) {
            startCooldown(p);
            if (plugin.cfg().visual("cast-flourish")) plugin.fx().cast(p.getLocation(), t.rgb());
        }
        return true;
    }

    public void startCooldown(Player p) {
        TrimType t = trim(p);
        if (t == null) return;
        double secs = plugin.cfg().trimStat(t, "ability.cooldown");
        cooldowns.start(p.getUniqueId(), "trim", (long) (secs * 1000), System.currentTimeMillis());
    }

    public long remainingMillis(Player p) {
        return cooldowns.remainingMillis(p.getUniqueId(), "trim", System.currentTimeMillis());
    }

    public void resetCooldowns(Player p) { cooldowns.clear(p.getUniqueId()); }


    // ------------------------------------------------------------------ timed states

    public void armExplosive(Player p, double seconds) {
        explosiveUntil.put(p.getUniqueId(), System.currentTimeMillis() + (long) (seconds * 1000));
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_CROSSBOW_LOADING_END, 1f, 0.6f);
        p.getWorld().spawnParticle(Particle.SMOKE, p.getLocation().add(0, 1, 0), 30, 0.4, 0.6, 0.4, 0.02);
    }

    public boolean explosive(Player p) { return explosiveUntil.getOrDefault(p.getUniqueId(), 0L) > System.currentTimeMillis(); }

    public void armReverse(Player p, double seconds) {
        reverseUntil.put(p.getUniqueId(), System.currentTimeMillis() + (long) (seconds * 1000));
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_CHAIN_PLACE, 1.2f, 0.5f);
        p.getWorld().spawnParticle(Particle.REVERSE_PORTAL, p.getLocation().add(0, 1, 0), 60, 0.4, 0.8, 0.4, 0.05);
    }

    public boolean reversed(Player p) { return reverseUntil.getOrDefault(p.getUniqueId(), 0L) > System.currentTimeMillis(); }

    public void screech(Player p, double seconds) {
        screechUntil.put(p.getUniqueId(), System.currentTimeMillis() + (long) (seconds * 1000));
        hideEquipment(p);
    }

    private void endScreech(Player p) {
        if (screechUntil.remove(p.getUniqueId()) == null) return;
        Map<EquipmentSlot, ItemStack> real = new HashMap<>();
        for (EquipmentSlot s : SHOWN) real.put(s, p.getInventory().getItem(s));
        for (Player o : p.getWorld().getPlayers()) if (!o.equals(p)) o.sendEquipmentChange(p, real);
    }

    private void hideEquipment(Player p) {
        Map<EquipmentSlot, ItemStack> air = new HashMap<>();
        for (EquipmentSlot s : SHOWN) air.put(s, new ItemStack(Material.AIR));
        for (Player o : p.getWorld().getPlayers()) if (!o.equals(p)) o.sendEquipmentChange(p, air);
    }

    /** Host's Trap: the target can't move until it ends. */
    public void trap(Player source, LivingEntity target, int ticks) {
        trappedUntil.put(target.getUniqueId(), System.currentTimeMillis() + ticks * 50L);
        StatusService.addMod(target, Attribute.MOVEMENT_SPEED, Keys.MOD_TRAP_SPEED, -1.0);
        StatusService.addMod(target, Attribute.JUMP_STRENGTH, Keys.MOD_TRAP_JUMP, -1.0);
        target.setVelocity(new Vector(0, Math.min(0, target.getVelocity().getY()), 0));
        if (target instanceof Player tp) {
            plugin.abilities().notice(tp, Text.mm("<red>Trapped by " + source.getName() + "! You can't move for " + ticks / 20 + "s."));
        }
    }

    public boolean trapped(Entity e) { return trappedUntil.getOrDefault(e.getUniqueId(), 0L) > System.currentTimeMillis(); }

    private void release(UUID id) {
        trappedUntil.remove(id);
        if (Bukkit.getEntity(id) instanceof LivingEntity le) {
            StatusService.removeMod(le, Attribute.MOVEMENT_SPEED, Keys.MOD_TRAP_SPEED);
            StatusService.removeMod(le, Attribute.JUMP_STRENGTH, Keys.MOD_TRAP_JUMP);
        }
    }

    public void trackTnt(TNTPrimed tnt, Player owner) { liveTnt.put(tnt, owner.getUniqueId()); }

    public void trackHoming(AbstractArrow arrow) { homing.add(arrow); }

    // ------------------------------------------------------------------ Flow triple jump

    /**
     * The jump key went down. A Flow player in mid-air spends one of their extra jumps:
     * a launch upward and toward where they look. Returns true if a jump was made.
     */
    public boolean airJump(Player p) {
        if (!has(p, TrimType.FLOW) || !survivalLike(p)) return false;
        if (p.isOnGround() || p.isFlying() || p.isGliding() || p.isInWater() || p.isInsideVehicle() || p.isClimbing()
                || p.isRiptiding() || trapped(p)) return false;
        int left = jumpsLeft.getOrDefault(p.getUniqueId(), 0);
        if (left <= 0) return false;
        jumpsLeft.put(p.getUniqueId(), left - 1);
        Vector look = p.getLocation().getDirection().setY(0);
        Vector v = p.getVelocity().multiply(0.35);
        if (look.lengthSquared() > 1e-4) v.add(look.normalize().multiply(plugin.cfg().trimStat(TrimType.FLOW, "jump-forward")));
        v.setY(plugin.cfg().trimStat(TrimType.FLOW, "jump-velocity"));
        p.setVelocity(v);
        p.setFallDistance(0);
        Location at = p.getLocation();
        p.getWorld().spawnParticle(Particle.GUST_EMITTER_SMALL, at, 1);
        p.getWorld().spawnParticle(Particle.CLOUD, at, 16, 0.4, 0.05, 0.4, 0.03);
        p.getWorld().playSound(at, Sound.ENTITY_BREEZE_JUMP, 1f, 1.3f);
        p.getWorld().playSound(at, Sound.ENTITY_WIND_CHARGE_WIND_BURST, 0.5f, 1.6f);
        new org.bukkit.scheduler.BukkitRunnable() {
            int n;
            @Override public void run() {
                if (!p.isOnline() || p.isOnGround() || ++n > 8) { cancel(); return; }
                p.getWorld().spawnParticle(Particle.SMALL_GUST, p.getLocation().add(0, 0.2, 0), 2, 0.2, 0.1, 0.2, 0);
            }
        }.runTaskTimer(plugin, 1, 1);
        return true;
    }

    public int jumpsLeft(Player p) { return jumpsLeft.getOrDefault(p.getUniqueId(), 0); }

    private void releaseFlight(Player p) { jumpsLeft.remove(p.getUniqueId()); }

    private static boolean survivalLike(Player p) {
        return p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE;
    }

    // ------------------------------------------------------------------ ticking

    private void tick() {
        tick++;
        long now = System.currentTimeMillis();
        for (Player p : Bukkit.getOnlinePlayers()) {
            TrimType t = current.get(p.getUniqueId());
            if (t == null) continue;
            if (t == TrimType.FLOW) tickFlow(p);
            if (t == TrimType.COAST) tickCoast(p);
            if (t == TrimType.SILENCE && tick % 2 == 0) {
                Long until = screechUntil.get(p.getUniqueId());
                if (until != null) { if (until <= now) endScreech(p); else hideEquipment(p); }
            }
            if (tick % 10 == 0) tickPassives(p, t);
        }
        tickTraps(now);
        tickTnt();
        tickHoming();
        chops.tick(tick);
        javelins.tick(tick);
        if (tick % 10 == 0) wings.tick();
        if (tick % 20 == 0) compass.tick();
    }

    private void tickPassives(Player p, TrimType t) {
        Set<PotionEffectType> want = new HashSet<>();
        for (String spec : plugin.cfg().trimList(t, "effects")) apply(p, spec, want);
        if (t == TrimType.RIB && p.getWorld().getEnvironment() == World.Environment.NETHER) {
            for (String spec : plugin.cfg().trimList(t, "nether-effects")) apply(p, spec, want);
        }
        // drop effects this trim gave that it no longer gives (e.g. leaving the Nether)
        Set<PotionEffectType> had = given.getOrDefault(p.getUniqueId(), Set.of());
        for (PotionEffectType old : had) if (!want.contains(old)) removeOurs(p, old);
        given.put(p.getUniqueId(), want);

        if (t == TrimType.WARD) {
            AttributeInstance max = p.getAttribute(Attribute.MAX_HEALTH);
            double extra = plugin.cfg().trimStat(t, "extra-health");
            if (max != null && max.getModifier(Keys.MOD_WARD_HEALTH) == null && extra > 0) {
                max.addTransientModifier(new AttributeModifier(Keys.MOD_WARD_HEALTH, extra, AttributeModifier.Operation.ADD_NUMBER));
            }
        }
        if (t == TrimType.SNOUT) updateAxeSpeed(p);
        if (t == TrimType.RAISER) ensureMod(p, Attribute.KNOCKBACK_RESISTANCE, Keys.MOD_RAISER_KB, plugin.cfg().trimStat(t, "knockback-resistance"));
        if (t == TrimType.COAST && plugin.cfg().perk("coast")) ensureMod(p, Attribute.SUBMERGED_MINING_SPEED, Keys.MOD_COAST_MINING, 0.8);
        if (t == TrimType.SILENCE && plugin.cfg().trimFlag(t, "immune-to-negative-effects", true)) {
            for (PotionEffect e : p.getActivePotionEffects()) {
                if (e.getType().getCategory() == PotionEffectTypeCategory.HARMFUL) p.removePotionEffect(e.getType());
            }
        }
    }

    private static void ensureMod(Player p, Attribute attr, org.bukkit.NamespacedKey key, double amount) {
        AttributeInstance inst = p.getAttribute(attr);
        if (inst != null && inst.getModifier(key) == null && amount > 0) {
            inst.addTransientModifier(new AttributeModifier(key, amount, AttributeModifier.Operation.ADD_NUMBER));
        }
    }

    public void updateAxeSpeed(Player p) {
        ItemStack hand = p.getInventory().getItemInMainHand();
        boolean axe = has(p, TrimType.SNOUT) && Tag.ITEMS_AXES.isTagged(hand.getType());
        AttributeInstance speed = p.getAttribute(Attribute.ATTACK_SPEED);
        if (speed == null) return;
        if (axe && speed.getModifier(Keys.MOD_SNOUT_AXE) == null) {
            speed.addTransientModifier(new AttributeModifier(Keys.MOD_SNOUT_AXE,
                    plugin.cfg().trimStat(TrimType.SNOUT, "axe-attack-speed-bonus"), AttributeModifier.Operation.ADD_NUMBER));
        } else if (!axe) {
            speed.removeModifier(Keys.MOD_SNOUT_AXE);
        }
    }

    /** "speed:2" means Speed II. */
    private void apply(Player p, String spec, Set<PotionEffectType> want) {
        String[] parts = spec.split(":");
        PotionEffectType type = Registry.EFFECT.get(NamespacedKey.minecraft(parts[0].trim().toLowerCase(Locale.ROOT)));
        if (type == null) return;
        int level = 1;
        if (parts.length > 1) {
            try { level = Integer.parseInt(parts[1].trim()); } catch (NumberFormatException ignored) { }
        }
        int amp = Math.max(0, level - 1);
        want.add(type);
        int ticks = type == PotionEffectType.NIGHT_VISION ? NIGHT : SHORT;
        PotionEffect cur = p.getPotionEffect(type);
        if (cur != null) {
            if (cur.getAmplifier() > amp) return;                           // a stronger potion or beacon
            if (cur.getAmplifier() == amp && !cur.isAmbient() && cur.getDuration() > ticks) return;
            if (cur.getAmplifier() == amp && cur.isAmbient() && cur.getDuration() > ticks - 40) return;
        }
        p.addPotionEffect(new PotionEffect(type, ticks, amp, true, false, true));
    }

    private void removeOurs(Player p, PotionEffectType type) {
        PotionEffect cur = p.getPotionEffect(type);
        if (cur != null && cur.isAmbient() && cur.getDuration() <= NIGHT) p.removePotionEffect(type);
    }

    private void removeEffects(Player p) {
        Set<PotionEffectType> had = given.remove(p.getUniqueId());
        if (had != null) for (PotionEffectType t : had) removeOurs(p, t);
    }

    private void tickFlow(Player p) {
        if (p.isOnGround() || p.isInWater() || p.isClimbing()) {
            jumpsLeft.put(p.getUniqueId(), (int) plugin.cfg().trimStat(TrimType.FLOW, "extra-jumps"));
        }
    }

    // ------------------------------------------------------------------ Coast: walk on water

    private void tickCoast(Player p) {
        if (!plugin.cfg().trimFlag(TrimType.COAST, "walk-on-water", true)) return;
        Set<Block> want = new HashSet<>();
        Location loc = p.getLocation();
        boolean active = !p.isSneaking() && !p.isFlying() && !p.isGliding() && !p.isInsideVehicle() && !p.isSwimming();
        if (active) {
            Block feet = loc.getBlock();
            // Bob back up onto the surface if you sank into the top block of water.
            if (feet.getType() == Material.WATER && feet.getRelative(BlockFace.UP).getType().isAir()
                    && loc.getY() < feet.getY() + 1) {
                Vector v = p.getVelocity();
                if (v.getY() < 0.3) p.setVelocity(v.setY(0.3));
            }
            int y = (int) Math.floor(loc.getY() + 0.001) - 1;
            int bx = loc.getBlockX(), bz = loc.getBlockZ();
            // Look a few blocks down too, so a player dropping onto the water lands on it.
            int depth = p.getVelocity().getY() < -0.1 ? 3 : 0;
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    for (int dy = 0; dy <= depth; dy++) {
                        Block b = p.getWorld().getBlockAt(bx + dx, y - dy, bz + dz);
                        if (b.getType().isAir()) continue;
                        if (b.getType() == Material.WATER && b.getRelative(BlockFace.UP).getType().isAir()) want.add(b);
                        break;
                    }
                }
            }
        }
        Set<Block> had = fakeWater.getOrDefault(p.getUniqueId(), Set.of());
        boolean resendAll = tick % 40 == 0;
        for (Block b : had) if (!want.contains(b)) p.sendBlockChange(b.getLocation(), b.getBlockData());
        for (Block b : want) if (resendAll || !had.contains(b)) p.sendBlockChange(b.getLocation(), waterFloor);
        if (want.isEmpty()) fakeWater.remove(p.getUniqueId()); else fakeWater.put(p.getUniqueId(), want);
    }

    private void clearFakeWater(Player p) {
        Set<Block> had = fakeWater.remove(p.getUniqueId());
        if (had != null) for (Block b : had) p.sendBlockChange(b.getLocation(), b.getBlockData());
    }

    // ------------------------------------------------------------------ traps, TNT, arrows

    private void tickTraps(long now) {
        if (trappedUntil.isEmpty()) return;
        for (UUID id : new ArrayList<>(trappedUntil.keySet())) {
            Entity e = Bukkit.getEntity(id);
            if (!(e instanceof LivingEntity le) || le.isDead() || trappedUntil.get(id) <= now) { release(id); continue; }
            Vector v = le.getVelocity();
            le.setVelocity(new Vector(0, Math.min(0, v.getY()), 0));
            if (tick % 5 == 0) {
                Location c = le.getLocation();
                Particle.DustOptions dust = Fx.dust(0x6B4A2F, 1.2f);
                for (int i = 0; i < 8; i++) {
                    double a = Math.PI * 2 * i / 8;
                    for (double h = 0; h <= 2.2; h += 0.45) {
                        le.getWorld().spawnParticle(Particle.DUST, c.clone().add(Math.cos(a) * 0.7, h, Math.sin(a) * 0.7), 1, 0, 0, 0, 0, dust);
                    }
                }
            }
        }
    }

    private void tickTnt() {
        if (liveTnt.isEmpty()) return;
        Iterator<Map.Entry<TNTPrimed, UUID>> it = liveTnt.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<TNTPrimed, UUID> en = it.next();
            TNTPrimed tnt = en.getKey();
            if (!tnt.isValid()) { it.remove(); continue; }
            Player owner = Bukkit.getPlayer(en.getValue());
            Location at = tnt.getLocation();
            Vector v = tnt.getVelocity();
            boolean hitBlock = tnt.isOnGround() || tnt.isInWater() || v.lengthSquared() < 0.0025
                    || at.clone().add(v).getBlock().getType().isSolid();
            boolean hitEntity = false;
            for (LivingEntity le : at.getNearbyLivingEntities(1.2)) {
                if (owner != null && le.equals(owner) && tnt.getTicksLived() < 10) continue;
                if (le instanceof ArmorStand) continue;
                hitEntity = true;
                break;
            }
            if (hitBlock || hitEntity || tnt.getTicksLived() > 100) {
                it.remove();
                tnt.remove();
                float power = (float) plugin.cfg().trimStat(TrimType.DUNE, "tnt-power");
                boolean breaks = plugin.cfg().trimFlag(TrimType.DUNE, "tnt-breaks-blocks", false);
                at.getWorld().createExplosion(at, power, false, breaks, owner);
            }
        }
    }

    private void tickHoming() {
        if (homing.isEmpty()) return;
        double range = plugin.cfg().trimStat(TrimType.SENTRY, "homing-range");
        double turn = Math.max(0, Math.min(1, plugin.cfg().trimStat(TrimType.SENTRY, "homing-turn")));
        Iterator<AbstractArrow> it = homing.iterator();
        while (it.hasNext()) {
            AbstractArrow a = it.next();
            if (!a.isValid() || a.isInBlock() || a.isOnGround() || a.getTicksLived() > 200) { it.remove(); continue; }
            Vector v = a.getVelocity();
            double speed = v.length();
            if (speed < 0.2) continue;
            LivingEntity best = null;
            double bestD = range * range;
            for (LivingEntity le : a.getLocation().getNearbyLivingEntities(range)) {
                if (le.equals(a.getShooter()) || le.isDead() || le instanceof ArmorStand) continue;
                if (le instanceof Player pl && (pl.getGameMode() == GameMode.SPECTATOR || pl.getGameMode() == GameMode.CREATIVE)) continue;
                Vector to = le.getLocation().add(0, le.getHeight() / 2, 0).toVector().subtract(a.getLocation().toVector());
                if (to.dot(v) <= 0) continue; // only things ahead of the arrow
                double d = to.lengthSquared();
                if (d < bestD) { bestD = d; best = le; }
            }
            if (best == null) continue;
            Vector to = best.getLocation().add(0, best.getHeight() / 2, 0).toVector().subtract(a.getLocation().toVector()).normalize();
            Vector nv = v.clone().normalize().multiply(1 - turn).add(to.multiply(turn));
            if (nv.lengthSquared() < 1e-6) continue;
            a.setVelocity(nv.normalize().multiply(speed));
        }
    }

    // ------------------------------------------------------------------ HUD

    /** The trim part of the action bar, or null when the player has no trim. */
    public String hud(Player p) {
        TrimType t = trim(p);
        if (t == null) return null;
        long left = remainingMillis(p);
        StringBuilder sb = new StringBuilder("<").append(t.hex()).append(">◆ ").append(t.abilityName()).append(" ")
                .append(left > 0 ? dev.warseals.ability.AbilityService.bar(left, (long) (plugin.cfg().trimStat(t, "ability.cooldown") * 1000))
                        + " <gray>" + (left + 999) / 1000 + "s" : "<green>READY").append("</").append(t.hex()).append(">");
        long now = System.currentTimeMillis();
        String extra = switch (t) {
            case SENTRY -> timer(explosiveUntil.get(p.getUniqueId()), now, "<red>✸ Explosive ");
            case RAISER -> timer(reverseUntil.get(p.getUniqueId()), now, "<gold>⇆ Reversed ");
            case SILENCE -> timer(screechUntil.get(p.getUniqueId()), now, "<dark_aqua>◌ Unseen ");
            case VEX -> wings.hud(p, now);
            case DUNE -> javelins.hud(p, now);
            case WAYFINDER -> compass.hud(p);
            case FLOW -> "<white>💨 " + jumpsLeft(p);
            default -> null;
        };
        if (extra != null) sb.append(" <dark_gray>| ").append(extra);
        return sb.toString();
    }

    private static String timer(Long until, long now, String label) {
        if (until == null || until <= now) return null;
        return label + (until - now + 999) / 1000 + "s";
    }

    // ------------------------------------------------------------------ lifecycle

    public boolean hidesMessages(Player p, String flag) {
        TrimType t = current.get(p.getUniqueId());
        if (t == null) t = compute(p);
        return t == TrimType.SILENCE && plugin.cfg().trimFlag(TrimType.SILENCE, flag, true);
    }

    /** Hides Silence players from someone who just joined. */
    public void onJoin(Player joiner) {
        for (Map.Entry<UUID, TrimType> en : current.entrySet()) {
            if (en.getValue() != TrimType.SILENCE || !plugin.cfg().trimFlag(TrimType.SILENCE, "hide-from-tablist", true)) continue;
            Player s = Bukkit.getPlayer(en.getKey());
            if (s != null && !s.equals(joiner)) joiner.unlistPlayer(s);
        }
    }

    public void forget(Player p) {
        TrimType t = current.remove(p.getUniqueId());
        if (t != null) lose(p, t);
        release(p.getUniqueId());
    }

    public void shutdown() {
        for (Player p : Bukkit.getOnlinePlayers()) forget(p);
        for (UUID id : new ArrayList<>(trappedUntil.keySet())) release(id);
        liveTnt.keySet().forEach(Entity::remove);
        liveTnt.clear();
        homing.clear();
    }
}
