package dev.warseals.perk;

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
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Levelled;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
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
import org.bukkit.event.entity.EntityShootBowEvent;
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
    private static final Map<Material, Material> SEED = new EnumMap<>(Material.class);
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
        SEED.put(Material.WHEAT, Material.WHEAT_SEEDS);
        SEED.put(Material.CARROTS, Material.CARROT);
        SEED.put(Material.POTATOES, Material.POTATO);
        SEED.put(Material.BEETROOTS, Material.BEETROOT_SEEDS);
        SEED.put(Material.NETHER_WART, Material.NETHER_WART);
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

        // Wild: replant a fully grown crop, paying with one seed from the drops
        if (SEED.containsKey(block) && e.getBlockState().getBlockData() instanceof Ageable age
                && age.getAge() >= age.getMaximumAge() && trim(p, TrimType.WILD)) {
            Material seed = SEED.get(block);
            for (Item it : items) {
                ItemStack s = it.getItemStack();
                if (s.getType() != seed) continue;
                if (s.getAmount() > 1) { s.setAmount(s.getAmount() - 1); it.setItemStack(s); }
                else it.remove();
                Block b = e.getBlock();
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (b.getType().isAir()) {
                        BlockData fresh = block.createBlockData();
                        b.setBlockData(fresh);
                        b.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, b.getLocation().add(0.5, 0.4, 0.5), 5, 0.3, 0.2, 0.3, 0);
                    }
                });
                break;
            }
            items.removeIf(i -> !i.isValid());
            if (roll(num("crop-bonus-chance", 0.3))) duplicate(e, items);
            return;
        }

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
                at.getWorld().spawnParticle(Particle.FLAME, at, 8, 0.25, 0.25, 0.25, 0.02);
                at.getWorld().playSound(at, Sound.BLOCK_FURNACE_FIRE_CRACKLE, 0.6f, 1.4f);
            }
        }
        if (silk) return;

        // the best doubling chance this player has for this block
        double chance = 0;
        if (isOre(block) && seal(p, SealType.GIANTSBLOOD)) chance = Math.max(chance, num("double-ore-chance", 0.25));
        if ((block == Material.NETHER_QUARTZ_ORE || block == Material.NETHER_GOLD_ORE) && trim(p, TrimType.RIB)) chance = Math.max(chance, 0.5);
        if (block == Material.ANCIENT_DEBRIS && trim(p, TrimType.RIB)) chance = Math.max(chance, 0.15);
        if (Tag.COPPER_ORES.isTagged(block) && trim(p, TrimType.BOLT)) chance = 1;
        if ((block == Material.SAND || block == Material.RED_SAND || block == Material.GRAVEL || block == Material.CLAY
                || block == Material.SUSPICIOUS_SAND || block == Material.SUSPICIOUS_GRAVEL) && trim(p, TrimType.DUNE)) chance = 1;
        if (chance > 0 && roll(chance)) {
            duplicate(e, items);
            Location at = e.getBlock().getLocation().add(0.5, 0.5, 0.5);
            at.getWorld().spawnParticle(Particle.WAX_OFF, at, 6, 0.3, 0.3, 0.3, 0);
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

    // Shaper (tools) and Ward (armor): durability lasts twice as long
    @EventHandler(ignoreCancelled = true)
    public void onWear(PlayerItemDamageEvent e) {
        Player p = e.getPlayer();
        Material m = e.getItem().getType();
        boolean tool = Tag.ITEMS_PICKAXES.isTagged(m) || Tag.ITEMS_SHOVELS.isTagged(m);
        boolean armor = m.getEquipmentSlot() == EquipmentSlot.HEAD || m.getEquipmentSlot() == EquipmentSlot.CHEST
                || m.getEquipmentSlot() == EquipmentSlot.LEGS || m.getEquipmentSlot() == EquipmentSlot.FEET;
        if ((tool && trim(p, TrimType.SHAPER)) || (armor && trim(p, TrimType.WARD))) {
            int keep = 0;
            for (int i = 0; i < e.getDamage(); i++) if (roll(0.5)) keep++;
            e.setDamage(e.getDamage() - keep);
            if (e.getDamage() <= 0) e.setCancelled(true);
        }
    }

    // Coast's underwater mining is an attribute: see TrimService.

    // ------------------------------------------------------------------ mobs and loot

    @EventHandler(priority = EventPriority.HIGH)
    public void onMobDeath(EntityDeathEvent e) {
        LivingEntity dead = e.getEntity();
        Player p = dead.getKiller();
        if (p == null || dead instanceof Player) return;
        List<ItemStack> drops = e.getDrops();
        Location at = dead.getLocation();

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
                p.getWorld().spawnParticle(Particle.DUST, p.getLocation().add(0, 1.2, 0), 10, 0.3, 0.4, 0.3, 0,
                        new Particle.DustOptions(org.bukkit.Color.fromRGB(0xB0102A), 1.2f));
            }
        }
        if (trim(p, TrimType.HOST) && roll(num("mob-loot-chance", 0.25)) && !drops.isEmpty()) {
            List<ItemStack> copies = new ArrayList<>();
            for (ItemStack s : drops) copies.add(s.clone());
            drops.addAll(copies);
            at.getWorld().spawnParticle(Particle.WAX_OFF, at.clone().add(0, 0.6, 0), 8, 0.3, 0.3, 0.3, 0);
        }
        if (trim(p, TrimType.VEX) && roll(num("emerald-chance", 0.1))) drops.add(new ItemStack(Material.EMERALD));
        if (trim(p, TrimType.BOLT) && dead instanceof Creeper) drops.add(new ItemStack(Material.GUNPOWDER, 1 + ThreadLocalRandom.current().nextInt(2)));
        if (trim(p, TrimType.EYE) && dead instanceof Enderman) drops.add(new ItemStack(Material.ENDER_PEARL));
        if (trim(p, TrimType.SPIRE) && dead instanceof Shulker) drops.add(new ItemStack(Material.SHULKER_SHELL));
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
        // Eye: endermen never get angry at you
        if (e.getEntity() instanceof Enderman && trim(p, TrimType.EYE)) { e.setCancelled(true); return; }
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
            at.getWorld().spawnParticle(Particle.HEART, at.clone().add(0, 0.8, 0), 6, 0.4, 0.3, 0.4, 0);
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
    public void onShoot(EntityShootBowEvent e) {
        if (!(e.getEntity() instanceof Player p) || !trim(p, TrimType.SENTRY) || !e.shouldConsumeItem()) return;
        if (!roll(num("arrow-save-chance", 0.5))) return;
        e.setConsumeItem(false);
        if (e.getProjectile() instanceof AbstractArrow a) a.setPickupStatus(AbstractArrow.PickupStatus.CREATIVE_ONLY);
        plugin.getServer().getScheduler().runTask(plugin, p::updateInventory);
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
            if (dx == 0 && dz == 0) w.spawnParticle(Particle.SNOWFLAKE, b.getLocation().add(0.5, 1.05, 0.5), 3, 0.3, 0, 0.3, 0);
        }
    }
}
