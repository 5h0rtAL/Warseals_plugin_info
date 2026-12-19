package dev.warseals.perk;

import dev.warseals.fx.Particles;
import dev.warseals.Warseals;
import dev.warseals.model.SealType;
import dev.warseals.trim.TrimType;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Levelled;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.LightningStrike;
import org.bukkit.entity.Trident;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import dev.warseals.item.Keys;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.entity.Shulker;
import org.bukkit.entity.Warden;
import org.bukkit.entity.Wither;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.block.BlockReceiveGameEvent;
import org.bukkit.event.entity.EntityBreedEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityExhaustionEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.player.PlayerExpChangeEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Gameplay perks: one grinding or survival bonus for every seal and every trim. Each can be turned off under
 * perks: in config.yml.
 */
public final class GrindPerks implements Listener {
    private static final Map<Material, Material> SMELT = new EnumMap<>(Material.class);
    private static final Map<Material, Material> COOK = new EnumMap<>(Material.class);
    static {
        SMELT.put(Material.RAW_IRON, Material.IRON_INGOT);
        SMELT.put(Material.RAW_GOLD, Material.GOLD_INGOT);
        SMELT.put(Material.RAW_COPPER, Material.COPPER_INGOT);
        COOK.put(Material.BEEF, Material.COOKED_BEEF);
        COOK.put(Material.PORKCHOP, Material.COOKED_PORKCHOP);
        COOK.put(Material.CHICKEN, Material.COOKED_CHICKEN);
        COOK.put(Material.MUTTON, Material.COOKED_MUTTON);
        COOK.put(Material.RABBIT, Material.COOKED_RABBIT);
        COOK.put(Material.COD, Material.COOKED_COD);
        COOK.put(Material.SALMON, Material.COOKED_SALMON);
    }

    private final Warseals plugin;
    /** Players currently felling a tree, so the logs we break don't start another. */
    private final Set<java.util.UUID> felling = new HashSet<>();

    public GrindPerks(Warseals plugin) { this.plugin = plugin; }

    // ------------------------------------------------------------------ who has what

    private boolean seal(Player p, SealType t) { return plugin.cfg().perk(t.id()) && plugin.passives().sealActive(p, t); }
    private boolean trim(Player p, TrimType t) { return plugin.cfg().perk(t.id()) && plugin.trims().has(p, t); }
    private double num(String key, double def) { return plugin.cfg().perkNum(key, def); }
    private static boolean roll(double chance) { return ThreadLocalRandom.current().nextDouble() < chance; }

    // ------------------------------------------------------------------ mining and digging

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockDrops(BlockDropItemEvent e) {
        Player p = e.getPlayer();
        Material block = e.getBlockState().getType();
        List<Item> items = e.getItems();
        if (items.isEmpty()) return;

        boolean silk = false;
        // an ore that drops itself was mined with Silk Touch: no doubling (sand and gravel always drop themselves)
        if (isOre(block)) for (Item it : items) if (it.getItemStack().getType() == block) silk = true;

        // Pyrebrand: smelt raw ores as they drop
        if (seal(p, SealType.PYREBRAND)) {
            boolean smelted = false;
            for (Item it : items) {
                Material to = SMELT.get(it.getItemStack().getType());
                if (to == null) continue;
                it.setItemStack(new ItemStack(to, it.getItemStack().getAmount()));
                smelted = true;
            }
            if (smelted) {
                Location at = e.getBlock().getLocation().add(0.5, 0.5, 0.5);
                Particles.spawn(at.getWorld(), Particle.FLAME, at, 8, 0.25, 0.25, 0.25, 0.02);
                at.getWorld().playSound(at, Sound.BLOCK_FURNACE_FIRE_CRACKLE, 0.6f, 1.4f);
            }
        }
        if (silk) return;

        // the best doubling chance this player has for this block
        double chance = 0;
        if (isOre(block) && seal(p, SealType.GIANTSBLOOD)) chance = Math.max(chance, num("double-ore-chance", 0.25));
        if ((block == Material.NETHER_QUARTZ_ORE || block == Material.NETHER_GOLD_ORE) && trim(p, TrimType.RIB)) chance = Math.max(chance, 0.5);
        if (block == Material.ANCIENT_DEBRIS && trim(p, TrimType.RIB)) chance = Math.max(chance, 0.15);
        if ((block == Material.SAND || block == Material.RED_SAND || block == Material.GRAVEL || block == Material.CLAY
                || block == Material.SUSPICIOUS_SAND || block == Material.SUSPICIOUS_GRAVEL) && trim(p, TrimType.DUNE)) chance = 1;
        if (chance > 0 && roll(chance)) {
            duplicate(e, items);
            Location at = e.getBlock().getLocation().add(0.5, 0.5, 0.5);
            Particles.spawn(at.getWorld(), Particle.WAX_OFF, at, 6, 0.3, 0.3, 0.3, 0);
            at.getWorld().playSound(at, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.7f, 1.6f);
        }
    }

    private static void duplicate(BlockDropItemEvent e, List<Item> items) {
        Location at = e.getBlock().getLocation().add(0.5, 0.5, 0.5);
        List<ItemStack> copies = new ArrayList<>();
        for (Item it : items) copies.add(it.getItemStack().clone());
        for (ItemStack c : copies) at.getWorld().dropItemNaturally(at, c);
    }

    private static boolean isOre(Material m) {
        return Tag.COAL_ORES.isTagged(m) || Tag.IRON_ORES.isTagged(m) || Tag.COPPER_ORES.isTagged(m) || Tag.GOLD_ORES.isTagged(m)
                || Tag.REDSTONE_ORES.isTagged(m) || Tag.LAPIS_ORES.isTagged(m) || Tag.DIAMOND_ORES.isTagged(m)
                || Tag.EMERALD_ORES.isTagged(m) || m == Material.NETHER_QUARTZ_ORE;
    }

    // Snout: fell the whole tree
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChop(BlockBreakEvent e) {
        Player p = e.getPlayer();
        Block start = e.getBlock();
        if (!Tag.LOGS.isTagged(start.getType()) || p.isSneaking() || felling.contains(p.getUniqueId())) return;
        ItemStack axe = p.getInventory().getItemInMainHand();
        if (!Tag.ITEMS_AXES.isTagged(axe.getType()) || !trim(p, TrimType.SNOUT)) return;
        List<Block> logs = treeAbove(start, (int) num("tree-max-logs", 96));
        if (logs.isEmpty()) return;
        felling.add(p.getUniqueId());
        try {
            for (Block log : logs) {
                if (axe.getItemMeta() instanceof Damageable d && axe.getType().getMaxDurability() - d.getDamage() <= 1) break;
                BlockBreakEvent ev = new BlockBreakEvent(log, p); // let protection plugins say no
                plugin.getServer().getPluginManager().callEvent(ev);
                if (ev.isCancelled()) continue;
                log.breakNaturally(axe, true, true);
                p.damageItemStack(EquipmentSlot.HAND, 1);
                axe = p.getInventory().getItemInMainHand();
                if (!Tag.ITEMS_AXES.isTagged(axe.getType())) break;
            }
        } finally {
            felling.remove(p.getUniqueId());
        }
        start.getWorld().playSound(start.getLocation(), Sound.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, 0.6f, 1.3f);
    }

    /** The logs of a natural tree above (and around) this one, or nothing if it doesn't look like a tree. */
    private static List<Block> treeAbove(Block start, int max) {
        Material type = start.getType();
        List<Block> out = new ArrayList<>();
        Set<Block> seen = new HashSet<>();
        ArrayDeque<Block> queue = new ArrayDeque<>();
        queue.add(start);
        seen.add(start);
        boolean leaves = false;
        while (!queue.isEmpty() && out.size() < max) {
            Block b = queue.poll();
            for (int dx = -1; dx <= 1; dx++) for (int dy = 0; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                Block n = b.getRelative(dx, dy, dz);
                if (n.getBlockData() instanceof Leaves l && !l.isPersistent()) leaves = true;
                if (n.getType() != type || !seen.add(n)) continue;
                out.add(n);
                queue.add(n);
            }
        }
        return leaves ? out : List.of();
    }

    // Ward: armor durability lasts twice as long
    @EventHandler(ignoreCancelled = true)
    public void onWear(PlayerItemDamageEvent e) {
        Player p = e.getPlayer();
        Material m = e.getItem().getType();
        boolean armor = m.getEquipmentSlot() == EquipmentSlot.HEAD || m.getEquipmentSlot() == EquipmentSlot.CHEST
                || m.getEquipmentSlot() == EquipmentSlot.LEGS || m.getEquipmentSlot() == EquipmentSlot.FEET;
        if (armor && trim(p, TrimType.WARD)) {
            int keep = 0;
            for (int i = 0; i < e.getDamage(); i++) if (roll(0.5)) keep++;
            e.setDamage(e.getDamage() - keep);
            if (e.getDamage() <= 0) e.setCancelled(true);
        }
    }

    // Coast's underwater mining is an attribute: see TrimService.

    // ------------------------------------------------------------------ mobs and loot

    @EventHandler(priority = EventPriority.HIGH)
    public void onKill(EntityDeathEvent e) {
        LivingEntity dead = e.getEntity();
        Player p = dead.getKiller();
        if (p == null || p.equals(dead) || dev.warseals.trim.ability.VexSwarm.isSummon(dead)) return;
        boolean player = dead instanceof Player;
        killRewards(p, player);
        if (player) return;
        List<ItemStack> drops = e.getDrops();

        if (seal(p, SealType.PYREBRAND)) {
            for (int i = 0; i < drops.size(); i++) {
                Material to = COOK.get(drops.get(i).getType());
                if (to != null) drops.set(i, new ItemStack(to, drops.get(i).getAmount()));
            }
        }
        if (seal(p, SealType.BLOODTITHE)) {
            var max = p.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
            if (max != null && !p.isDead()) {
                p.setHealth(Math.min(max.getValue(), p.getHealth() + num("kill-heal", 2)));
                Particles.spawn(p.getWorld(), Particle.DUST, p.getLocation().add(0, 1.2, 0), 10, 0.3, 0.4, 0.3, 0,
                        new Particle.DustOptions(org.bukkit.Color.fromRGB(0xB0102A), 1.2f));
            }
        }
        if (trim(p, TrimType.SPIRE) && dead instanceof Shulker) drops.add(new ItemStack(Material.SHULKER_SHELL));
    }

    /** Vex emeralds, Eye pearls and gold, Host cobwebs: handed straight to the killer for any kill (more for players). */
    private void killRewards(Player p, boolean player) {
        List<ItemStack> give = new ArrayList<>();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        if (trim(p, TrimType.VEX)) {
            int em = player ? (int) num("vex-player-emeralds", 6) : r.nextInt((int) num("vex-mob-emeralds-min", 1), (int) num("vex-mob-emeralds-max", 3) + 1);
            int blocks = player ? (int) num("vex-player-emerald-blocks", 2) : roll(num("vex-mob-emerald-block-chance", 0.1)) ? 1 : 0;
            if (em > 0) give.add(new ItemStack(Material.EMERALD, em));
            if (blocks > 0) give.add(new ItemStack(Material.EMERALD_BLOCK, blocks));
        }
        if (trim(p, TrimType.EYE)) {
            int pearls = (int) (player ? num("eye-player-pearls", 4) : num("eye-mob-pearls", 1));
            int gold = player ? (int) num("eye-player-gold", 8) : r.nextInt((int) num("eye-mob-gold-min", 1), (int) num("eye-mob-gold-max", 3) + 1);
            if (pearls > 0) give.add(new ItemStack(Material.ENDER_PEARL, pearls));
            if (gold > 0) give.add(new ItemStack(Material.GOLD_INGOT, gold));
        }
        if (plugin.trims().has(p, TrimType.HOST)) {
            int webs = (int) plugin.cfg().trimStat(TrimType.HOST, player ? "kill-cobwebs-player" : "kill-cobwebs");
            if (webs > 0) give.add(new ItemStack(Material.COBWEB, webs));
        }
        if (give.isEmpty()) return;
        for (ItemStack it : give) dev.warseals.data.ValorService.giveOrDrop(p, it);
        p.playSound(p.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.6f, 1.3f);
        Particles.spawn(p.getWorld(), Particle.HAPPY_VILLAGER, p.getLocation().add(0, 1.2, 0), 5, 0.3, 0.3, 0.3, 0);
    }

    // ------------------------------------------------------------------ Host: Fortune III on every pickaxe

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPickaxe(BlockBreakEvent e) {
        Player p = e.getPlayer();
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (!Tag.ITEMS_PICKAXES.isTagged(hand.getType()) || !trim(p, TrimType.HOST)) return;
        Enchantment fortune = Enchantment.FORTUNE;
        int had = hand.getEnchantmentLevel(fortune);
        if (had >= 3 || hand.containsEnchantment(Enchantment.SILK_TOUCH)) return;
        // edit the item in hand in place, so the drops about to be rolled use it
        hand.addUnsafeEnchantment(fortune, 3);
        hand.editPersistentDataContainer(pdc -> pdc.set(Keys.HOST_FORTUNE, PersistentDataType.INTEGER, had));
        plugin.getServer().getScheduler().runTask(plugin, () -> restoreFortune(p));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPickaxeDrops(BlockDropItemEvent e) { restoreFortune(e.getPlayer()); }

    /** Puts back a pickaxe's own Fortune level after the borrowed Fortune III was used. */
    public static void restoreFortune(Player p) {
        ItemStack[] items = p.getInventory().getContents();
        for (int i = 0; i < items.length; i++) {
            ItemStack it = items[i];
            if (it == null || it.isEmpty() || !it.getPersistentDataContainer().has(Keys.HOST_FORTUNE, PersistentDataType.INTEGER)) continue;
            int had = it.getPersistentDataContainer().getOrDefault(Keys.HOST_FORTUNE, PersistentDataType.INTEGER, 0);
            it.removeEnchantment(Enchantment.FORTUNE);
            if (had > 0) it.addUnsafeEnchantment(Enchantment.FORTUNE, had);
            it.editPersistentDataContainer(pdc -> pdc.remove(Keys.HOST_FORTUNE));
            p.getInventory().setItem(i, it);
        }
    }

    // ------------------------------------------------------------------ Bolt: tridents fight like swords, lightning can't touch you

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onImpale(EntityDamageByEntityEvent e) {
        if (plugin.combat().isInternalEvent() || !(e.getEntity() instanceof LivingEntity victim)) return;
        if (Tag.ENTITY_TYPES_SENSITIVE_TO_IMPALING.isTagged(victim.getType())) return;   // vanilla already handles them
        ItemStack trident = null;
        Player p = null;
        if (e.getDamager() instanceof Player pl && e.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK
                && pl.getInventory().getItemInMainHand().getType() == Material.TRIDENT) {
            p = pl;
            trident = pl.getInventory().getItemInMainHand();
        } else if (e.getDamager() instanceof Trident t && t.getShooter() instanceof Player pl) {
            p = pl;
            trident = t.getItemStack();
        }
        if (p == null || !trim(p, TrimType.BOLT)) return;
        int lvl = trident.getEnchantmentLevel(Enchantment.IMPALING);
        if (lvl > 0) e.setDamage(e.getDamage() + 0.5 * lvl + 0.5);   // the same bonus Sharpness gives
    }

    /** Where and when lightning last struck, so the fire it leaves can't burn a Bolt player either. */
    private final List<Location> strikes = new ArrayList<>();
    private final List<Long> strikeTimes = new ArrayList<>();

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onStrike(org.bukkit.event.weather.LightningStrikeEvent e) {
        long now = System.currentTimeMillis();
        for (int i = strikeTimes.size() - 1; i >= 0; i--) if (now - strikeTimes.get(i) > 5000) { strikes.remove(i); strikeTimes.remove(i); }
        strikes.add(e.getLightning().getLocation());
        strikeTimes.add(now);
    }

    private boolean nearStrike(Location at) {
        long now = System.currentTimeMillis();
        for (int i = 0; i < strikes.size(); i++) {
            Location l = strikes.get(i);
            if (now - strikeTimes.get(i) <= 5000 && l.getWorld().equals(at.getWorld()) && l.distanceSquared(at) <= 16) return true;
        }
        return false;
    }

    @EventHandler(ignoreCancelled = true)
    public void onLightning(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p) || !trim(p, TrimType.BOLT)) return;
        EntityDamageEvent.DamageCause c = e.getCause();
        if (c == EntityDamageEvent.DamageCause.LIGHTNING) { e.setCancelled(true); return; }
        if ((c == EntityDamageEvent.DamageCause.FIRE || c == EntityDamageEvent.DamageCause.FIRE_TICK) && nearStrike(p.getLocation())) {
            e.setCancelled(true);
            p.setFireTicks(0);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onLightningFire(EntityCombustByEntityEvent e) {
        if (e.getEntity() instanceof Player p && e.getCombuster() instanceof LightningStrike && trim(p, TrimType.BOLT)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onXp(PlayerExpChangeEvent e) {
        if (e.getAmount() > 0 && seal(e.getPlayer(), SealType.TEMPEST)) {
            double bonus = e.getAmount() * num("xp-bonus", 0.5);
            int whole = (int) bonus;
            if (roll(bonus - whole)) whole++;
            e.setAmount(e.getAmount() + whole);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTarget(EntityTargetLivingEntityEvent e) {
        if (!(e.getTarget() instanceof Player p)) return;
        // Nightshroud: hostiles don't notice you while you sneak, unless you hit them first
        Entity mob = e.getEntity();
        if (p.isSneaking() && mob instanceof Monster && !(mob instanceof Warden) && !(mob instanceof Wither)
                && e.getReason() != EntityTargetEvent.TargetReason.TARGET_ATTACKED_ENTITY
                && e.getReason() != EntityTargetEvent.TargetReason.TARGET_ATTACKED_NEARBY_ENTITY
                && seal(p, SealType.NIGHTSHROUD)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreed(EntityBreedEvent e) {
        if (!(e.getBreeder() instanceof Player p) || !trim(p, TrimType.RAISER) || !roll(num("twin-chance", 0.25))) return;
        LivingEntity baby = e.getEntity();
        Location at = baby.getLocation();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            Entity twin = at.getWorld().spawnEntity(at, baby.getType());
            if (twin instanceof org.bukkit.entity.Ageable a) a.setBaby();
            Particles.spawn(at.getWorld(), Particle.HEART, at.clone().add(0, 0.8, 0), 6, 0.4, 0.3, 0.4, 0);
        });
    }

    // ------------------------------------------------------------------ hunger, fishing, arrows, sculk

    @EventHandler(ignoreCancelled = true)
    public void onExhaust(EntityExhaustionEvent e) {
        if (e.getEntity() instanceof Player p && trim(p, TrimType.FLOW)) e.setExhaustion(e.getExhaustion() * 0.5f);
    }

    @EventHandler(ignoreCancelled = true)
    public void onFish(PlayerFishEvent e) {
        if (e.getState() != PlayerFishEvent.State.FISHING || !trim(e.getPlayer(), TrimType.TIDE)) return;
        var hook = e.getHook();
        hook.setWaitTime(Math.max(1, hook.getMinWaitTime() / 2), Math.max(2, hook.getMaxWaitTime() / 2));
    }

    @EventHandler(ignoreCancelled = true)
    public void onSculk(BlockReceiveGameEvent e) {
        if (e.getEntity() instanceof Player p && trim(p, TrimType.SILENCE)) e.setCancelled(true);
    }

    // ------------------------------------------------------------------ Winterbound: frost walk

    @EventHandler(ignoreCancelled = true)
    public void onWalk(PlayerMoveEvent e) {
        if (!e.hasChangedBlock()) return;
        Player p = e.getPlayer();
        if (p.isSneaking() || p.isFlying() || p.isInWater() || !seal(p, SealType.WINTERBOUND)) return;
        Block feet = e.getTo().getBlock();
        if (!feet.getRelative(BlockFace.DOWN).isSolid() && feet.getRelative(BlockFace.DOWN).getType() != Material.WATER) return;
        World w = feet.getWorld();
        int r = 2;
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            if (dx * dx + dz * dz > r * r + 1) continue;
            Block b = feet.getRelative(dx, -1, dz);
            if (b.getType() != Material.WATER || !(b.getBlockData() instanceof Levelled l) || l.getLevel() != 0) continue;
            if (!b.getRelative(BlockFace.UP).getType().isAir()) continue;
            b.setType(Material.FROSTED_ICE);
            if (dx == 0 && dz == 0) Particles.spawn(w, Particle.SNOWFLAKE, b.getLocation().add(0.5, 1.05, 0.5), 3, 0.3, 0, 0.3, 0);
        }
    }
}
