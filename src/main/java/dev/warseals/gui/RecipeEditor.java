package dev.warseals.gui;

import dev.warseals.Warseals;
import dev.warseals.item.SealItems;
import dev.warseals.item.SpecialItem;
import dev.warseals.item.Text;
import dev.warseals.mythic.MythicItems;
import dev.warseals.mythic.MythicWeapon;
import dev.warseals.secret.SecretBlade;
import org.bukkit.Material;
import org.bukkit.configuration.Configuration;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The admin menu's recipe editor. It lists every crafting table recipe (recipes: in config.yml) and every Altar
 * recipe (altar-recipes:). Opening one shows its grid: put any item from your inventory on a grid slot to use it
 * there (the item stays yours; the grid only shows a copy), click a slot with an empty hand to clear it. Save
 * writes the recipe to config.yml and reloads recipes at once.
 */
public final class RecipeEditor {
    private static final String PERM = "warseals.admin";
    private static final int[] GRID3 = {10, 11, 12, 19, 20, 21, 28, 29, 30};
    private static final int[] GRID4 = {10, 11, 12, 13, 19, 20, 21, 22, 28, 29, 30, 31, 37, 38, 39, 40};
    private static final int[] LIST_SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
    private static final int[] ALTAR_SLOTS = {37, 38, 39, 41, 42, 43};

    private final Warseals plugin;

    public RecipeEditor(Warseals plugin) { this.plugin = plugin; }

    /** Which recipe is being edited: a crafting table one (3x3) or an Altar one (4x4). */
    record Target(boolean altar, String id) {
        int size() { return altar ? 4 : 3; }
        String section() { return altar ? "altar-recipes" : "recipes"; }
        String path() { return section() + "." + id; }
        int[] grid() { return altar ? GRID4 : GRID3; }
    }

    private boolean allowed(Player admin) {
        if (admin.hasPermission(PERM)) return true;
        admin.closeInventory();
        PlayerMenus.notAllowed(admin);
        return false;
    }

    // ------------------------------------------------------------------ the list

    public void openList(Player admin) {
        if (!allowed(admin)) return;
        Menu m = new Menu(6, "<dark_red>Recipe Editor");
        m.set(4, Menu.icon(Material.CRAFTING_TABLE, "<gold>Crafting table recipes",
                "<gray>Left-click a recipe to edit it.", "<gray>Right-click to switch it on or off."));
        SpecialItem[] items = SpecialItem.values();
        for (int i = 0; i < items.length && i < LIST_SLOTS.length; i++) {
            Target t = new Target(false, items[i].id());
            m.button(LIST_SLOTS[i], listIcon(items[i].create(1), t), e -> listClick(admin, t, e));
        }
        m.set(31, Menu.icon(Material.LODESTONE, "<light_purple>Altar recipes <gray>(4x4)",
                "<gray>The Mythical Weapons, forged at the Altar."));
        MythicWeapon[] weapons = MythicWeapon.values();
        for (int i = 0; i < weapons.length && i < ALTAR_SLOTS.length; i++) {
            Target t = new Target(true, weapons[i].id());
            m.button(ALTAR_SLOTS[i], listIcon(mythicIcon(weapons[i]), t), e -> listClick(admin, t, e));
        }
        m.button(45, Menu.icon(Material.ARROW, "<gray>Back to players"), e -> { if (allowed(admin)) plugin.adminMenus().openPlayers(admin, 0); });
        m.button(53, Menu.icon(Material.BARRIER, "<red>Close"), e -> admin.closeInventory());
        m.frame(Material.RED_STAINED_GLASS_PANE, Material.BLACK_STAINED_GLASS_PANE);
        m.open(admin);
    }

    private ItemStack listIcon(ItemStack base, Target t) {
        ConfigurationSection r = plugin.getConfig().getConfigurationSection(t.path());
        List<String> lore = new ArrayList<>();
        lore.add("");
        if (r == null) {
            lore.add("<dark_gray>No recipe yet: it can't be crafted.");
        } else {
            lore.add(r.getBoolean("enabled", true) ? "<green>● On" : "<red>● Off");
            if (!t.altar()) lore.add("<gray>Makes: <white>" + Math.max(1, r.getInt("amount", 1)));
            for (String row : r.getStringList("shape")) lore.add("<dark_gray>[<white>" + row.replace(' ', '·').replace('.', '·') + "<dark_gray>]");
        }
        lore.add("");
        lore.add("<yellow>Left-click: <white>edit");
        if (r != null) lore.add("<yellow>Right-click: <white>switch on/off");
        ItemStack icon = base.clone();
        icon.editMeta(meta -> meta.lore(lore.stream().map(Text::item).toList()));
        icon.setAmount(1);
        return Menu.glow(icon, r != null && r.getBoolean("enabled", true));
    }

    private void listClick(Player admin, Target t, InventoryClickEvent e) {
        if (!allowed(admin)) return;
        if (e.isRightClick()) {
            ConfigurationSection r = plugin.getConfig().getConfigurationSection(t.path());
            if (r == null) { admin.sendMessage(Text.msg("<gray>That item has no recipe yet. Left-click to make one.")); return; }
            boolean now = !r.getBoolean("enabled", true);
            plugin.getConfig().set(t.path() + ".enabled", now);
            apply(admin, (now ? "switched on" : "switched off") + " the " + t.id() + " recipe");
            openList(admin);
            return;
        }
        new Session(admin, t).open();
    }

    /** Saves config.yml and reloads, so the change is live straight away. */
    private void apply(Player admin, String what) {
        plugin.saveConfig();
        plugin.reload();
        admin.sendMessage(Text.msg("<green>You " + what + "."));
        plugin.getLogger().info(admin.getName() + " " + what);
    }

    // ------------------------------------------------------------------ the editor

    /** One admin editing one recipe. Changes live here until Save. */
    private final class Session {
        final Player admin;
        final Target t;
        final String[] cells;
        int amount = 1;
        boolean enabled = true;
        boolean dirty;
        Menu m;

        Session(Player admin, Target t) {
            this.admin = admin;
            this.t = t;
            this.cells = new String[t.size() * t.size()];
            load(plugin.getConfig().getConfigurationSection(t.path()));
            dirty = false;
        }

        /** Reads a recipe section into the grid, laid out from the top-left corner. */
        void load(ConfigurationSection r) {
            java.util.Arrays.fill(cells, null);
            amount = 1;
            enabled = true;
            if (r == null) return;
            enabled = r.getBoolean("enabled", true);
            amount = Math.max(1, Math.min(64, r.getInt("amount", 1)));
            ConfigurationSection ing = r.getConfigurationSection("ingredients");
            List<String> shape = r.getStringList("shape");
            int n = t.size();
            for (int row = 0; row < Math.min(n, shape.size()); row++) {
                String line = shape.get(row);
                for (int col = 0; col < Math.min(n, line.length()); col++) {
                    char c = line.charAt(col);
                    if (c == ' ' || c == '.' || ing == null) continue;
                    String spec = ing.getString(String.valueOf(c));
                    if (spec != null && PlayerMenus.ingredientIcon(spec) != null) cells[row * n + col] = spec;
                }
            }
            dirty = true;
        }

        void open() {
            String kind = t.altar() ? "Altar" : "Crafting";
            m = new Menu(6, "<dark_red>Edit " + kind + " <gray>→ " + t.id());
            draw();
            m.frame(Material.RED_STAINED_GLASS_PANE, Material.BLACK_STAINED_GLASS_PANE);
            drawGrid();
            m.allowOwnInventory(this::shiftClick, this::drag);
            m.open(admin);
        }

        void draw() {
            drawGrid();
            m.set(24, Menu.icon(Material.SPECTRAL_ARROW, t.altar() ? "<gray>Forged at the Altar" : "<gray>Crafted in a crafting table"));
            m.set(25, result());
            if (!t.altar()) {
                m.button(33, Menu.icon(Material.RED_STAINED_GLASS_PANE, "<red>-1 made", "<gray>Shift-click: -8"), guard(e -> {
                    amount = Math.max(1, amount - (e.isShiftClick() ? 8 : 1));
                    changed();
                }));
                ItemStack count = Menu.icon(Material.PAPER, "<white>Makes " + amount, "<gray>How many one craft gives.");
                count.setAmount(amount);
                m.set(34, count);
                m.button(35, Menu.icon(Material.LIME_STAINED_GLASS_PANE, "<green>+1 made", "<gray>Shift-click: +8"), guard(e -> {
                    amount = Math.min(64, amount + (e.isShiftClick() ? 8 : 1));
                    changed();
                }));
            }
            m.button(16, Menu.glow(Menu.icon(enabled ? Material.LIME_DYE : Material.GRAY_DYE,
                    enabled ? "<green>Recipe on" : "<red>Recipe off", "<yellow>Click to switch"), enabled), guard(e -> {
                enabled = !enabled;
                changed();
            }));
            m.set(4, Menu.icon(Material.BOOK, "<gold>How to edit",
                    "<gray>Click a grid slot while holding an item", "<gray>to put a copy of it there (you keep the item).",
                    "<gray>Drag across slots to fill several.", "<gray>Shift-click an item in your inventory",
                    "<gray>to put it in the next empty slot.", "<gray>Click a slot with an empty hand to clear it.",
                    "", "<gray>Only the item type counts: names and", "<gray>enchantments are ignored, except for",
                    "<gray>Warseals items (Warheart, Ember...).",
                    "", "<gray>The recipe is trimmed to its filled area,", "<gray>so it can be made anywhere in the grid."));
            m.button(45, Menu.icon(Material.ARROW, "<gray>Back", "<dark_gray>Unsaved changes are dropped."), guard(e -> openList(admin)));
            m.button(47, Menu.icon(Material.BUCKET, "<white>Clear grid"), guard(e -> {
                java.util.Arrays.fill(cells, null);
                changed();
            }));
            m.button(48, Menu.icon(Material.WRITABLE_BOOK, "<aqua>Load the default", "<gray>Puts back the recipe Warseals ships with.", "<gray>Press Save to keep it."),
                    guard(e -> {
                        Configuration d = plugin.getConfig().getDefaults();
                        ConfigurationSection def = d == null ? null : d.getConfigurationSection(t.path());
                        if (def == null) { admin.sendMessage(Text.msg("<gray>Warseals has no default recipe for this item.")); java.util.Arrays.fill(cells, null); }
                        else load(def);
                        changed();
                    }));
            m.button(50, Menu.icon(Material.CLOCK, "<gray>Undo changes", "<gray>Goes back to the saved recipe."), guard(e -> {
                load(plugin.getConfig().getConfigurationSection(t.path()));
                dirty = false;
                draw();
            }));
            m.button(51, Menu.glow(Menu.icon(Material.EMERALD_BLOCK, "<green><bold>Save",
                    dirty ? "<yellow>You have unsaved changes." : "<gray>No changes yet.",
                    "<gray>Writes config.yml and reloads recipes."), dirty), guard(e -> save()));
            m.button(53, Menu.icon(Material.BARRIER, "<red>Close", "<dark_gray>Unsaved changes are dropped."), e -> admin.closeInventory());
        }

        void drawGrid() {
            int[] grid = t.grid();
            for (int i = 0; i < grid.length; i++) {
                int cell = i;
                ItemStack icon = cells[i] == null ? null : PlayerMenus.ingredientIcon(cells[i]);
                if (icon != null) icon = Menu.withLore(icon, "", "<dark_gray>" + cells[i], "<yellow>Click with an empty hand to clear");
                m.button(grid[i], icon, guard(e -> gridClick(cell, e)));
            }
        }

        ItemStack result() {
            ItemStack out = t.altar() ? MythicWeapon.parse(t.id()).map(RecipeEditor::mythicIcon).orElse(new ItemStack(Material.BARRIER))
                    : SpecialItem.parse(t.id()).map(s -> s.create(1)).orElse(new ItemStack(Material.BARRIER));
            out.setAmount(t.altar() ? 1 : amount);
            return out;
        }

        void gridClick(int cell, InventoryClickEvent e) {
            ItemStack held = e.getClick() == ClickType.NUMBER_KEY
                    ? admin.getInventory().getItem(e.getHotbarButton())
                    : admin.getItemOnCursor();
            if (held == null || held.isEmpty()) {
                if (cells[cell] == null) return;
                cells[cell] = null;
                changed();
                return;
            }
            String spec = spec(held);
            if (spec == null) { refuse(); return; }
            cells[cell] = spec;
            changed();
        }

        void shiftClick(InventoryClickEvent e) {
            if (!allowed(admin)) return;
            String spec = spec(e.getCurrentItem());
            if (e.getCurrentItem() == null || e.getCurrentItem().isEmpty()) return;
            if (spec == null) { refuse(); return; }
            for (int i = 0; i < cells.length; i++) {
                if (cells[i] == null) { cells[i] = spec; changed(); return; }
            }
            admin.sendMessage(Text.msg("<gray>The grid is full. Clear a slot first."));
        }

        void drag(InventoryDragEvent e) {
            if (!allowed(admin)) return;
            String spec = spec(e.getOldCursor());
            if (spec == null) { refuse(); return; }
            int[] grid = t.grid();
            boolean any = false;
            for (int raw : e.getRawSlots()) {
                for (int i = 0; i < grid.length; i++) if (grid[i] == raw) { cells[i] = spec; any = true; }
            }
            if (any) {
                // the drag is cancelled, so the cursor keeps its items; redraw once the click is done
                org.bukkit.Bukkit.getScheduler().runTask(plugin, this::changed);
            }
        }

        void refuse() {
            admin.sendMessage(Text.msg("<red>Seals, Mythical Weapons and the Gravebreaker can't be ingredients."));
        }

        void changed() {
            dirty = true;
            draw();
        }

        java.util.function.Consumer<InventoryClickEvent> guard(java.util.function.Consumer<InventoryClickEvent> action) {
            return e -> { if (allowed(admin)) action.accept(e); };
        }

        void save() {
            int n = t.size();
            int top = n, bottom = -1, left = n, right = -1;
            for (int i = 0; i < cells.length; i++) {
                if (cells[i] == null) continue;
                int row = i / n, col = i % n;
                top = Math.min(top, row); bottom = Math.max(bottom, row);
                left = Math.min(left, col); right = Math.max(right, col);
            }
            if (bottom < 0) { admin.sendMessage(Text.msg("<red>Put at least one ingredient in the grid first.")); return; }
            char empty = t.altar() ? '.' : ' ';
            Map<String, Character> letters = new LinkedHashMap<>();
            List<String> shape = new ArrayList<>();
            for (int row = top; row <= bottom; row++) {
                StringBuilder line = new StringBuilder();
                for (int col = left; col <= right; col++) {
                    String spec = cells[row * n + col];
                    if (spec == null) { line.append(empty); continue; }
                    line.append(letters.computeIfAbsent(spec, s -> letterFor(s, letters)));
                }
                shape.add(line.toString());
            }
            var c = plugin.getConfig();
            c.set(t.path(), null);
            c.set(t.path() + ".enabled", enabled);
            if (!t.altar()) c.set(t.path() + ".amount", amount);
            c.set(t.path() + ".shape", shape);
            for (var en : letters.entrySet()) c.set(t.path() + ".ingredients." + en.getValue(), en.getKey());
            dirty = false;
            apply(admin, "saved the " + t.id() + " recipe");
            draw();
        }
    }

    /** A letter for an ingredient: its own first letter when free (D for DIAMOND), else the first free one. */
    static char letterFor(String spec, Map<String, Character> taken) {
        String name = spec.toLowerCase(Locale.ROOT).startsWith("warseals:") ? spec.substring(9) : spec;
        char first = Character.toUpperCase(name.isEmpty() ? 'A' : name.charAt(0));
        if (Character.isLetter(first) && !taken.containsValue(first)) return first;
        for (char ch = 'A'; ch <= 'Z'; ch++) if (!taken.containsValue(ch)) return ch;
        throw new IllegalStateException("more than 26 ingredients");
    }

    /** What config.yml calls an item: DIAMOND_BLOCK, or warseals:warheart. Null for items that can't be ingredients. */
    static String spec(ItemStack it) {
        if (it == null || it.isEmpty()) return null;
        if (SealItems.isSeal(it) || MythicItems.isMythic(it) || SecretBlade.is(it)) return null;
        Optional<SpecialItem> sp = SpecialItem.of(it);
        if (sp.isPresent()) return "warseals:" + sp.get().id();
        return it.getType().name();
    }

    /** A display copy of a Mythical Weapon (no claim data). */
    static ItemStack mythicIcon(MythicWeapon w) {
        ItemStack icon = new ItemStack(w.base());
        icon.editMeta(meta -> {
            meta.setItemModel(dev.warseals.item.Keys.model(w.id()));
            meta.displayName(MythicItems.name(w).decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false));
            meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES, org.bukkit.inventory.ItemFlag.HIDE_ENCHANTS);
        });
        return icon;
    }
}
