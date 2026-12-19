package wtest;

import dev.warseals.Warseals;
import dev.warseals.command.GiveCommand;
import dev.warseals.item.SpecialItem;
import dev.warseals.mythic.MythicItems;
import dev.warseals.secret.SecretBlade;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

/** Throwaway test harness for the Warseals PR: run "wtest" from the console. */
public final class WTest extends JavaPlugin {
    private int pass, fail;

    private void check(String what, boolean ok, Object detail) {
        if (ok) pass++; else fail++;
        getLogger().info((ok ? "PASS " : "FAIL ") + what + " -> " + detail);
    }

    private static String id(ItemStack it) {
        return it.getItemMeta().getPersistentDataContainer().get(new NamespacedKey("warseals", "id"), PersistentDataType.STRING);
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String l, String[] a) {
        Warseals ws = (Warseals) Bukkit.getPluginManager().getPlugin("Warseals");

        Command give = Bukkit.getCommandMap().getCommand("give");
        check("/give is the Warseals command", give instanceof PluginCommand pc && pc.getPlugin() == ws, give);
        Command vanilla = Bukkit.getCommandMap().getCommand("minecraft:give");
        check("minecraft:give still exists", vanilla != null && !(vanilla instanceof PluginCommand), vanilla);

        var grave = GiveCommand.make(ws, "warseals:gravebreaker", null, 2);
        check("warseals:gravebreaker makes 2 Gravebreakers", grave.isPresent() && grave.get().size() == 2 && grave.get().stream().allMatch(SecretBlade::is), grave.map(List::size));
        var token = GiveCommand.make(ws, "warseals:valor_token", null, 16);
        check("warseals:valor_token 16 makes a stack of 16", token.isPresent() && token.get().size() == 1 && token.get().get(0).getAmount() == 16
                && SpecialItem.of(token.get().get(0)).orElse(null) == SpecialItem.VALOR_TOKEN, token.map(x -> x.get(0).getAmount()));
        var ember = GiveCommand.make(ws, "WARSEALS:Emberfall", null, 1);
        check("warseals:emberfall makes a working Emberfall", ember.isPresent() && MythicItems.isMythic(ember.get().get(0)), ember.isPresent());
        check("unknown id is refused", GiveCommand.make(ws, "warseals:nope", null, 1).isEmpty(), "");
        check("diamond is not a Warseals id", GiveCommand.make(ws, "diamond", null, 1).isEmpty(), "");

        check("item data id: gravebreaker", "gravebreaker".equals(id(SecretBlade.create())), id(SecretBlade.create()));
        check("item data id: valor_token", "valor_token".equals(id(SpecialItem.VALOR_TOKEN.create(1))), "");
        check("item data id: emberfall", "emberfall".equals(id(ember.get().get(0))), id(ember.get().get(0)));
        int made = 0;
        for (String i : GiveCommand.ids()) {
            if (i.contains("_squire") || i.contains("_knight") || i.contains("_champion") || i.contains("_tarnished")) {
                if (SpecialItem.parse(i).isEmpty()) continue; // seals need a real player as owner
            }
            if (GiveCommand.make(ws, "warseals:" + i, null, 1).isPresent()) made++;
        }
        check("every non-seal id makes an item", made == 15, made + " of 15");

        List<String> tab = give.tabComplete(Bukkit.getConsoleSender(), "give", new String[]{"@s", "warseals:"});
        check("tab-complete lists warseals ids", tab.contains("warseals:gravebreaker") && tab.contains("warseals:pyrebrand_champion") && tab.contains("warseals:valor_token"), tab.size() + " " + tab);
        List<String> tab2 = give.tabComplete(Bukkit.getConsoleSender(), "give", new String[]{"@s", "netherite_sw"});
        check("tab-complete still offers vanilla items", tab2.contains("netherite_sword"), tab2);

        getLogger().info("RESULT: " + pass + " passed, " + fail + " failed");
        return true;
    }
}
