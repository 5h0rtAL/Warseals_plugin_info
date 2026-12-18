package dev.warseals.command;

import dev.warseals.Warseals;
import dev.warseals.data.ValorService;
import dev.warseals.item.Text;
import dev.warseals.secret.SecretBlade;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.List;

/** /sexytime — gives the admin the Gravebreaker. Players only; permission is checked in plugin.yml. */
public final class SexyTimeCommand implements TabExecutor {
    private final Warseals plugin;

    public SexyTimeCommand(Warseals plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (!(s instanceof Player p)) {
            s.sendMessage("Players only.");
            return true;
        }
        ValorService.giveOrDrop(p, SecretBlade.create());
        p.sendMessage(Text.msg("<gold>The Gravebreaker is yours."));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        return List.of();
    }
}
