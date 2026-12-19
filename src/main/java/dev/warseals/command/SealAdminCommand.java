package dev.warseals.command;

import dev.warseals.Warseals;
import dev.warseals.data.ValorService;
import dev.warseals.item.SealItems;
import dev.warseals.item.SpecialItem;
import dev.warseals.item.Text;
import dev.warseals.model.SealType;
import dev.warseals.model.Tier;
import dev.warseals.mythic.MythicWeapon;
import org.bukkit.inventory.ItemStack;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * /sealadmin — no arguments opens the admin menu (players only). Subcommands work from console too:
 * give, settier, setvalor, reroll, resetcd, item, reload.
 */
public final class SealAdminCommand implements TabExecutor {
    private static final List<String> SUBS = List.of("give", "settier", "setvalor", "reroll", "resetcd", "item", "trim", "recipes", "tags", "reload");
    private final Warseals plugin;

    public SealAdminCommand(Warseals plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (a.length == 0) {
            if (s instanceof Player p) plugin.adminMenus().openPlayers(p, 0);
            else usage(s);
            return true;
        }
        String sub = a[0].toLowerCase();
        if (sub.equals("reload")) {
            plugin.reload();
            s.sendMessage(Text.msg("<green>Config reloaded."));
            return true;
        }
        if (sub.equals("recipes")) {
            if (s instanceof Player p) plugin.recipeEditor().openList(p);
            else s.sendMessage(Text.msg("<red>The recipe editor is a menu: open it in game, or edit recipes: in config.yml."));
            return true;
        }
        if (sub.equals("tags")) {
            s.sendMessage(Text.msg("<gray>Warseals entity tags (items on the ground, thrown Skyrends and players):"));
            for (String tag : dev.warseals.tag.EntityTags.allTagNames()) s.sendMessage(Text.mm("<white> " + tag.replace("<", "\\<")));
            s.sendMessage(Text.mm("<gray> Held items give players warseals.holding.<item tag>, e.g. warseals.holding.gravebreaker".replace("<item tag>", "\\<item tag>")));
            return true;
        }
        if (!SUBS.contains(sub) || a.length < 2) { usage(s); return true; }
        Player t = Bukkit.getPlayerExact(a[1]);
        if (t == null) { s.sendMessage(Text.msg("<red>Player not online: " + a[1])); return true; }

        switch (sub) {
            case "give" -> {
                Optional<SealType> type = a.length > 2 ? SealType.parse(a[2]) : Optional.empty();
                if (type.isEmpty()) { s.sendMessage(Text.msg("<red>Usage: /sealadmin give <player> <seal> [tier]")); return true; }
                plugin.store().setType(t, type.get());
                if (a.length > 3) {
                    Optional<Tier> tier = Tier.parse(a[3]);
                    if (tier.isEmpty()) { s.sendMessage(Text.msg("<red>Unknown tier " + a[3])); return true; }
                    plugin.store().setTier(t, tier.get());
                }
                plugin.abilities().resetCooldowns(t);
                done(s, t.getName() + " now bears the " + type.get().displayName() + " (" + plugin.store().tier(t).displayName() + ")");
            }
            case "settier" -> {
                Optional<Tier> tier = a.length > 2 ? Tier.parse(a[2]) : Optional.empty();
                if (tier.isEmpty()) { s.sendMessage(Text.msg("<red>Usage: /sealadmin settier <player> <squire|knight|champion>")); return true; }
                plugin.store().setTier(t, tier.get());
                done(s, t.getName() + " is now " + tier.get().displayName());
            }
            case "setvalor" -> {
                Integer v = a.length > 2 ? parseInt(a[2]) : null;
                if (v == null) { s.sendMessage(Text.msg("<red>Usage: /sealadmin setvalor <player> <amount>")); return true; }
                plugin.store().setValor(t, v);
                done(s, t.getName() + "'s Valor is now " + plugin.store().valor(t));
            }
            case "reroll" -> {
                SealType next = plugin.store().randomType(plugin.store().type(t));
                plugin.store().setType(t, next);
                plugin.abilities().resetCooldowns(t);
                done(s, t.getName() + " rerolled to " + next.displayName());
            }
            case "resetcd" -> {
                plugin.abilities().resetCooldowns(t);
                plugin.trims().resetCooldowns(t);
                done(s, "Reset " + t.getName() + "'s cooldowns");
            }
            case "item" -> {
                String id = a.length > 2 ? a[2].toLowerCase(java.util.Locale.ROOT) : "";
                Integer n = a.length > 3 ? parseInt(a[3]) : Integer.valueOf(1);
                if (id.isEmpty() || n == null || n < 1) { s.sendMessage(Text.msg("<red>Usage: /sealadmin item <player> <item> [amount]")); return true; }
                Optional<SpecialItem> special = SpecialItem.parse(id);
                if (special.isPresent()) {
                    ValorService.giveOrDrop(t, special.get().create(Math.min(n, 64)));
                    done(s, "Gave " + Math.min(n, 64) + "x " + special.get().id() + " to " + t.getName());
                    return true;
                }
                Optional<ItemStack[]> seal = sealItem(t, id, Math.min(n, 64));
                if (seal.isPresent()) {
                    for (ItemStack st : seal.get()) ValorService.giveOrDrop(t, st);
                    done(s, "Gave " + seal.get().length + "x " + id + " to " + t.getName());
                    return true;
                }
                Optional<MythicWeapon> weapon = MythicWeapon.parse(id);
                if (weapon.isPresent()) {
                    // Spares: any number can exist. Only crafting at the Altar is limited to one per weapon.
                    for (int i = 0; i < Math.min(n, 64); i++) ValorService.giveOrDrop(t, plugin.mythics().spare(weapon.get()));
                    done(s, "Gave " + Math.min(n, 64) + "x " + weapon.get().id() + " to " + t.getName());
                    return true;
                }
                s.sendMessage(Text.msg("<red>Unknown item " + id + ". Tab-complete for the list."));
            }
            case "trim" -> {
                if (a.length < 3) { s.sendMessage(Text.msg("<red>Usage: /sealadmin trim <player> <trim|none>")); return true; }
                if (a[2].equalsIgnoreCase("none")) {
                    dev.warseals.trim.TrimKit.strip(t);
                    plugin.trims().recompute(t);
                    done(s, "Removed the trims from " + t.getName() + "'s armor");
                    return true;
                }
                Optional<dev.warseals.trim.TrimType> trim = dev.warseals.trim.TrimType.parse(a[2]);
                if (trim.isEmpty()) { s.sendMessage(Text.msg("<red>Unknown trim " + a[2])); return true; }
                dev.warseals.trim.TrimKit.equip(t, trim.get());
                plugin.trims().recompute(t);
                plugin.trims().resetCooldowns(t);
                done(s, t.getName() + " now wears a full " + trim.get().displayName() + " trim set");
            }
            default -> usage(s);
        }
        return true;
    }

    private void done(CommandSender s, String msg) {
        s.sendMessage(Text.msg("<green>" + msg + "."));
        plugin.getLogger().info(s.getName() + ": " + msg);
    }

    /** Every item /sealadmin item can give: specials, each seal at each rank plus tarnished, and the mythic weapons. */
    static List<String> itemIds() {
        List<String> ids = new ArrayList<>();
        for (SpecialItem item : SpecialItem.values()) ids.add(item.id());
        for (SealType type : SealType.values()) {
            for (Tier tier : Tier.values()) ids.add(type.id() + "_" + tier.id());
            ids.add(type.id() + "_tarnished");
        }
        for (MythicWeapon w : MythicWeapon.values()) ids.add(w.id());
        return ids;
    }

    /** A seal rank item such as pyrebrand_champion or tempest_tarnished, n copies, or empty if id isn't one. */
    private static Optional<ItemStack[]> sealItem(Player t, String id, int n) {
        int cut = id.lastIndexOf('_');
        if (cut <= 0) return Optional.empty();
        Optional<SealType> type = SealType.parse(id.substring(0, cut));
        String rank = id.substring(cut + 1);
        boolean tarnished = rank.equals("tarnished");
        Optional<Tier> tier = tarnished ? Tier.parse("squire") : Tier.parse(rank);
        if (type.isEmpty() || tier.isEmpty()) return Optional.empty();
        ItemStack[] out = new ItemStack[n];
        for (int i = 0; i < n; i++) out[i] = SealItems.create(type.get(), tier.get(), t.getUniqueId(), tarnished);
        return Optional.of(out);
    }

    private static Integer parseInt(String v) {
        try { return Integer.parseInt(v); } catch (NumberFormatException e) { return null; }
    }

    private static void usage(CommandSender s) {
        s.sendMessage(Text.msg("<gray>/sealadmin <white>(opens menu)"));
        s.sendMessage(Text.mm("<gray>  give <player> <seal> [tier] | settier <player> <tier> | setvalor <player> <n>"));
        s.sendMessage(Text.mm("<gray>  reroll <player> | resetcd <player> | item <player> <item> [n] | reload"));
        s.sendMessage(Text.mm("<gray>  trim <player> <trim|none> <dark_gray>(equips a full trimmed armor set)"));
        s.sendMessage(Text.mm("<gray>  recipes <dark_gray>(recipe editor) <gray>| tags <dark_gray>(lists the entity tags)"));
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        if (a.length == 1) return Completion.filter(a[0], SUBS);
        if (a.length == 2 && !List.of("reload", "recipes", "tags").contains(a[0].toLowerCase())) {
            return Completion.filter(a[1], Bukkit.getOnlinePlayers().stream().map(Player::getName).toList());
        }
        String sub = a[0].toLowerCase();
        if (a.length == 3) {
            if (sub.equals("give")) return Completion.filter(a[2], Arrays.stream(SealType.values()).map(SealType::id).toList());
            if (sub.equals("settier")) return Completion.filter(a[2], Arrays.stream(Tier.values()).map(Tier::id).toList());
            if (sub.equals("item")) return Completion.filter(a[2], itemIds());
            if (sub.equals("trim")) {
                List<String> ids = new java.util.ArrayList<>(Arrays.stream(dev.warseals.trim.TrimType.values()).map(dev.warseals.trim.TrimType::id).toList());
                ids.add("none");
                return Completion.filter(a[2], ids);
            }
        }
        if (a.length == 4 && sub.equals("give")) return Completion.filter(a[3], Arrays.stream(Tier.values()).map(Tier::id).toList());
        return List.of();
    }
}
