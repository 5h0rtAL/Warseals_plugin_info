package dev.warseals.data;

import dev.warseals.Warseals;
import dev.warseals.item.SpecialItem;
import dev.warseals.item.Text;
import dev.warseals.model.SealType;
import dev.warseals.model.Tier;
import dev.warseals.rules.KillLedger;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.net.InetSocketAddress;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Valor changes from deaths, kills, tokens and writs. */
public final class ValorService {
    private final Warseals plugin;
    private final KillLedger ledger;

    public ValorService(Warseals plugin) {
        this.plugin = plugin;
        this.ledger = new KillLedger(plugin.cfg().repeatKillWindowMillis());
    }

    private PlayerStore store() { return plugin.store(); }

    /** Called from PlayerDeathEvent. */
    public void onDeath(Player victim) {
        int before = store().valor(victim);
        store().setValor(victim, plugin.cfg().valorRules().afterDeath(before));
        int after = store().valor(victim);
        if (after < before) victim.sendMessage(Text.msg("<red>You lost 1 Valor. <gray>(" + after + " left)"));
        if (after == 0 && before > 0) {
            Bukkit.broadcast(Text.msg("<gray>" + victim.getName() + "'s seal has been <dark_gray>Tarnished</dark_gray>."));
        }

        Player killer = victim.getKiller();
        if (killer == null) {
            Optional<UUID> last = plugin.combat().lastAttacker(victim);
            if (last.isPresent()) killer = Bukkit.getPlayer(last.get());
        }
        if (killer == null || killer.equals(victim)) return;
        long now = System.currentTimeMillis();
        if (!ledger.rewardable(killer.getUniqueId(), victim.getUniqueId(), now)) {
            killer.sendMessage(Text.msg("<gray>No Valor: you slew " + victim.getName() + " too recently."));
            return;
        }
        if (plugin.cfg().sameIpBlock() && sameIp(killer, victim)) {
            killer.sendMessage(Text.msg("<gray>No Valor: kills between players on the same connection don't count."));
            return;
        }
        ledger.record(killer.getUniqueId(), victim.getUniqueId(), now);
        int kBefore = store().valor(killer);
        store().setValor(killer, plugin.cfg().valorRules().afterKill(kBefore));
        if (store().valor(killer) > kBefore) {
            killer.sendMessage(Text.msg("<green>+1 Valor <gray>for slaying " + victim.getName() + ". (" + store().valor(killer) + ")"));
        }
        if (before >= plugin.cfg().emberMinVictimValor()) {
            giveOrDrop(killer, SpecialItem.CONQUERORS_EMBER.create(1));
            killer.sendMessage(Text.msg("<red>You claimed a Conqueror's Ember."));
            killer.playSound(killer.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.7f, 1.2f);
        }
    }

    private static boolean sameIp(Player a, Player b) {
        InetSocketAddress x = a.getAddress(), y = b.getAddress();
        return x != null && y != null && x.getAddress() != null && x.getAddress().equals(y.getAddress());
    }

    /** /seal withdraw: converts valor into Valor Tokens, never below 1. Returns how many were withdrawn. */
    public int withdraw(Player p, int amount) {
        if (!plugin.cfg().withdrawEnabled()) { p.sendMessage(Text.msg("<red>Withdrawing Valor is disabled.")); return 0; }
        int valor = store().valor(p);
        int n = Math.min(Math.max(1, amount), valor - 1);
        if (n <= 0) { p.sendMessage(Text.msg("<red>You need more than 1 Valor to withdraw.")); return 0; }
        store().setValor(p, valor - n);
        giveOrDrop(p, SpecialItem.VALOR_TOKEN.create(n));
        p.sendMessage(Text.msg("<aqua>Withdrew " + n + " Valor. <gray>(" + store().valor(p) + " left)"));
        return n;
    }

    /** Right-click use of a special item. Returns true if one should be consumed. */
    public boolean use(Player p, SpecialItem item) {
        PlayerStore s = store();
        switch (item) {
            case VALOR_TOKEN -> {
                if (s.tarnished(p)) { p.sendMessage(Text.msg("<red>A Tarnished seal can only be restored by a Writ of Absolution.")); return false; }
                if (s.valor(p) >= plugin.cfg().valorRules().max()) { p.sendMessage(Text.msg("<red>Your Valor is already full.")); return false; }
                s.setValor(p, s.valor(p) + 1);
                p.sendMessage(Text.msg("<aqua>+1 Valor. <gray>(" + s.valor(p) + ")"));
                p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.4f);
                return true;
            }
            case WRIT_OF_ABSOLUTION -> {
                if (!s.tarnished(p)) { p.sendMessage(Text.msg("<red>Your seal is not Tarnished.")); return false; }
                s.setValor(p, 1);
                p.sendMessage(Text.msg("<light_purple>Your seal is absolved. <gray>(1 Valor)"));
                p.playSound(p.getLocation(), Sound.ITEM_TOTEM_USE, 0.8f, 1.2f);
                return true;
            }
            case ACCOLADE_SCROLL -> { return rankUp(p, Tier.SQUIRE, Tier.KNIGHT); }
            case CHAMPIONS_WRIT -> { return rankUp(p, Tier.KNIGHT, Tier.CHAMPION); }
            case PILGRIMS_WRIT -> {
                SealType next = s.randomType(s.type(p));
                s.setType(p, next);
                plugin.abilities().resetCooldowns(p);
                p.sendMessage(Text.msg("<green>You swear to the <" + next.color().asHexString() + ">" + next.displayName() + "</" + next.color().asHexString() + ">."));
                p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.2f);
                return true;
            }
            case WARHEART -> {
                p.sendMessage(Text.msg("<gray>Lay it in an <#C9A3FF>Altar</#C9A3FF> with a Mythical Weapon's ingredients."));
                return false;
            }
            case CONQUERORS_EMBER -> {
                p.sendMessage(Text.msg("<gray>Forge it with gold and netherite into a <yellow>Champion's Writ</yellow>."));
                return false;
            }
        }
        return false;
    }

    private boolean rankUp(Player p, Tier from, Tier to) {
        Tier cur = store().tier(p);
        if (cur != from) {
            p.sendMessage(Text.msg("<red>This works only on a " + from.displayName() + "-rank seal (yours is " + cur.displayName() + ")."));
            return false;
        }
        store().setTier(p, to);
        p.sendMessage(Text.msg("<gold>Your seal rises to <yellow>" + to.displayName() + "</yellow> rank!"));
        p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        Bukkit.broadcast(Text.msg("<gray>" + p.getName() + " has risen to <yellow>" + to.displayName() + "</yellow>."));
        return true;
    }

    public static void giveOrDrop(Player p, ItemStack item) {
        Map<Integer, ItemStack> left = p.getInventory().addItem(item);
        left.values().forEach(i -> p.getWorld().dropItemNaturally(p.getLocation(), i));
    }
}
