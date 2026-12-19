package dev.warseals.command;

import dev.warseals.Warseals;
import dev.warseals.item.Text;
import dev.warseals.model.SealType;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * /sealed start | stop | status — hands out the seals.
 * Before the start, nobody is given a seal. /sealed start gives everyone online a fresh random seal, and from
 * then on every player joining for the first time gets one too.
 */
public final class SealedCommand implements TabExecutor {
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());
    private final Warseals plugin;

    public SealedCommand(Warseals plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        String sub = a.length == 0 ? "" : a[0].toLowerCase(java.util.Locale.ROOT);
        switch (sub) {
            case "start" -> start(s);
            case "stop" -> {
                if (!plugin.startState().started()) { s.sendMessage(Text.msg("<gray>Seals haven't been started.")); return true; }
                plugin.startState().setStarted(false);
                s.sendMessage(Text.msg("<yellow>Seals stopped. <gray>Players keep the seals they have, but new players won't get one until <white>/sealed start<gray>."));
            }
            case "status" -> status(s);
            default -> s.sendMessage(Text.msg("<gray>/sealed <white>start <gray>| <white>stop <gray>| <white>status"));
        }
        return true;
    }

    private void start(CommandSender s) {
        if (!plugin.cfg().sealsOn()) {
            s.sendMessage(Text.msg("<red>Seals are turned off in config.yml, so there's nothing to hand out."));
            return;
        }
        if (plugin.startState().started()) {
            s.sendMessage(Text.msg("<gray>Seals already started on <white>" + WHEN.format(Instant.ofEpochMilli(plugin.startState().startedAt()))
                    + "<gray>. New players get one when they first join. Use <white>/sealadmin reroll <player><gray> to change one."));
            return;
        }
        plugin.startState().setStarted(true);
        int given = 0;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!p.hasPermission("warseals.use")) continue;
            SealType type = plugin.store().randomType(null);
            plugin.store().startFresh(p, type);
            plugin.abilities().resetCooldowns(p);
            announce(p, type);
            given++;
        }
        Bukkit.broadcast(Text.msg("<gold><bold>The seals have awakened.</bold></gold> <gray>Every warrior now bears a Warseal. Open <white>/seal<gray> to see yours."));
        s.sendMessage(Text.msg("<green>Seals started: " + given + " player" + (given == 1 ? "" : "s")
                + " got a random seal. <gray>Everyone joining for the first time from now on gets one too."));
    }

    /** Title and sound for a player who just received their seal. */
    public static void announce(Player p, SealType type) {
        String c = type.color().asHexString();
        p.showTitle(Title.title(
                Text.mm("<" + c + "><bold>" + type.displayName() + "</bold></" + c + ">"),
                Text.mm("<gray>Your seal has chosen you"),
                Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(3), Duration.ofSeconds(1))));
        p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
    }

    private void status(CommandSender s) {
        if (plugin.startState().started()) {
            s.sendMessage(Text.msg("<green>Seals are started <gray>(since <white>" + WHEN.format(Instant.ofEpochMilli(plugin.startState().startedAt()))
                    + "<gray>). New players get a random seal on their first join."));
        } else {
            s.sendMessage(Text.msg("<yellow>Seals haven't started. <gray>Nobody new gets a seal until you run <white>/sealed start<gray>."));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length == 1) return Completion.filter(args[0], List.of("start", "stop", "status"));
        return List.of();
    }
}
