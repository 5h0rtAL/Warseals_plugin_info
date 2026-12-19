package dev.warseals.command;

import dev.warseals.Warseals;
import dev.warseals.item.Text;
import dev.warseals.model.AbilitySlot;
import dev.warseals.model.SealType;
import dev.warseals.model.Tier;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.List;

/** /seal [info|withdraw [n]|codex|recipes|trims|keys] — no arguments opens the menu. */
public final class SealCommand implements TabExecutor {
    private final Warseals plugin;

    public SealCommand(Warseals plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) { sender.sendMessage("Players only. Admins: use /sealadmin."); return true; }
        if (!plugin.cfg().sealsOn()) {
            // Trims-only server: /seal is the same menu, opened on the trim page.
            if (args.length > 0 && args[0].toLowerCase(java.util.Locale.ROOT).startsWith("key")) plugin.playerMenus().openKeybinds(p, () -> plugin.playerMenus().openTrim(p));
            else plugin.playerMenus().openTrim(p);
            return true;
        }
        String sub = args.length == 0 ? "menu" : args[0].toLowerCase();
        if (!plugin.store().hasSeal(p) && !sub.equals("codex") && !sub.equals("recipes") && !sub.startsWith("key") && !sub.startsWith("trim")) {
            p.sendMessage(Text.msg("<gray>The seals haven't been handed out yet. <white>/seal codex<gray> shows what each one does."));
            return true;
        }
        switch (sub) {
            case "menu" -> plugin.playerMenus().openMain(p);
            case "codex" -> plugin.playerMenus().openCodex(p);
            case "recipes" -> plugin.playerMenus().openRecipes(p);
            case "trim", "trims" -> {
                if (plugin.cfg().trimsOn()) plugin.playerMenus().openTrim(p);
                else p.sendMessage(Text.msg("<gray>Trims are turned off on this server."));
            }
            case "keys", "keybinds" -> plugin.playerMenus().openKeybinds(p, () -> plugin.playerMenus().openMain(p));
            case "info" -> info(p);
            case "withdraw" -> {
                int n = 1;
                if (args.length > 1) {
                    try { n = Integer.parseInt(args[1]); } catch (NumberFormatException e) {
                        p.sendMessage(Text.msg("<red>Usage: /seal withdraw [amount]"));
                        return true;
                    }
                }
                plugin.valor().withdraw(p, n);
            }
            default -> p.sendMessage(Text.msg("<gray>/seal <white>[info | withdraw [n] | codex | recipes | trims | keys]"));
        }
        return true;
    }

    private void info(Player p) {
        SealType type = plugin.store().type(p);
        Tier tier = plugin.store().tier(p);
        String c = type.color().asHexString();
        p.sendMessage(Text.msg("<" + c + "><bold>" + type.displayName() + "</bold></" + c + "> <gray>— " + tier.displayName() + " rank"));
        p.sendMessage(Text.mm("  <red>❤ Valor: <white>" + plugin.store().valor(p) + "<gray>/" + plugin.cfg().valorRules().max()
                + (plugin.store().tarnished(p) ? " <dark_gray>(Tarnished)" : "")));
        for (AbilitySlot slot : AbilitySlot.values()) {
            long left = plugin.abilities().remainingMillis(p, slot);
            boolean locked = slot == AbilitySlot.SECONDARY && !tier.atLeast(Tier.KNIGHT);
            p.sendMessage(Text.mm("  <gray>" + "[" + plugin.keybinds().label(p, dev.warseals.keys.KeyAction.of(slot)) + "] " + "<white>" + type.abilityName(slot) + " <gray>— "
                    + (locked ? "<dark_gray>locked" : left > 0 ? "<red>" + (left + 999) / 1000 + "s" : "<green>ready")));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length == 1) return Completion.filter(args[0], List.of("info", "withdraw", "codex", "recipes", "trims", "keys"));
        return List.of();
    }
}
