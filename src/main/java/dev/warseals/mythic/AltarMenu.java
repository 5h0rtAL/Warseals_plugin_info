package dev.warseals.mythic;

import dev.warseals.Warseals;
import dev.warseals.data.ValorService;
import dev.warseals.gui.DepositMenu;
import dev.warseals.gui.Menu;
import dev.warseals.item.Keys;
import dev.warseals.lang.Lang;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemCraftResult;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The Altar's crafting menu: a 4x4 grid (rows 1-4, columns 1-4) and one output slot.
 * Mythical Weapon recipes are checked first, then ordinary 3x3 crafting recipes that fit inside the grid.
 * Everything is decided on the server; the output slot only ever shows a preview.
 */
public final class AltarMenu extends DepositMenu {
    public static final int[] GRID = {10, 11, 12, 13, 19, 20, 21, 22, 28, 29, 30, 31, 37, 38, 39, 40};
    public static final int OUTPUT = 25;
    public static final int INFO = 16;
    private static final Set<Integer> GRID_SET = Arrays.stream(GRID).boxed().collect(Collectors.toUnmodifiableSet());

    private sealed interface Match permits MythicMatch, VanillaMatch { }
    private record MythicMatch(MythicWeapon weapon, int[] used, Optional<Component> reason) implements Match { }
    private record VanillaMatch(int window) implements Match { }

    private final Warseals plugin;
    private final Location altar;
    private final boolean textured;
    private Player viewer;
    private Match current;
    private String lastReason;

    public AltarMenu(Warseals plugin, Location altar) {
        super(6, title(plugin.cfg().altarGuiTexture()), GRID_SET);
        this.plugin = plugin;
        this.altar = altar.clone();
        this.textured = plugin.cfg().altarGuiTexture();
        decorate();
    }

    public Location altar() { return altar; }

    /** With the resource pack, a font glyph draws the Altar's background behind the slots. */
    private static Component title(boolean textured) {
        Component name = Component.text(Lang.raw("altar.title"), TextColor.color(0x3F3F3F));
        if (!textured) return Lang.get("altar.info-name");
        return Component.text()
                .append(Component.text("\uF801\uE000\uF802", NamedTextColor.WHITE).font(Key.key("warseals", "gui")))
                .append(name.font(Key.key("minecraft", "default")))
                .build();
    }

    private void decorate() {
        Inventory inv = getInventory();
        ItemStack filler = textured ? blank() : Menu.icon(Material.BLACK_STAINED_GLASS_PANE, " ");
        ItemStack edge = textured ? filler : Menu.icon(Menu.pane(0x8932B8), " ");
        for (int i = 0; i < inv.getSize(); i++) {
            if (GRID_SET.contains(i) || i == OUTPUT) continue;
            int row = i / 9, col = i % 9;
            inv.setItem(i, row == 0 || row == 5 || col == 0 || col == 8 ? edge : filler);
        }
        List<String> lore = Lang.rawList("altar.info-lore");
        inv.setItem(INFO, Menu.icon(Material.ENCHANTED_BOOK, Lang.raw("altar.info-name"), lore.toArray(new String[0])));
        if (!textured) inv.setItem(27 + 6, Menu.icon(Material.SPECTRAL_ARROW, "<gray>→")); // a hint arrow before the output
    }

    /** An invisible, tooltip-less filler for the textured menu. */
    private static ItemStack blank() {
        ItemStack it = new ItemStack(Material.PAPER);
        ItemMeta meta = it.getItemMeta();
        meta.setItemModel(Keys.model("blank"));
        meta.setHideTooltip(true);
        it.setItemMeta(meta);
        return it;
    }

    @Override
    public void open(Player p) {
        viewer = p;
        super.open(p);
        live(plugin, p, () -> {
            // like a crafting table: walking away or losing the Altar closes it
            if (!AltarBlocks.isAltar(altar.getBlock()) || !p.getWorld().equals(altar.getWorld())
                    || p.getLocation().distanceSquared(altar.clone().add(0.5, 0.5, 0.5)) > 64) p.closeInventory();
        });
        update();
    }

    // ------------------------------------------------------------------ clicks

    public void click(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) { e.setCancelled(true); return; }
        InventoryAction a = e.getAction();
        if (a == InventoryAction.COLLECT_TO_CURSOR) { e.setCancelled(true); return; }
        boolean top = e.getClickedInventory() != null && e.getClickedInventory().equals(getInventory());
        int raw = e.getRawSlot();
        if (top) {
            if (raw == OUTPUT) {
                e.setCancelled(true);
                boolean shift = a == InventoryAction.MOVE_TO_OTHER_INVENTORY;
                boolean pick = a == InventoryAction.PICKUP_ALL || a == InventoryAction.PICKUP_HALF || a == InventoryAction.PICKUP_ONE
                        || a == InventoryAction.PICKUP_SOME || a == InventoryAction.SWAP_WITH_CURSOR || a == InventoryAction.NOTHING;
                if (shift || pick) take(p, shift);
                return;
            }
            if (!GRID_SET.contains(raw)) { e.setCancelled(true); return; }
            later();
            return;
        }
        if (a == InventoryAction.MOVE_TO_OTHER_INVENTORY) {
            e.setCancelled(true);
            ItemStack moving = e.getCurrentItem();
            if (moving == null || moving.isEmpty()) return;
            ItemStack rest = shiftIn(moving.clone());
            e.getClickedInventory().setItem(e.getSlot(), rest);
            later();
        }
    }

    public void drag(InventoryDragEvent e) {
        int size = getInventory().getSize();
        for (int raw : e.getRawSlots()) if (raw < size && !GRID_SET.contains(raw)) { e.setCancelled(true); return; }
        later();
    }

    /** Shift-click from the inventory: top up matching stacks in the grid, then fill empty grid slots. Returns what's left. */
    private ItemStack shiftIn(ItemStack moving) {
        Inventory inv = getInventory();
        for (int slot : GRID) {
            ItemStack there = inv.getItem(slot);
            if (there == null || there.isEmpty() || !there.isSimilar(moving)) continue;
            int room = there.getMaxStackSize() - there.getAmount();
            int n = Math.min(room, moving.getAmount());
            if (n <= 0) continue;
            there.setAmount(there.getAmount() + n);
            moving.setAmount(moving.getAmount() - n);
            if (moving.getAmount() <= 0) return null;
        }
        for (int slot : GRID) {
            ItemStack there = inv.getItem(slot);
            if (there != null && !there.isEmpty()) continue;
            inv.setItem(slot, moving.clone());
            return null;
        }
        return moving;
    }

    private void later() { Bukkit.getScheduler().runTask(plugin, this::update); }

    // ------------------------------------------------------------------ matching

    private String[] ids() {
        String[] ids = new String[GRID.length];
        for (int i = 0; i < GRID.length; i++) ids[i] = AltarRecipes.ingredient(getInventory().getItem(GRID[i]));
        return ids;
    }

    /** The 3x3 crafting matrix that starts at this grid index (top-left of the window). */
    private ItemStack[] matrix(int window) {
        ItemStack[] m = new ItemStack[9];
        for (int k = 0; k < 9; k++) {
            ItemStack it = getInventory().getItem(GRID[window + (k / 3) * 4 + k % 3]);
            m[k] = it == null || it.isEmpty() ? null : it.clone();
        }
        return m;
    }

    private Match match() {
        String[] ids = ids();
        MythicService svc = plugin.mythics();
        for (AltarRecipes.AltarRecipe r : svc.recipes().all()) {
            Optional<AltarPattern.Placement> pl = AltarPattern.match(r.shape(), r.key(), ids);
            if (pl.isPresent()) return new MythicMatch(r.weapon(), pl.get().usedSlots(), svc.checkCraft(viewer, r.weapon()));
        }
        for (String id : ids) if (id != null && id.startsWith("invalid:")) return null;
        OptionalInt window = AltarPattern.fitsIn3x3(ids);
        if (window.isEmpty()) return null;
        ItemCraftResult res = Bukkit.craftItemResult(matrix(window.getAsInt()), altar.getWorld());
        return res.getResult() == null || res.getResult().isEmpty() ? null : new VanillaMatch(window.getAsInt());
    }

    void update() {
        if (viewer == null || !viewer.isOnline()) return;
        current = match();
        ItemStack show = null;
        if (current instanceof MythicMatch m) {
            if (m.reason().isEmpty()) {
                show = plugin.mythics().preview(viewer, m.weapon());
                lastReason = null;
            } else {
                Component why = m.reason().get();
                show = Menu.icon(Material.BARRIER, Lang.raw("altar.output-locked"));
                ItemMeta meta = show.getItemMeta();
                meta.lore(List.of(why.decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false)));
                show.setItemMeta(meta);
                String key = m.weapon().id() + ":" + net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(why);
                if (!key.equals(lastReason)) viewer.sendActionBar(why);
                lastReason = key;
            }
        } else if (current instanceof VanillaMatch v) {
            show = Bukkit.craftItemResult(matrix(v.window()), altar.getWorld()).getResult();
            lastReason = null;
        } else {
            lastReason = null;
            if (!textured) show = Menu.icon(Material.GRAY_STAINED_GLASS_PANE, Lang.raw("altar.output-empty"));
        }
        getInventory().setItem(OUTPUT, show);
    }

    // ------------------------------------------------------------------ taking the result

    private void take(Player p, boolean shift) {
        current = match();
        if (current instanceof MythicMatch m) takeMythic(p, m, shift);
        else if (current instanceof VanillaMatch) takeVanilla(p, shift);
        update();
    }

    private void takeMythic(Player p, MythicMatch m, boolean shift) {
        Optional<Component> reason = plugin.mythics().checkCraft(p, m.weapon()); // checked again at the moment of taking
        if (reason.isPresent()) { p.sendActionBar(reason.get()); return; }
        if (shift ? p.getInventory().firstEmpty() == -1 : !p.getItemOnCursor().isEmpty()) {
            if (shift) p.sendActionBar(Lang.get("mythic.reason.inventory-full"));
            return;
        }
        consume(p, m.used());
        ItemStack weapon = plugin.mythics().claim(p, m.weapon());
        if (shift) p.getInventory().addItem(weapon).values().forEach(left -> ValorService.giveOrDrop(p, left));
        else p.setItemOnCursor(weapon);
        plugin.mythics().craftEffect(altar, m.weapon());
    }

    /** One item from each used slot; containers (buckets) stay behind like in a crafting table. */
    private void consume(Player p, int[] used) {
        Inventory inv = getInventory();
        for (int i : used) {
            int slot = GRID[i];
            ItemStack it = inv.getItem(slot);
            if (it == null || it.isEmpty()) continue;
            Material rem = it.getType().getCraftingRemainingItem();
            if (it.getAmount() <= 1) {
                inv.setItem(slot, rem == null ? null : new ItemStack(rem));
            } else {
                it.setAmount(it.getAmount() - 1);
                if (rem != null) ValorService.giveOrDrop(p, new ItemStack(rem));
            }
        }
    }

    private void takeVanilla(Player p, boolean shift) {
        for (int crafted = 0; crafted < 64; crafted++) {
            Match m = match();
            if (!(m instanceof VanillaMatch v)) return;
            ItemStack preview = Bukkit.craftItemResult(matrix(v.window()), altar.getWorld()).getResult();
            if (preview == null || preview.isEmpty()) return;
            if (shift ? !fits(p.getInventory(), preview) : !fitsCursor(p.getItemOnCursor(), preview)) return;
            ItemCraftResult res = Bukkit.craftItemResult(matrix(v.window()), altar.getWorld(), p);
            ItemStack out = res.getResult();
            if (out == null || out.isEmpty()) return;
            ItemStack[] after = res.getResultingMatrix();
            for (int k = 0; k < 9; k++) {
                ItemStack it = after[k];
                getInventory().setItem(GRID[v.window() + (k / 3) * 4 + k % 3], it == null || it.isEmpty() ? null : it);
            }
            for (ItemStack extra : res.getOverflowItems()) ValorService.giveOrDrop(p, extra);
            if (shift) {
                p.getInventory().addItem(out).values().forEach(left -> ValorService.giveOrDrop(p, left));
            } else {
                ItemStack cursor = p.getItemOnCursor();
                if (cursor.isEmpty()) p.setItemOnCursor(out);
                else { cursor.setAmount(cursor.getAmount() + out.getAmount()); p.setItemOnCursor(cursor); }
                return;
            }
        }
    }

    private static boolean fitsCursor(ItemStack cursor, ItemStack out) {
        return cursor == null || cursor.isEmpty()
                || (cursor.isSimilar(out) && cursor.getAmount() + out.getAmount() <= cursor.getMaxStackSize());
    }

    private static boolean fits(PlayerInventory inv, ItemStack out) {
        int room = 0;
        for (ItemStack it : inv.getStorageContents()) {
            if (it == null || it.isEmpty()) room += out.getMaxStackSize();
            else if (it.isSimilar(out)) room += it.getMaxStackSize() - it.getAmount();
            if (room >= out.getAmount()) return true;
        }
        return false;
    }

    @Override
    public void giveBack(Player p) {
        getInventory().setItem(OUTPUT, null);
        super.giveBack(p);
    }

    /** Ingredients still in the grid (for tests and admin views). */
    public List<ItemStack> grid() {
        List<ItemStack> out = new ArrayList<>();
        for (int s : GRID) out.add(getInventory().getItem(s));
        return out;
    }
}
