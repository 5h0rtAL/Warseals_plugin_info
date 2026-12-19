package dev.warseals.command;

import dev.warseals.Warseals;
import dev.warseals.data.ValorService;
import dev.warseals.item.SealItems;
import dev.warseals.item.SpecialItem;
import dev.warseals.item.Text;
import dev.warseals.model.SealType;
import dev.warseals.model.Tier;
import dev.warseals.mythic.MythicWeapon;
import dev.warseals.secret.SecretBlade;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * /give, extended with the Warseals item IDs: {@code /give @s warseals:gravebreaker}. Minecraft can't learn new item
 * IDs from a plugin, so this command stands in front of the vanilla one: a warseals:... item is made here, anything
 * else is passed straight on to minecraft:give unchanged. The IDs are the ones each item shows in its tooltip.
 */
public final class GiveCommand implements TabExecutor {
    public static final String NS = "warseals:";
    private final Warseals plugin;
    private List<String> vanillaIds;

    public GiveCommand(Warseals plugin) { this.plugin = plugin; }

    // ------------------------------------------------------------------ the IDs

    /** Every Warseals item ID without "warseals:": specials, each seal at each rank plus tarnished, the mythic weapons, the Gravebreaker. */
    public static List<String> ids() {
        List<String> ids = new ArrayList<>();
        for (SpecialItem item : SpecialItem.values()) ids.add(item.id());
        for (SealType type : SealType.values()) {
            for (Tier tier : Tier.values()) ids.add(type.id() + "_" + tier.id());
            ids.add(type.id() + "_tarnished");
        }
        for (MythicWeapon w : MythicWeapon.values()) ids.add(w.id());
        ids.add(SecretBlade.ID);
        return ids;
    }

    /**
     * n copies of the item with this ID ("warseals:" optional), made for the given player (seals are bound to their
     * owner). Empty when the ID isn't a Warseals item. Mythical Weapons are admin spares: they don't use up the
     * one-per-world Altar claim.
     */
    public static Optional<List<ItemStack>> make(Warseals plugin, String rawId, Player owner, int n) {
        String id = rawId.toLowerCase(Locale.ROOT);
        if (id.startsWith(NS)) id = id.substring(NS.length());
        int count = Math.max(1, Math.min(n, 64));
        List<ItemStack> out = new ArrayList<>();
        Optional<SpecialItem> special = SpecialItem.parse(id);
        if (special.isPresent()) { out.add(special.get().create(count)); return Optional.of(out); }
        if (id.equals(SecretBlade.ID)) {
            for (int i = 0; i < count; i++) out.add(SecretBlade.create());
            return Optional.of(out);
        }
        Optional<MythicWeapon> weapon = MythicWeapon.parse(id);
        if (weapon.isPresent()) {
            for (int i = 0; i < count; i++) out.add(plugin.mythics().spare(weapon.get()));
            return Optional.of(out);
        }
        int cut = id.lastIndexOf('_');
        if (cut <= 0) return Optional.empty();
        Optional<SealType> type = SealType.parse(id.substring(0, cut));
        String rank = id.substring(cut + 1);
        boolean tarnished = rank.equals("tarnished");
        Optional<Tier> tier = tarnished ? Tier.parse("squire") : Tier.parse(rank);
        if (type.isEmpty() || tier.isEmpty()) return Optional.empty();
        for (int i = 0; i < count; i++) out.add(SealItems.create(type.get(), tier.get(), owner.getUniqueId(), tarnished));
        return Optional.of(out);
    }

    // ------------------------------------------------------------------ /give

    private boolean on() { return plugin.cfg().raw().getBoolean("give-command", true); }

    private void vanilla(CommandSender s, String[] a) {
        Bukkit.dispatchCommand(s, "minecraft:give" + (a.length == 0 ? "" : " " + String.join(" ", a)));
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (!on() || a.length < 2 || !a[1].toLowerCase(Locale.ROOT).startsWith(NS)) { vanilla(s, a); return true; }
        if (!s.hasPermission("minecraft.command.give") && !s.hasPermission("warseals.admin")) {
            s.sendMessage(Text.msg("<red>You don't have permission."));
            return true;
        }
        int n = 1;
        if (a.length > 2) {
            try { n = Integer.parseInt(a[2]); } catch (NumberFormatException e) { n = -1; }
            if (n < 1) { s.sendMessage(Text.msg("<red>The amount must be a whole number from 1 to 64.")); return true; }
        }
        List<Player> targets = new ArrayList<>();
        try {
            for (Entity e : Bukkit.selectEntities(s, a[0])) if (e instanceof Player p) targets.add(p);
        } catch (IllegalArgumentException e) {
            s.sendMessage(Text.msg("<red>Unknown player or selector: " + a[0]));
            return true;
        }
        if (targets.isEmpty()) { s.sendMessage(Text.msg("<red>No player was found.")); return true; }
        String id = a[1].toLowerCase(Locale.ROOT);
        for (Player t : targets) {
            Optional<List<ItemStack>> items = make(plugin, id, t, n);
            if (items.isEmpty()) {
                s.sendMessage(Text.msg("<red>Unknown item " + a[1] + ". Tab-complete \"warseals:\" for the list."));
                return true;
            }
            for (ItemStack it : items.get()) ValorService.giveOrDrop(t, it);
        }
        int given = Math.min(n, 64);
        String who = targets.size() == 1 ? targets.get(0).getName() : targets.size() + " players";
        s.sendMessage(Text.msg("<gray>Gave " + given + " [" + id + "] to " + who + "."));
        plugin.getLogger().info(s.getName() + " gave " + given + "x " + id + " to " + who);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        if (!s.hasPermission("minecraft.command.give") && !s.hasPermission("warseals.admin")) return List.of();
        if (a.length == 1) {
            List<String> opts = new ArrayList<>(List.of("@a", "@p", "@r", "@s"));
            Bukkit.getOnlinePlayers().forEach(p -> opts.add(p.getName()));
            return Completion.filter(a[0], opts);
        }
        if (a.length == 2) {
            List<String> opts = new ArrayList<>();
            if (on()) for (String id : ids()) opts.add(NS + id);
            String p = a[1].toLowerCase(Locale.ROOT);
            // Warseals IDs first; the vanilla list is long, so it only shows once something is typed
            if (!p.isEmpty() && !NS.startsWith(p) && !p.startsWith(NS)) opts.addAll(vanillaIds());
            return Completion.filter(a[1], opts);
        }
        if (a.length == 3) return Completion.filter(a[2], List.of("1", "16", "64"));
        return List.of();
    }

    private List<String> vanillaIds() {
        if (vanillaIds == null) {
            List<String> out = new ArrayList<>();
            Arrays.stream(Material.values()).filter(m -> m.isItem() && !m.isLegacy() && !m.isAir())
                    .forEach(m -> { out.add(m.getKey().getKey()); out.add(m.getKey().toString()); });
            vanillaIds = out;
        }
        return vanillaIds;
    }
}
