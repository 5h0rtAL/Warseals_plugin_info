package dev.warseals.command;

import dev.warseals.Warseals;
import dev.warseals.data.ValorService;
import dev.warseals.lang.Lang;
import dev.warseals.mythic.ClaimBook;
import dev.warseals.mythic.MythicItems;
import dev.warseals.mythic.MythicWeapon;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** /mythical list | reset <weapon|all> | give <player> <weapon> (operators: warseals.admin). */
public final class MythicCommand implements TabExecutor {
    private final Warseals plugin;

    public MythicCommand(Warseals plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        String sub = a.length == 0 ? "list" : a[0].toLowerCase(java.util.Locale.ROOT);
        switch (sub) {
            case "list" -> list(s);
            case "reset" -> {
                if (a.length < 2) { s.sendMessage(Lang.msg("command.usage")); return true; }
                int n;
                if (a[1].equalsIgnoreCase("all")) n = plugin.mythics().book().resetAll();
                else {
                    Optional<MythicWeapon> w = MythicWeapon.parse(a[1]);
                    if (w.isEmpty()) { unknown(s); return true; }
                    n = plugin.mythics().book().reset(w.get().id());
                }
                plugin.mythics().claims().save();
                s.sendMessage(Lang.msg("command.reset", Lang.str("count", String.valueOf(n))));
                Bukkit.getScheduler().runTask(plugin, () -> Bukkit.getOnlinePlayers().forEach(plugin.mythicGuard()::verify));
            }
            case "give" -> {
                if (a.length < 3) { s.sendMessage(Lang.msg("command.usage")); return true; }
                Player t = Bukkit.getPlayerExact(a[1]);
                Optional<MythicWeapon> w = MythicWeapon.parse(a[2]);
                if (t == null) { s.sendMessage(Lang.msg("command.usage")); return true; }
                if (w.isEmpty()) { unknown(s); return true; }
                ClaimBook book = plugin.mythics().book();
                boolean unique = plugin.cfg().mythicsUnique();
                if (!book.canClaim(w.get().id(), t.getUniqueId(), unique)) {
                    String who = unique ? book.claim(w.get().id()).map(ClaimBook.Claim::name).orElse("?") : t.getName();
                    s.sendMessage(Lang.msg("command.already-claimed", Lang.comp("weapon", MythicItems.name(w.get())), Lang.str("player", who)));
                    return true;
                }
                ClaimBook.Claim c = book.record(w.get().id(), t.getUniqueId(), t.getName(), System.currentTimeMillis(), unique);
                plugin.mythics().claims().save();
                ValorService.giveOrDrop(t, plugin.mythics().give(t, w.get(), c));
                s.sendMessage(Lang.msg("command.given", Lang.comp("weapon", MythicItems.name(w.get())), Lang.str("player", t.getName())));
            }
            default -> s.sendMessage(Lang.msg("command.usage"));
        }
        return true;
    }

    private void list(CommandSender s) {
        ClaimBook book = plugin.mythics().book();
        boolean unique = plugin.cfg().mythicsUnique();
        s.sendMessage(Lang.msg("command.list-header", Lang.str("mode", Lang.raw(unique ? "command.list-world" : "command.list-player"))));
        Map<UUID, Map<String, ClaimBook.Claim>> players = book.playerClaims();
        for (MythicWeapon w : MythicWeapon.values()) {
            Optional<ClaimBook.Claim> c = book.claim(w.id());
            if (c.isPresent()) {
                s.sendMessage(Lang.get("command.list-line", Lang.comp("weapon", MythicItems.name(w)),
                        Lang.str("player", c.get().name()), Lang.str("time", MythicItems.date(c.get().time()))));
            } else {
                s.sendMessage(Lang.get("command.list-unclaimed", Lang.comp("weapon", MythicItems.name(w))));
            }
            long n = players.values().stream().filter(m -> m.containsKey(w.id())).count();
            if (n > 0) s.sendMessage(Lang.get("command.list-player-line", Lang.str("count", String.valueOf(n))));
        }
    }

    private void unknown(CommandSender s) {
        s.sendMessage(Lang.msg("command.unknown-weapon",
                Lang.str("weapon", String.join(", ", Arrays.stream(MythicWeapon.values()).map(MythicWeapon::id).toList()))));
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        List<String> weapons = new ArrayList<>(Arrays.stream(MythicWeapon.values()).map(MythicWeapon::id).toList());
        if (a.length == 1) return Completion.filter(a[0], List.of("list", "reset", "give"));
        if (a.length == 2 && a[0].equalsIgnoreCase("reset")) { weapons.add("all"); return Completion.filter(a[1], weapons); }
        if (a.length == 2 && a[0].equalsIgnoreCase("give")) return Completion.filter(a[1], Bukkit.getOnlinePlayers().stream().map(Player::getName).toList());
        if (a.length == 3 && a[0].equalsIgnoreCase("give")) return Completion.filter(a[2], weapons);
        return List.of();
    }
}
