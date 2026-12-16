package dev.warseals.command;

import dev.warseals.Warseals;
import dev.warseals.keys.KeyAction;
import dev.warseals.item.Text;
import dev.warseals.trim.TrimType;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.List;

/** /trim — your trim page. /trim info prints it in chat; /trim codex lists every trim; /trim keys opens keybinds. */
public final class TrimCommand implements TabExecutor {
    private final Warseals plugin;

    public TrimCommand(Warseals plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) { sender.sendMessage("Players only."); return true; }
        if (!plugin.cfg().trimsOn()) { p.sendMessage(Text.msg("<gray>Trims are turned off on this server.")); return true; }
        if (cmd.getName().equalsIgnoreCase("exchange")) { plugin.exchange().open(p); return true; }
        String sub = args.length == 0 ? "" : args[0].toLowerCase(java.util.Locale.ROOT);
        switch (sub) {
            case "info" -> info(p);
            case "codex" -> plugin.playerMenus().openTrimCodex(p);
            case "keys", "keybinds" -> plugin.playerMenus().openKeybinds(p, () -> openMenu(p));
            case "exchange" -> plugin.exchange().open(p);
            default -> openMenu(p);
        }
        return true;
    }

    private void info(Player p) {
        TrimType t = plugin.trims().trim(p);
        if (t == null) {
            p.sendMessage(Text.msg("<gray>You have no trim. Wear all " + plugin.cfg().trimPiecesNeeded()
                    + " armor pieces with the same trim pattern."));
            return;
        }
        long left = plugin.trims().remainingMillis(p);
        p.sendMessage(Text.msg("<" + t.hex() + "><bold>" + t.displayName() + " trim</bold>"));
        p.sendMessage(Text.mm("  <yellow>Passive: <gray>" + t.passiveText()));
        p.sendMessage(Text.mm("  <green>Perk: <gray>" + t.perkText()));
        p.sendMessage(Text.mm("  <yellow>[" + plugin.keybinds().label(p, KeyAction.TRIM) + "] " + t.abilityName() + ": <gray>" + t.abilityText()
                + " <dark_gray>— " + (left > 0 ? "<red>" + (left + 999) / 1000 + "s" : "<green>ready")));
    }

    public void openMenu(Player p) { plugin.playerMenus().openTrim(p); }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String label, String[] args) {
        if (cmd.getName().equalsIgnoreCase("exchange")) return List.of();
        return args.length == 1 ? Completion.filter(args[0], List.of("info", "codex", "keys", "exchange")) : List.of();
    }
}
