package dev.warseals.gui;

import dev.warseals.Warseals;
import dev.warseals.item.SpecialItem;
import dev.warseals.lang.Lang;
import dev.warseals.keys.Bind;
import dev.warseals.keys.KeyAction;
import dev.warseals.trim.TrimType;
import dev.warseals.item.Text;
import dev.warseals.model.AbilitySlot;
import dev.warseals.model.SealType;
import dev.warseals.model.Tier;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Locale;

/** The /seal menu and its sub-pages: Codex and Recipes. */
public final class PlayerMenus {
    private final Warseals plugin;

    public PlayerMenus(Warseals plugin) { this.plugin = plugin; }

    public void openMain(Player p) {
        SealType type = plugin.store().type(p);
        Tier tier = plugin.store().tier(p);
        int valor = plugin.store().valor(p);
        boolean tarnished = plugin.store().tarnished(p);
        Codex.Entry codex = Codex.of(type);
        Menu m = new Menu(5, "<dark_gray>Your Warseal");

        // Valor
        int max = plugin.cfg().valorRules().max();
        String valorEffect = valor <= 0 ? "<red>Tarnished: no passives or abilities."
                : valor <= 2 ? "<red>Weakened: abilities deal 25% less damage."
                : valor >= 8 ? "<green>Valiant: +10% damage, 10% shorter cooldowns." : "<gray>Steady: no bonus or penalty.";
        m.set(4, Menu.icon(tarnished ? Material.GRAY_DYE : Material.RED_DYE, "<red>❤ Valor: <white>" + valor + "<gray>/" + max,
                valorEffect, "", "<gray>Lose 1 when you die, gain 1 per worthy kill.",
                "<gray>At 0 your seal is Tarnished."));
        m.getInventory().getItem(4).setAmount(Math.max(1, valor));

        // Seal + abilities
        m.set(13, Icons.seal(type, tier, Icons.colored(type, "<bold>" + type.displayName()) + " <gray>" + tier.numeral(),
                "<gray>Rank: <white>" + tier.displayName(),
                tarnished ? "<red>Tarnished" : "<green>Bound to you",
                "", "<gray>Keep it in your <white>offhand</white> to use it."));
        Runnable abilities = () -> {
            m.set(11, abilityIcon(p, type, tier, AbilitySlot.PRIMARY, codex.primary(), true));
            m.set(15, abilityIcon(p, type, tier, AbilitySlot.SECONDARY, codex.secondary(), tier.atLeast(Tier.KNIGHT)));
        };
        abilities.run();
        m.set(20, Menu.icon(Icons.passive(type), "<yellow>Passive", "<gray>" + codex.passive(), "",
                (tier == Tier.CHAMPION ? "<gold>" : "<dark_gray>") + codex.champion(),
                "", "<green>Perk: <gray>" + dev.warseals.perk.PerkText.of(type.id())));

        // Rank path
        m.set(22, Menu.icon(Material.EXPERIENCE_BOTTLE, "<gold>Rank Path",
                mark(tier, Tier.SQUIRE) + " Squire <dark_gray>— passive + " + type.abilityName(AbilitySlot.PRIMARY),
                mark(tier, Tier.KNIGHT) + " Knight <dark_gray>— unlocks " + type.abilityName(AbilitySlot.SECONDARY) + " (Accolade Scroll)",
                mark(tier, Tier.CHAMPION) + " Champion <dark_gray>— stronger everything (Champion's Writ)",
                "", "<gray>Conqueror's Embers drop from slaying", "<gray>foes with " + plugin.cfg().emberMinVictimValor() + "+ Valor."));

        // Battle status
        long mark = plugin.combat().markRemainingMillis(p);
        m.set(24, Menu.icon(mark > 0 ? Material.IRON_SWORD : Material.WOODEN_SWORD,
                mark > 0 ? "<gold>⚑ Battle Marked: " + ((mark + 999) / 1000) + "s" : "<green>Not in battle",
                "<gray>Logging out while Battle Marked", "<gray>counts as a death."));

        // Actions
        if (plugin.cfg().withdrawEnabled()) {
            m.button(29, Menu.icon(Material.PRISMARINE_CRYSTALS, "<aqua>Withdraw Valor",
                    "<gray>Turn Valor into tradeable Valor Tokens.", "",
                    "<yellow>Left-click: <white>withdraw 1", "<yellow>Shift-click: <white>withdraw all but 1"), e -> {
                plugin.valor().withdraw(p, e.isShiftClick() ? plugin.store().valor(p) - 1 : 1);
                openMain(p);
            });
        }
        m.button(31, Menu.icon(Material.BOOK, "<gold>Seal Codex", "<gray>Every seal and what it does."), e -> openCodex(p));
        m.button(33, Menu.icon(Material.CRAFTING_TABLE, "<gold>Recipes", "<gray>How to forge scrolls and writs."), e -> openRecipes(p));
        if (plugin.cfg().trimsOn()) {
            TrimType trim = plugin.trims().trim(p);
            m.button(38, Menu.icon(trim == null ? Material.ARMOR_STAND : trim.icon(), "<aqua>Your Trim",
                    trim == null ? "<gray>No trim yet." : "<" + trim.hex() + ">" + trim.displayName() + " <gray>— " + trim.abilityName(),
                    "<gray>Armor trims give a second set of powers."), e -> openTrim(p));
        }
        m.button(42, Menu.icon(Material.TRIPWIRE_HOOK, "<yellow>Keybinds", "<gray>Choose the key for each ability."),
                e -> openKeybinds(p, () -> openMain(p)));
        m.button(40, Menu.icon(Material.BARRIER, "<red>Close"), e -> p.closeInventory());
        m.frame(Menu.pane(type.color().value()), Material.BLACK_STAINED_GLASS_PANE);
        m.open(p);
        m.live(plugin, p, abilities);
    }

    private ItemStack abilityIcon(Player p, SealType type, Tier tier, AbilitySlot slot, String desc, boolean unlocked) {
        String key = "[" + plugin.keybinds().label(p, KeyAction.of(slot)) + "]";
        if (!unlocked) {
            return Menu.icon(Material.GRAY_DYE, "<dark_gray>" + key + " " + type.abilityName(slot) + " (locked)",
                    "<gray>" + desc, "", "<red>Unlocks at Knight rank.");
        }
        long left = plugin.abilities().remainingMillis(p, slot);
        double cd = plugin.cfg().cooldownSeconds(type, slot, tier);
        return Menu.icon(Icons.ability(type, slot), Icons.colored(type, key + " " + type.abilityName(slot)),
                "<gray>" + desc, "",
                "<gray>Cooldown: <white>" + fmt(cd) + "s",
                left > 0 ? "<red>Ready in " + ((left + 999) / 1000) + "s" : "<green>Ready");
    }

    private static String mark(Tier cur, Tier step) { return cur.atLeast(step) ? "<green>✔<white>" : "<dark_gray>✘<gray>"; }
    private static String fmt(double d) { return d == Math.floor(d) ? String.valueOf((int) d) : String.format(Locale.ROOT, "%.1f", d); }

    // ------------------------------------------------------------------ codex

    public void openCodex(Player p) {
        Menu m = new Menu(3, "<dark_gray>Seal Codex");
        int[] slots = {10, 11, 12, 14, 15, 16};
        SealType[] types = SealType.values();
        for (int i = 0; i < types.length; i++) {
            SealType t = types[i];
            Codex.Entry c = Codex.of(t);
            m.set(slots[i], Icons.seal(t, Tier.CHAMPION, Icons.colored(t, "<bold>" + t.displayName()),
                    "<yellow>Passive: <gray>" + c.passive(),
                    "<green>Perk: <gray>" + dev.warseals.perk.PerkText.of(t.id()),
                    "<yellow>[" + plugin.keybinds().label(p, KeyAction.SEAL_PRIMARY) + "] <gray>" + c.primary(),
                    "<yellow>[" + plugin.keybinds().label(p, KeyAction.SEAL_SECONDARY) + "] <gray>" + c.secondary(),
                    "<gold>" + c.champion(),
                    plugin.cfg().enabled(t) ? "" : "<red>Disabled on this server"));
        }
        m.button(22, Menu.icon(Material.ARROW, "<gray>Back"), e -> openMain(p));
        m.frame(Material.LIGHT_GRAY_STAINED_GLASS_PANE, Material.GRAY_STAINED_GLASS_PANE);
        m.open(p);
    }

    // ------------------------------------------------------------------ trims

    /** Your trim: its ability with a live cooldown, its passives, the codex and your keybinds. */
    public void openTrim(Player p) {
        TrimType t = plugin.trims().trim(p);
        boolean seals = plugin.cfg().sealsOn();
        Menu m = new Menu(5, "<dark_gray>Your Trim");
        String need = "<gray>Wear all " + plugin.cfg().trimPiecesNeeded() + " armor pieces with the same";
        if (t == null) {
            m.set(13, Menu.icon(Material.ARMOR_STAND, "<gray>No trim", need, "<gray>trim pattern, in any material.",
                    "", "<dark_gray>See the Trim Codex for all 18."));
        } else {
            m.set(13, Menu.glow(Menu.icon(t.icon(), "<" + t.hex() + "><bold>" + t.displayName() + " Trim",
                    "<green>Active", "", need, "<gray>trim pattern to keep it."), true));
            Runnable ability = () -> m.set(11, trimAbilityIcon(p, t));
            ability.run();
            List<String> passiveLore = new java.util.ArrayList<>(List.of(wrap(t.passiveText())));
            passiveLore.add("");
            for (String line : wrap("Perk: " + t.perkText())) passiveLore.add(line.replace("<gray>Perk:", "<green>Perk:<gray>"));
            m.set(15, Menu.icon(Material.GLOWSTONE_DUST, "<yellow>Passives", passiveLore.toArray(String[]::new)));
            m.live(plugin, p, ability);
            if (t == TrimType.SHAPER && plugin.cfg().perk("shaper")) {
                m.button(22, Menu.icon(Material.SMITHING_TABLE, "<#E6E6E6>The Exchange", "<gray>Trade items for others of equal value.",
                        "<gray>Also: /exchange", "", "<yellow>Click to open"), e -> plugin.exchange().open(p));
            }
        }
        m.button(29, Menu.icon(Material.BOOK, "<gold>Trim Codex", "<gray>Every trim and what it does."), e -> openTrimCodex(p));
        m.button(31, Menu.icon(Material.TRIPWIRE_HOOK, "<yellow>Keybinds", "<gray>Choose the key for each ability."),
                e -> openKeybinds(p, () -> openTrim(p)));
        m.set(33, Menu.icon(Material.SMITHING_TABLE, "<gold>How trims work", need, "<gray>trim pattern (any material).",
                "<gray>Trims are found in structures and", "<gray>applied at a smithing table."));
        if (seals) m.button(36, Menu.icon(Material.ARROW, "<gray>Back to your seal"), e -> openMain(p));
        m.button(40, Menu.icon(Material.BARRIER, "<red>Close"), e -> p.closeInventory());
        m.frame(t == null ? Material.CYAN_STAINED_GLASS_PANE : Menu.pane(t.rgb()), Material.BLACK_STAINED_GLASS_PANE);
        m.open(p);
    }

    private ItemStack trimAbilityIcon(Player p, TrimType t) {
        long left = plugin.trims().remainingMillis(p);
        List<String> lore = new java.util.ArrayList<>(List.of(wrap(t.abilityText())));
        lore.add("");
        lore.add("<gray>Cooldown: <white>" + fmt(plugin.cfg().trimStat(t, "ability.cooldown")) + "s");
        lore.add(left > 0 ? "<red>Ready in " + ((left + 999) / 1000) + "s" : "<green>Ready");
        return Menu.icon(Material.NETHER_STAR, "<" + t.hex() + ">[" + plugin.keybinds().label(p, KeyAction.TRIM) + "] " + t.abilityName(),
                lore.toArray(new String[0]));
    }

    public void openTrimCodex(Player p) {
        Menu m = new Menu(4, "<dark_gray>Trim Codex");
        TrimType mine = plugin.trims().trim(p);
        String key = plugin.keybinds().label(p, KeyAction.TRIM);
        int slot = 0;
        for (TrimType t : TrimType.values()) {
            boolean own = t == mine;
            List<String> lore = new java.util.ArrayList<>();
            lore.add("<yellow>Passives");
            lore.addAll(List.of(wrap(t.passiveText())));
            for (String line : wrap("Perk: " + t.perkText())) lore.add(line.replace("<gray>Perk:", "<green>Perk:<gray>"));
            lore.add("");
            lore.add("<yellow>[" + key + "] " + t.abilityName() + " <dark_gray>(" + fmt(plugin.cfg().trimStat(t, "ability.cooldown")) + "s)");
            lore.addAll(List.of(wrap(t.abilityText())));
            lore.add("");
            lore.add(plugin.cfg().trimEnabled(t) ? "<dark_gray>Wear a full set with this trim." : "<red>Disabled on this server.");
            m.set(slot++, Menu.glow(Menu.icon(t.icon(), "<" + t.hex() + ">" + t.displayName() + (own ? " <green>(yours)" : ""),
                    lore.toArray(new String[0])), own));
        }
        m.button(31, Menu.icon(Material.ARROW, "<gray>Back"), e -> openTrim(p));
        m.frame(Material.LIGHT_GRAY_STAINED_GLASS_PANE, Material.GRAY_STAINED_GLASS_PANE);
        m.open(p);
    }

    /** Splits a long description into lore lines of about 36 characters. */
    static String[] wrap(String text) {
        List<String> lines = new java.util.ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (line.length() > 0 && line.length() + word.length() > 36) { lines.add("<gray>" + line); line.setLength(0); }
            if (line.length() > 0) line.append(' ');
            line.append(word);
        }
        if (line.length() > 0) lines.add("<gray>" + line);
        return lines.toArray(new String[0]);
    }

    // ------------------------------------------------------------------ keybinds

    /** One button per ability: click for the next key, right-click for the previous. Keys never clash. */
    public void openKeybinds(Player p, Runnable back) {
        Menu m = new Menu(3, "<dark_gray>Keybinds");
        boolean custom = plugin.cfg().keybindsCustom();
        List<KeyAction> actions = plugin.keybinds().actions();
        int[] slots = actions.size() == 3 ? new int[]{11, 13, 15} : actions.size() == 2 ? new int[]{11, 15} : new int[]{13};
        java.util.Map<KeyAction, Bind> now = plugin.keybinds().all(p);
        for (int i = 0; i < actions.size(); i++) {
            KeyAction a = actions.get(i);
            Bind cur = now.get(a);
            List<String> lore = new java.util.ArrayList<>();
            lore.add("<gray>" + abilityName(p, a));
            lore.add("");
            for (Bind b : Bind.values()) {
                KeyAction owner = null;
                for (var en : now.entrySet()) if (en.getValue() == b && actions.contains(en.getKey())) owner = en.getKey();
                lore.add((b == cur ? "<green>▶ " : "<dark_gray>  ") + b.label()
                        + (owner != null && owner != a ? " <dark_gray>(" + owner.label() + ")" : ""));
            }
            lore.add("");
            lore.add("<gray>" + cur.hint());
            lore.add("");
            if (custom) {
                lore.add("<yellow>Left-click: <white>next key");
                lore.add("<yellow>Right-click: <white>previous key");
            } else {
                lore.add("<red>Keybinds are fixed on this server.");
            }
            ItemStack icon = Menu.icon(keyIcon(a), "<gold>" + a.label() + ": <white>" + cur.label(), lore.toArray(new String[0]));
            m.button(slots[i], icon, e -> {
                if (!custom) return;
                Bind next = e.isRightClick() ? cur.previous() : cur.next();
                KeyAction swapped = plugin.keybinds().set(p, a, next);
                p.playSound(p.getLocation(), org.bukkit.Sound.UI_BUTTON_CLICK, 0.6f, 1.4f);
                if (swapped != null && actions.contains(swapped)) {
                    p.sendMessage(Text.msg("<gray>" + a.label() + " is now on <white>" + next.label()
                            + "<gray>; " + swapped.label() + " moved to <white>" + plugin.keybinds().label(p, swapped) + "<gray>."));
                }
                openKeybinds(p, back);
            });
        }
        if (custom) {
            m.button(18, Menu.icon(Material.WATER_BUCKET, "<aqua>Reset to server defaults"), e -> {
                plugin.keybinds().reset(p);
                openKeybinds(p, back);
            });
        }
        m.button(22, Menu.icon(Material.ARROW, "<gray>Back"), e -> back.run());
        m.frame(Material.YELLOW_STAINED_GLASS_PANE, Material.GRAY_STAINED_GLASS_PANE);
        m.open(p);
    }

    private String abilityName(Player p, KeyAction a) {
        if (a == KeyAction.TRIM) {
            TrimType t = plugin.trims().trim(p);
            return t == null ? "Your trim's ability (no trim yet)" : t.displayName() + " trim: " + t.abilityName();
        }
        SealType type = plugin.store().type(p);
        String name = type.displayName() + ": " + type.abilityName(a.slot());
        return a == KeyAction.SEAL_SECONDARY && !plugin.store().tier(p).atLeast(Tier.KNIGHT) ? name + " (Knight rank)" : name;
    }

    private static Material keyIcon(KeyAction a) {
        return switch (a) {
            case SEAL_PRIMARY -> Material.IRON_SWORD;
            case SEAL_SECONDARY -> Material.GOLDEN_SWORD;
            case TRIM -> Material.NETHER_STAR;
        };
    }

    // ------------------------------------------------------------------ recipes

    public void openRecipes(Player p) {
        Menu m = new Menu(5, "<dark_gray>Warseals Recipes");
        String[] ids = {"accolade_scroll", "champions_writ", "pilgrims_writ", "writ_of_absolution", "valor_token", "warheart", "altar"};
        for (int i = 0; i < ids.length; i++) {
            String id = ids[i];
            SpecialItem.parse(id).ifPresent(item -> m.button(10 + java.util.Arrays.asList(ids).indexOf(id),
                    Menu.withLore(item.create(1), "", Lang.raw("recipes.click")), e -> openRecipe(p, id)));
        }
        ItemStack header = new ItemStack(Material.NETHER_STAR);
        header.editMeta(meta -> {
            meta.displayName(Lang.item("recipes.mythic-header"));
            meta.lore(Lang.itemList("recipes.mythic-header-lore"));
        });
        m.set(22, header);
        int[] slots = {28, 29, 30, 32, 33, 34};
        dev.warseals.mythic.MythicWeapon[] weapons = dev.warseals.mythic.MythicWeapon.values();
        for (int i = 0; i < weapons.length && i < slots.length; i++) {
            dev.warseals.mythic.MythicWeapon w = weapons[i];
            m.button(slots[i], mythicIcon(p, w, true), e -> openMythicRecipe(p, w));
        }
        m.button(40, Menu.icon(Material.ARROW, Lang.raw("recipes.back")), e -> openMain(p));
        m.frame(Material.LIGHT_GRAY_STAINED_GLASS_PANE, Material.GRAY_STAINED_GLASS_PANE);
        m.open(p);
    }

    /** A display copy of a Mythical Weapon (no claim data, so it can never pass for the real one). */
    private ItemStack mythicIcon(Player p, dev.warseals.mythic.MythicWeapon w, boolean clickHint) {
        ItemStack icon = new ItemStack(w.base());
        icon.editMeta(meta -> {
            meta.setItemModel(dev.warseals.item.Keys.model(w.id()));
            meta.displayName(dev.warseals.mythic.MythicItems.name(w).decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false));
            meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES, org.bukkit.inventory.ItemFlag.HIDE_ENCHANTS);
            meta.setEnchantmentGlintOverride(true);
            List<net.kyori.adventure.text.Component> lore = new java.util.ArrayList<>();
            lore.add(Lang.item("mythic." + w.id() + ".title"));
            lore.add(net.kyori.adventure.text.Component.empty());
            lore.add(Lang.item("recipes.craft-at-altar"));
            String hex = w.seal().color().asHexString();
            lore.add(Lang.item("recipes.requires", Lang.comp("seal", Lang.itemRaw("<" + hex + ">" + w.seal().displayName()))));
            lore.add(claimLine(p, w));
            if (clickHint) { lore.add(net.kyori.adventure.text.Component.empty()); lore.add(Lang.itemRaw(Lang.raw("recipes.click"))); }
            meta.lore(lore);
        });
        return icon;
    }

    private net.kyori.adventure.text.Component claimLine(Player p, dev.warseals.mythic.MythicWeapon w) {
        if (!plugin.cfg().mythicsEnabled()) return Lang.item("recipes.disabled");
        var book = plugin.mythics().book();
        var claim = plugin.cfg().mythicsUnique() ? book.claim(w.id()) : book.claimBy(p.getUniqueId(), w.id());
        if (claim.isEmpty()) return Lang.item("recipes.unclaimed");
        if (!plugin.cfg().mythicsUnique()) return Lang.item("recipes.claimed-you");
        return Lang.item("recipes.claimed", Lang.str("player", claim.get().name()),
                Lang.str("time", dev.warseals.mythic.MythicItems.date(claim.get().time())));
    }

    /** The 4x4 Altar layout of one Mythical Weapon, laid out like the Altar menu. */
    public void openMythicRecipe(Player p, dev.warseals.mythic.MythicWeapon w) {
        Menu m = new Menu(6, "<dark_gray>Altar Recipe");
        int[] grid = {10, 11, 12, 13, 19, 20, 21, 22, 28, 29, 30, 31, 37, 38, 39, 40};
        var recipe = plugin.mythics().recipes().of(w);
        m.fill(Material.GRAY_STAINED_GLASS_PANE);
        for (int s : grid) m.set(s, null);
        if (recipe.isEmpty()) {
            m.set(25, Menu.icon(Material.BARRIER, Lang.raw("recipes.recipe-disabled")));
        } else {
            List<String> shape = recipe.get().shape();
            for (int row = 0; row < Math.min(4, shape.size()); row++) {
                String line = shape.get(row);
                for (int col = 0; col < Math.min(4, line.length()); col++) {
                    String spec = recipe.get().key().get(line.charAt(col));
                    ItemStack icon = ingredientIcon(spec);
                    if (icon != null) m.set(grid[row * 4 + col], icon);
                }
            }
            m.set(24, Menu.icon(Material.SPECTRAL_ARROW, Lang.raw("recipes.craft-at-altar")));
            m.set(25, mythicIcon(p, w, false));
        }
        m.button(49, Menu.icon(Material.ARROW, Lang.raw("recipes.back")), e -> openRecipes(p));
        m.open(p);
    }

    public void openRecipe(Player p, String id) {
        Menu m = new Menu(5, "<dark_gray>Recipe");
        ConfigurationSection r = plugin.cfg().recipes() == null ? null : plugin.cfg().recipes().getConfigurationSection(id);
        int[] grid = {10, 11, 12, 19, 20, 21, 28, 29, 30};
        if (r == null || !r.getBoolean("enabled", true)) {
            m.set(22, Menu.icon(Material.BARRIER, Lang.raw("recipes.recipe-disabled")));
        } else {
            List<String> shape = r.getStringList("shape");
            ConfigurationSection ing = r.getConfigurationSection("ingredients");
            for (int row = 0; row < Math.min(3, shape.size()); row++) {
                String line = shape.get(row);
                for (int col = 0; col < Math.min(3, line.length()); col++) {
                    char ch = line.charAt(col);
                    if (ch == ' ' || ing == null) continue;
                    ItemStack icon = ingredientIcon(ing.getString(String.valueOf(ch)));
                    if (icon != null) m.set(grid[row * 3 + col], icon);
                }
            }
            m.set(23, Menu.icon(Material.SPECTRAL_ARROW, "<gray>Craft in a crafting table"));
            SpecialItem.parse(id).ifPresent(item -> m.set(25, item.create(1)));
        }
        m.button(40, Menu.icon(Material.ARROW, Lang.raw("recipes.back")), e -> openRecipes(p));
        m.fill(Material.GRAY_STAINED_GLASS_PANE);
        for (int s : grid) if (m.getInventory().getItem(s) != null && m.getInventory().getItem(s).getType() == Material.GRAY_STAINED_GLASS_PANE) m.set(s, null);
        m.open(p);
    }

    static ItemStack ingredientIcon(String spec) {
        if (spec == null) return null;
        if (spec.toLowerCase(Locale.ROOT).startsWith("warseals:")) {
            return SpecialItem.parse(spec.substring("warseals:".length())).map(s -> s.create(1)).orElse(null);
        }
        Material m = Material.matchMaterial(spec);
        return m == null || !m.isItem() ? null : new ItemStack(m);
    }

    public static void notAllowed(Player p) { p.sendMessage(Text.msg("<red>You don't have permission.")); }
}
