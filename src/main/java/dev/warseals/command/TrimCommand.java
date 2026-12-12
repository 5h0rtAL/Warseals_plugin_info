package dev.warseals.command;

import dev.warseals.Warseals;
import dev.warseals.gui.Menu;
import dev.warseals.item.Text;
import dev.warseals.trim.TrimType;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** /trim — your trim and what every trim does. /trim info prints it in chat. */
public final class TrimCommand implements TabExecutor {
    private final Warseals plugin;

    public TrimCommand(Warseals plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) { sender.sendMessage("Players only."); return true; }
        if (!plugin.cfg().trimsOn()) { p.sendMessage(Text.msg("<gray>Trims are turned off on this server.")); return true; }
        if (args.length > 0 && args[0].equalsIgnoreCase("info")) { info(p); return true; }
        openMenu(p);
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
        p.sendMessage(Text.mm("  <yellow>[" + plugin.trims().keyName() + "] " + t.abilityName() + ": <gray>" + t.abilityText()
                + " <dark_gray>— " + (left > 0 ? "<red>" + (left + 999) / 1000 + "s" : "<green>ready")));
    }

    public void openMenu(Player p) {
        Menu m = new Menu(4, "<dark_gray>Trims");
        TrimType mine = plugin.trims().trim(p);
        int slot = 0;
        for (TrimType t : TrimType.values()) {
            boolean own = t == mine;
            boolean on = plugin.cfg().trimEnabled(t);
            ItemStack icon = Menu.icon(t.icon(), "<" + t.hex() + ">" + t.displayName() + (own ? " <green>(yours)" : ""),
                    "<yellow>Passive", "<gray>" + t.passiveText(), "",
                    "<yellow>" + t.abilityName() + " <dark_gray>[" + plugin.trims().keyName() + "]", "<gray>" + t.abilityText(),
                    "", on ? "<dark_gray>Wear a full set with this trim." : "<red>Disabled on this server.");
            m.set(slot++, Menu.glow(icon, own));
        }
        String howTo = "<gray>Wear all " + plugin.cfg().trimPiecesNeeded() + " armor pieces with the same trim pattern (any material).";
        m.set(31, Menu.icon(Material.SMITHING_TABLE, "<gold>How trims work", howTo,
                "<gray>Use your trim's ability with <white>" + plugin.trims().keyName() + "</white>."));
        m.button(35, Menu.icon(Material.BARRIER, "<red>Close"), e -> p.closeInventory());
        m.open(p);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String label, String[] args) {
        return args.length == 1 ? Completion.filter(args[0], List.of("info")) : List.of();
    }
}
