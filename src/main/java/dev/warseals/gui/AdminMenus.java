package dev.warseals.gui;

import dev.warseals.Warseals;
import dev.warseals.data.ValorService;
import dev.warseals.item.SpecialItem;
import dev.warseals.item.Text;
import dev.warseals.model.SealType;
import dev.warseals.model.Tier;
import dev.warseals.trim.TrimKit;
import dev.warseals.trim.TrimType;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** The /sealadmin menu: player list, per-player panel, item giver. */
public final class AdminMenus {
    private static final String PERM = "warseals.admin";
    private static final int PAGE_SIZE = 44;
    private final Warseals plugin;

    public AdminMenus(Warseals plugin) { this.plugin = plugin; }

    /** Wraps a button so it re-checks the permission on every click. */
    private Consumer<org.bukkit.event.inventory.InventoryClickEvent> guarded(Player admin, Runnable action) {
        return e -> {
            if (!admin.hasPermission(PERM)) { admin.closeInventory(); PlayerMenus.notAllowed(admin); return; }
            action.run();
        };
    }

    // ------------------------------------------------------------------ player list

    public void openPlayers(Player admin, int page) {
        List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
        players.sort(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER));
        int pages = Math.max(1, (players.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int pg = Math.max(0, Math.min(page, pages - 1));
        Menu m = new Menu(6, "<dark_red>Warseals Admin <dark_gray>(" + (pg + 1) + "/" + pages + ")");
        for (int i = 0; i < PAGE_SIZE && pg * PAGE_SIZE + i < players.size(); i++) {
            Player t = players.get(pg * PAGE_SIZE + i);
            UUID id = t.getUniqueId();
            m.button(i + 1, head(t, "<yellow>" + t.getName(), summary(t)), guarded(admin, () -> openPanel(admin, id)));
        }
        if (pg > 0) m.button(48, Menu.icon(Material.ARROW, "<gray>Previous page"), guarded(admin, () -> openPlayers(admin, pg - 1)));
        if (pg < pages - 1) m.button(50, Menu.icon(Material.ARROW, "<gray>Next page"), guarded(admin, () -> openPlayers(admin, pg + 1)));
        m.button(45, Menu.icon(Material.CHEST, "<gold>Give items to yourself"), guarded(admin, () -> openItems(admin, admin.getUniqueId())));
        m.button(46, Menu.icon(Material.CRAFTING_TABLE, "<gold>Recipe editor",
                "<gray>Change any crafting table or Altar", "<gray>recipe: ingredients, shape, amount,", "<gray>or switch it off."),
                guarded(admin, () -> plugin.recipeEditor().openList(admin)));
        m.button(47, tagsIcon(), e -> { });
        m.button(49, Menu.icon(Material.REPEATER, "<green>Reload config", "<gray>Re-reads config.yml and recipes."),
                guarded(admin, () -> {
                    plugin.reload();
                    admin.sendMessage(Text.msg("<green>Config reloaded."));
                    openPlayers(admin, pg);
                }));
        m.button(53, Menu.icon(Material.BARRIER, "<red>Close"), e -> admin.closeInventory());
        m.frame(Material.RED_STAINED_GLASS_PANE, Material.BLACK_STAINED_GLASS_PANE);
        m.open(admin);
    }

    /** Lists the Warseals entity tags, for command blocks and datapacks. */
    private ItemStack tagsIcon() {
        List<String> lore = new ArrayList<>();
        lore.add("<gray>Use these in selectors, e.g.");
        lore.add("<white>@e[type=item,tag=warseals.gravebreaker]");
        lore.add("<white>@a[tag=warseals.holding.emberfall]");
        lore.add("");
        lore.add("<gray>Dropped items: <white>warseals.item <gray>plus:");
        lore.add("<white> warseals.seal, warseals.seal.<seal>, warseals.rank.<rank>");
        lore.add("<white> warseals.<item> <gray>(valor_token, warheart, altar...)");
        lore.add("<white> warseals.mythic, warseals.<weapon> <gray>(emberfall...)");
        lore.add("<white> warseals.gravebreaker");
        lore.add("<gray>Players: <white>warseals.seal.<seal>, warseals.rank.<rank>,");
        lore.add("<white> warseals.tarnished, warseals.holding.<item tag>");
        lore.add("");
        lore.add("<dark_gray>Full list: /sealadmin tags");
        return Menu.icon(Material.NAME_TAG, "<aqua>Entity tags", lore.toArray(new String[0]));
    }

    private String[] summary(Player t) {
        SealType type = plugin.store().type(t);
        return new String[]{
                "<gray>Seal: " + Icons.colored(type, type.displayName()),
                "<gray>Rank: <white>" + plugin.store().tier(t).displayName(),
                "<gray>Valor: <white>" + plugin.store().valor(t) + (plugin.store().tarnished(t) ? " <red>(Tarnished)" : ""),
                plugin.combat().isMarked(t) ? "<gold>⚑ Battle Marked" : "<dark_gray>Not in battle",
                trimLine(t),
                "", "<yellow>Click to manage"};
    }

    private String trimLine(Player t) {
        if (!plugin.cfg().trimsOn()) return "";
        TrimType tt = plugin.trims().trim(t);
        return "<gray>Trim: " + (tt == null ? "<dark_gray>none" : "<" + tt.hex() + ">" + tt.displayName());
    }

    private static ItemStack head(Player t, String name, String... lore) {
        ItemStack it = Menu.icon(Material.PLAYER_HEAD, name, lore);
        SkullMeta meta = (SkullMeta) it.getItemMeta();
        meta.setOwningPlayer(t);
        it.setItemMeta(meta);
        return it;
    }

    // ------------------------------------------------------------------ player panel

    public void openPanel(Player admin, UUID targetId) {
        Player t = Bukkit.getPlayer(targetId);
        if (t == null) {
            admin.sendMessage(Text.msg("<red>That player went offline."));
            openPlayers(admin, 0);
            return;
        }
        SealType type = plugin.store().type(t);
        Tier tier = plugin.store().tier(t);
        int valor = plugin.store().valor(t);
        int max = plugin.cfg().valorRules().max();
        Menu m = new Menu(6, "<dark_red>Manage <gray>" + t.getName());
        Runnable refresh = () -> openPanel(admin, targetId);

        m.set(4, head(t, "<yellow>" + t.getName(), summary(t)));

        // Seal type row
        m.set(18, Menu.icon(Material.NAME_TAG, "<gold>Seal", "<gray>Click a seal to assign it."));
        int[] typeSlots = {19, 20, 21, 22, 23, 24};
        SealType[] types = SealType.values();
        for (int i = 0; i < types.length; i++) {
            SealType st = types[i];
            ItemStack icon = Icons.seal(st, tier, Icons.colored(st, st.displayName()),
                    st == type ? "<green>Current seal" : "<yellow>Click to assign");
            m.button(typeSlots[i], Menu.glow(icon, st == type), guarded(admin, () -> online(admin, targetId, p -> {
                plugin.store().setType(p, st);
                plugin.abilities().resetCooldowns(p);
                log(admin, "set " + p.getName() + "'s seal to " + st.displayName());
                p.sendMessage(Text.msg("<gray>An admin set your seal to " + Icons.colored(st, st.displayName()) + "."));
            }, refresh)));
        }

        // Rank row
        m.set(27, Menu.icon(Material.EXPERIENCE_BOTTLE, "<gold>Rank"));
        int[] tierSlots = {29, 31, 33};
        Material[] tierIcons = {Material.IRON_INGOT, Material.DIAMOND, Material.NETHERITE_INGOT};
        for (Tier tr : Tier.values()) {
            ItemStack icon = Menu.icon(tierIcons[tr.index()], "<white>" + tr.displayName() + " <gray>" + tr.numeral(),
                    tr == tier ? "<green>Current rank" : "<yellow>Click to set");
            m.button(tierSlots[tr.index()], Menu.glow(icon, tr == tier), guarded(admin, () -> online(admin, targetId, p -> {
                plugin.store().setTier(p, tr);
                log(admin, "set " + p.getName() + "'s rank to " + tr.displayName());
            }, refresh)));
        }

        // Valor row
        m.button(37, Menu.icon(Material.GRAY_DYE, "<gray>Set Valor to 0", "<red>Tarnishes the seal."),
                guarded(admin, () -> online(admin, targetId, p -> setValor(admin, p, 0), refresh)));
        m.button(38, Menu.icon(Material.RED_STAINED_GLASS_PANE, "<red>-1 Valor"),
                guarded(admin, () -> online(admin, targetId, p -> setValor(admin, p, plugin.store().valor(p) - 1), refresh)));
        ItemStack v = Menu.icon(valor > 0 ? Material.RED_DYE : Material.GRAY_DYE, "<red>❤ Valor: <white>" + valor + "<gray>/" + max);
        v.setAmount(Math.max(1, valor));
        m.set(40, v);
        m.button(42, Menu.icon(Material.LIME_STAINED_GLASS_PANE, "<green>+1 Valor"),
                guarded(admin, () -> online(admin, targetId, p -> setValor(admin, p, plugin.store().valor(p) + 1), refresh)));
        m.button(43, Menu.icon(Material.TOTEM_OF_UNDYING, "<green>Set Valor to max (" + max + ")"),
                guarded(admin, () -> online(admin, targetId, p -> setValor(admin, p, max), refresh)));

        // Actions row
        m.button(45, Menu.icon(Material.ARROW, "<gray>Back to players"), guarded(admin, () -> openPlayers(admin, 0)));
        m.button(47, Menu.icon(Material.CLOCK, "<aqua>Reset cooldowns"), guarded(admin, () -> online(admin, targetId, p -> {
            plugin.abilities().resetCooldowns(p);
            log(admin, "reset " + p.getName() + "'s cooldowns");
        }, refresh)));
        m.button(48, Menu.icon(Material.COMPASS, "<green>Reroll seal", "<gray>Random new seal, rank kept."),
                guarded(admin, () -> online(admin, targetId, p -> {
                    SealType next = plugin.store().randomType(plugin.store().type(p));
                    plugin.store().setType(p, next);
                    plugin.abilities().resetCooldowns(p);
                    log(admin, "rerolled " + p.getName() + " to " + next.displayName());
                }, refresh)));
        m.button(49, Menu.icon(Material.AMETHYST_SHARD, "<light_purple>Re-give seal item", "<gray>Fixes a lost or broken seal item."),
                guarded(admin, () -> online(admin, targetId, p -> {
                    plugin.store().sweep(p);
                    plugin.store().refreshSeal(p);
                    log(admin, "re-gave " + p.getName() + "'s seal");
                }, refresh)));
        m.button(50, Menu.icon(Material.CHEST, "<gold>Give items", "<gray>Scrolls, writs, tokens..."),
                guarded(admin, () -> openItems(admin, targetId)));
        m.button(51, Menu.icon(Material.MILK_BUCKET, "<white>Cleanse", "<gray>Clears Battle Mark, bleed,", "<gray>shackles and Rent Mail."),
                guarded(admin, () -> online(admin, targetId, p -> {
                    plugin.status().clear(p.getUniqueId());
                    plugin.combat().clearMark(p);
                    log(admin, "cleansed " + p.getName());
                }, refresh)));
        if (plugin.cfg().trimsOn()) {
            TrimType cur = plugin.trims().trim(t);
            m.button(46, Menu.icon(cur == null ? Material.ARMOR_STAND : cur.icon(), "<aqua>Trims",
                    "<gray>Current: " + (cur == null ? "<dark_gray>none" : "<" + cur.hex() + ">" + cur.displayName()),
                    "<gray>Give or remove a trim."), guarded(admin, () -> openTrims(admin, targetId)));
        }
        m.button(52, Menu.icon(Material.TRIPWIRE_HOOK, "<yellow>Reset keybinds", "<gray>Back to the server's default keys."),
                guarded(admin, () -> online(admin, targetId, p -> {
                    plugin.keybinds().reset(p);
                    log(admin, "reset " + p.getName() + "'s keybinds");
                }, refresh)));
        m.button(53, Menu.icon(Material.BARRIER, "<red>Close"), e -> admin.closeInventory());
        m.frame(Material.RED_STAINED_GLASS_PANE, Material.BLACK_STAINED_GLASS_PANE);
        m.open(admin);
    }

    // ------------------------------------------------------------------ trims

    /** Click a trim to dress the player in a full diamond set with it. */
    public void openTrims(Player admin, UUID targetId) {
        Player t = Bukkit.getPlayer(targetId);
        if (t == null) { admin.sendMessage(Text.msg("<red>That player went offline.")); openPlayers(admin, 0); return; }
        TrimType cur = plugin.trims().trim(t);
        Menu m = new Menu(5, "<dark_red>Trims <gray>→ " + t.getName());
        Runnable refresh = () -> openTrims(admin, targetId);
        int slot = 0;
        for (TrimType tt : TrimType.values()) {
            ItemStack icon = Menu.icon(tt.icon(), "<" + tt.hex() + ">" + tt.displayName(),
                    "<gray>" + tt.abilityName(),
                    tt == cur ? "<green>Current trim" : "<yellow>Click to give a full diamond set",
                    plugin.cfg().raw().getBoolean("trims.admin-kit-loadout", true) ? "<gray>(enchanted, plus the PvP loadout)" : "<gray>(enchanted)",
                    plugin.cfg().trimEnabled(tt) ? "" : "<red>Disabled on this server");
            m.button(slot++, Menu.glow(icon, tt == cur), guarded(admin, () -> online(admin, targetId, p -> {
                TrimKit.equip(p, tt);
                if (plugin.cfg().raw().getBoolean("trims.admin-kit-loadout", true)) TrimKit.loadout(p);
                plugin.trims().recompute(p);
                log(admin, "gave " + p.getName() + " the " + tt.displayName() + " trim");
                p.sendMessage(Text.msg("<gray>An admin gave you the <" + tt.hex() + ">" + tt.displayName() + "</" + tt.hex() + "> trim."));
            }, refresh)));
        }
        m.set(31, head(t, "<yellow>" + t.getName(), trimLine(t)));
        m.button(36, Menu.icon(Material.ARROW, "<gray>Back"), guarded(admin, () -> openPanel(admin, targetId)));
        m.button(38, Menu.icon(Material.GRINDSTONE, "<red>Remove trim", "<gray>Takes the trim off every armor piece worn."),
                guarded(admin, () -> online(admin, targetId, p -> {
                    TrimKit.strip(p);
                    plugin.trims().recompute(p);
                    log(admin, "removed " + p.getName() + "'s trim");
                }, refresh)));
        m.button(40, Menu.icon(Material.CLOCK, "<aqua>Reset trim cooldown"), guarded(admin, () -> online(admin, targetId, p -> {
            plugin.trims().resetCooldowns(p);
            log(admin, "reset " + p.getName() + "'s trim cooldown");
        }, refresh)));
        m.button(44, Menu.icon(Material.BARRIER, "<red>Close"), e -> admin.closeInventory());
        m.frame(Material.RED_STAINED_GLASS_PANE, Material.BLACK_STAINED_GLASS_PANE);
        m.open(admin);
    }

    private void setValor(Player admin, Player p, int value) {
        plugin.store().setValor(p, value);
        log(admin, "set " + p.getName() + "'s valor to " + plugin.store().valor(p));
    }

    /** Runs the action if the target is still online, then refreshes. */
    private void online(Player admin, UUID id, Consumer<Player> action, Runnable then) {
        Player p = Bukkit.getPlayer(id);
        if (p == null) { admin.sendMessage(Text.msg("<red>That player went offline.")); openPlayers(admin, 0); return; }
        action.accept(p);
        then.run();
    }

    private void log(Player admin, String what) {
        admin.sendMessage(Text.msg("<gray>You " + what + "."));
        plugin.getLogger().info(admin.getName() + " " + what);
    }

    // ------------------------------------------------------------------ item giver

    public void openItems(Player admin, UUID targetId) {
        Player t = Bukkit.getPlayer(targetId);
        if (t == null) { admin.sendMessage(Text.msg("<red>That player went offline.")); openPlayers(admin, 0); return; }
        Menu m = new Menu(3, "<dark_red>Give items <gray>→ " + t.getName());
        int slot = 10;
        for (SpecialItem item : SpecialItem.values()) {
            m.button(slot++, Menu.withLore(item.create(1), "", "<yellow>Left-click: <white>give 1", "<yellow>Shift-click: <white>give 16"),
                    e -> {
                        if (!admin.hasPermission(PERM)) { admin.closeInventory(); return; }
                        online(admin, targetId, p -> {
                            int n = e.isShiftClick() ? 16 : 1;
                            ValorService.giveOrDrop(p, item.create(n));
                            log(admin, "gave " + n + "x " + item.id() + " to " + p.getName());
                        }, () -> { });
                    });
        }
        boolean self = targetId.equals(admin.getUniqueId());
        m.button(22, Menu.icon(Material.ARROW, "<gray>Back"),
                guarded(admin, () -> { if (self) openPlayers(admin, 0); else openPanel(admin, targetId); }));
        m.frame(Material.RED_STAINED_GLASS_PANE, Material.BLACK_STAINED_GLASS_PANE);
        m.open(admin);
    }
}
