package dev.warseals.mythic;

import dev.warseals.fx.Particles;
import dev.warseals.Warseals;
import dev.warseals.item.Keys;
import dev.warseals.item.SpecialItem;
import dev.warseals.lang.Lang;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Altars are placed lodestones the plugin remembers in the chunk's data (list of "x,y,z").
 * A floating sigil (item display) marks each one; right-click opens the Altar's 4x4 crafting menu.
 */
public final class AltarBlocks implements Listener {
    public static final String TAG = "warseals_altar";
    private final Warseals plugin;
    /** Altars in loaded chunks, for the ambient particles and sigil upkeep. */
    private final Set<Location> loaded = new HashSet<>();

    public AltarBlocks(Warseals plugin) {
        this.plugin = plugin;
        for (World w : Bukkit.getWorlds()) for (Chunk c : w.getLoadedChunks()) remember(c);
        Bukkit.getScheduler().runTaskTimer(plugin, this::ambient, 40, 20);
    }

    // ------------------------------------------------------------------ the record

    private static String key(Block b) { return b.getX() + "," + b.getY() + "," + b.getZ(); }

    private static List<String> list(Chunk c) {
        List<String> l = c.getPersistentDataContainer().get(Keys.ALTARS, PersistentDataType.LIST.strings());
        return l == null ? new ArrayList<>() : new ArrayList<>(l);
    }

    public static boolean isAltar(Block b) {
        return b != null && b.getType() == Material.LODESTONE && list(b.getChunk()).contains(key(b));
    }

    private void add(Block b) {
        List<String> l = list(b.getChunk());
        if (!l.contains(key(b))) l.add(key(b));
        b.getChunk().getPersistentDataContainer().set(Keys.ALTARS, PersistentDataType.LIST.strings(), l);
        loaded.add(b.getLocation());
    }

    private void remove(Block b) {
        List<String> l = list(b.getChunk());
        l.remove(key(b));
        if (l.isEmpty()) b.getChunk().getPersistentDataContainer().remove(Keys.ALTARS);
        else b.getChunk().getPersistentDataContainer().set(Keys.ALTARS, PersistentDataType.LIST.strings(), l);
        loaded.remove(b.getLocation());
        sigils(b).forEach(Entity::remove);
    }

    private void remember(Chunk c) {
        for (String s : list(c)) {
            String[] p = s.split(",");
            try {
                loaded.add(new Location(c.getWorld(), Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2])));
            } catch (RuntimeException ignored) { }
        }
    }

    // ------------------------------------------------------------------ the sigil

    private static List<Entity> sigils(Block b) {
        String k = key(b);
        List<Entity> out = new ArrayList<>();
        for (Entity e : b.getWorld().getNearbyEntities(b.getLocation().add(0.5, 0.5, 0.5), 1.5, 1.5, 1.5)) {
            if (e instanceof ItemDisplay && k.equals(e.getPersistentDataContainer().get(Keys.ALTAR_DISPLAY, PersistentDataType.STRING))) out.add(e);
        }
        return out;
    }

    /** The pedestal model is drawn over the lodestone, filling its block, so the Altar reads as one carved piece. */
    private static void spawnSigil(Block b) {
        Location at = b.getLocation().add(0.5, 0.5, 0.5);
        b.getWorld().spawn(at, ItemDisplay.class, d -> {
            ItemStack icon = new ItemStack(Material.LODESTONE);
            ItemMeta meta = icon.getItemMeta();
            meta.setItemModel(Keys.model("altar_sigil"));
            meta.setEnchantmentGlintOverride(true);
            icon.setItemMeta(meta);
            d.setItemStack(icon);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setBillboard(Display.Billboard.FIXED);
            d.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(1f, 1f, 1f), new AxisAngle4f()));
            d.setBrightness(new Display.Brightness(15, 15));
            d.addScoreboardTag(TAG);
            d.getPersistentDataContainer().set(Keys.ALTAR_DISPLAY, PersistentDataType.STRING, key(b));
        });
    }

    /** Ambient particles near players, and a new sigil for any Altar that lost its own. */
    private void ambient() {
        for (Location l : new ArrayList<>(loaded)) {
            if (!l.isWorldLoaded() || !l.getWorld().isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4)) { loaded.remove(l); continue; }
            Block b = l.getBlock();
            if (!isAltar(b)) { loaded.remove(l); continue; }
            if (l.getWorld().getNearbyPlayers(l, 24).isEmpty()) continue;
            if (sigils(b).isEmpty()) spawnSigil(b);
            Particles.spawn(l.getWorld(), Particle.ENCHANT, l.clone().add(0.5, 1.15, 0.5), 8, 0.4, 0.3, 0.4, 0.6, null);
            Particles.spawn(l.getWorld(), Particle.END_ROD, l.clone().add(0.5, 1.1, 0.5), 1, 0.25, 0.25, 0.25, 0.005, null);
        }
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent e) { remember(e.getChunk()); }

    // ------------------------------------------------------------------ placing and breaking

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (SpecialItem.of(e.getItemInHand()).orElse(null) != SpecialItem.ALTAR) return;
        Block b = e.getBlockPlaced();
        add(b);
        sigils(b).forEach(Entity::remove);
        spawnSigil(b);
        b.getWorld().playSound(b.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1f, 0.7f);
        Particles.spawn(b.getWorld(), Particle.ENCHANT, b.getLocation().add(0.5, 1.2, 0.5), 60, 0.5, 0.5, 0.5, 1);
        e.getPlayer().sendActionBar(Lang.get("altar.placed"));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Block b = e.getBlock();
        if (!isAltar(b)) return;
        e.setDropItems(false);
        remove(b);
        closeMenus(b.getLocation());
        if (e.getPlayer().getGameMode() != GameMode.CREATIVE) {
            b.getWorld().dropItemNaturally(b.getLocation().add(0.5, 0.5, 0.5), SpecialItem.ALTAR.create(1));
        }
        e.getPlayer().sendActionBar(Lang.get("altar.broken"));
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent e) { e.blockList().removeIf(AltarBlocks::isAltar); }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) { e.blockList().removeIf(AltarBlocks::isAltar); }

    @EventHandler(ignoreCancelled = true)
    public void onPistonPush(BlockPistonExtendEvent e) { if (e.getBlocks().stream().anyMatch(AltarBlocks::isAltar)) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void onPistonPull(BlockPistonRetractEvent e) { if (e.getBlocks().stream().anyMatch(AltarBlocks::isAltar)) e.setCancelled(true); }

    private static void closeMenus(Location altar) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof AltarMenu m && m.altar().equals(altar)) p.closeInventory();
        }
    }

    // ------------------------------------------------------------------ opening the menu

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || !isAltar(e.getClickedBlock())) return;
        Player p = e.getPlayer();
        // like a crafting table: sneaking with something in hand places or uses it instead
        if (p.isSneaking() && (!p.getInventory().getItemInMainHand().isEmpty() || !p.getInventory().getItemInOffHand().isEmpty())) {
            if (e.getItem() != null && e.getItem().getType() == Material.COMPASS) e.setCancelled(true); // no lodestone linking
            return;
        }
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        new AltarMenu(plugin, e.getClickedBlock().getLocation()).open(p);
        p.playSound(p.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 0.6f, 1.2f);
    }
}
