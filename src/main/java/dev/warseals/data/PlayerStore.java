package dev.warseals.data;

import dev.warseals.config.SealsConfig;
import dev.warseals.item.Keys;
import dev.warseals.item.SealItems;
import dev.warseals.model.AbilitySlot;
import dev.warseals.model.SealData;
import dev.warseals.model.SealType;
import dev.warseals.model.Tier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

/**
 * The player's own data (PDC) is the source of truth for seal type, tier and valor.
 * The seal item is only a representation and can always be re-created from here.
 */
public final class PlayerStore {
    private final Supplier<SealsConfig> config;

    private java.util.function.BiFunction<Player, AbilitySlot, String> keyLabel =
            (p, slot) -> slot == AbilitySlot.PRIMARY ? "F" : "Shift+F";

    private java.util.function.BooleanSupplier started = () -> true;

    public PlayerStore(Supplier<SealsConfig> config) { this.config = config; }

    /** Whether seals have been handed out (/sealed start). Before that, nobody new is given a seal. */
    public void setStarted(java.util.function.BooleanSupplier started) { this.started = started; }

    /** How the seal item names each ability's key for its owner. */
    public void setKeyLabels(java.util.function.BiFunction<Player, AbilitySlot, String> keyLabel) { this.keyLabel = keyLabel; }

    public boolean hasSeal(Player p) { return p.getPersistentDataContainer().has(Keys.PLAYER_TYPE, PersistentDataType.STRING); }

    public SealType type(Player p) {
        return SealType.parse(p.getPersistentDataContainer().get(Keys.PLAYER_TYPE, PersistentDataType.STRING))
                .orElse(SealType.PYREBRAND);
    }

    public Tier tier(Player p) {
        return Tier.byIndex(p.getPersistentDataContainer().getOrDefault(Keys.PLAYER_TIER, PersistentDataType.INTEGER, 0));
    }

    public int valor(Player p) {
        return p.getPersistentDataContainer().getOrDefault(Keys.PLAYER_VALOR, PersistentDataType.INTEGER,
                config.get().valorRules().start());
    }

    public boolean tarnished(Player p) { return config.get().valorRules().tarnished(valor(p)); }

    public void setType(Player p, SealType type) {
        p.getPersistentDataContainer().set(Keys.PLAYER_TYPE, PersistentDataType.STRING, type.id());
        refreshSeal(p);
    }

    public void setTier(Player p, Tier tier) {
        p.getPersistentDataContainer().set(Keys.PLAYER_TIER, PersistentDataType.INTEGER, tier.index());
        refreshSeal(p);
    }

    /** Sets valor (clamped). Refreshes the item only when tarnished state flips. */
    public void setValor(Player p, int valor) {
        boolean before = tarnished(p);
        p.getPersistentDataContainer().set(Keys.PLAYER_VALOR, PersistentDataType.INTEGER, config.get().valorRules().clamp(valor));
        if (before != tarnished(p)) refreshSeal(p);
    }

    public SealType randomType(SealType exclude) {
        List<SealType> pool = new ArrayList<>();
        for (SealType t : SealType.values()) if (t != exclude && config.get().enabled(t)) pool.add(t);
        if (pool.isEmpty()) pool.addAll(List.of(SealType.values()));
        return pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
    }

    /**
     * First join (once seals have started): assign a random seal.
     * Always: make sure a player with a seal carries exactly one valid seal item.
     */
    public void ensureSeal(Player p) {
        if (!config.get().sealsOn()) return;
        if (!hasSeal(p)) {
            if (!started.getAsBoolean()) { sweep(p); return; }
            assignFresh(p, randomType(null));
        }
        sweep(p);
        if (findOwnSealSlot(p) < 0) give(p, freshItem(p));
    }

    /** A brand-new seal: the given type at Squire rank with starting Valor, and the item in hand. */
    public void startFresh(Player p, SealType type) {
        assignFresh(p, type);
        sweep(p);
        refreshSeal(p);
    }

    private void assignFresh(Player p, SealType type) {
        PersistentDataContainer pdc = p.getPersistentDataContainer();
        pdc.set(Keys.PLAYER_TYPE, PersistentDataType.STRING, type.id());
        pdc.set(Keys.PLAYER_TIER, PersistentDataType.INTEGER, Tier.SQUIRE.index());
        pdc.set(Keys.PLAYER_VALOR, PersistentDataType.INTEGER, config.get().valorRules().start());
    }

    public ItemStack freshItem(Player p) {
        return SealItems.create(type(p), tier(p), p.getUniqueId(), tarnished(p),
                keyLabel.apply(p, AbilitySlot.PRIMARY), keyLabel.apply(p, AbilitySlot.SECONDARY));
    }

    /** Replace the carried seal with an up-to-date copy (type/tier/tarnish changed). */
    public void refreshSeal(Player p) {
        if (!hasSeal(p)) return; // no seal yet (before /sealed start): nothing to show
        int slot = findOwnSealSlot(p);
        if (slot < 0) give(p, freshItem(p));
        else p.getInventory().setItem(slot, freshItem(p));
    }

    /** Removes seals that belong to someone else, and duplicates of the player's own. */
    public void sweep(Player p) {
        PlayerInventory inv = p.getInventory();
        boolean keptOne = false;
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack it = inv.getItem(i);
            Optional<SealData> d = SealItems.read(it);
            if (d.isEmpty()) {
                if (SealItems.isSeal(it)) inv.setItem(i, null); // corrupt seal
                continue;
            }
            boolean own = d.get().owner().equals(p.getUniqueId());
            if (!own || keptOne) inv.setItem(i, null);
            else keptOne = true;
        }
        if (SealItems.isSeal(p.getItemOnCursor())) p.setItemOnCursor(null);
    }

    /** Raw inventory slot index of the player's own seal (offhand included), or -1. */
    public int findOwnSealSlot(Player p) {
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            Optional<SealData> d = SealItems.read(inv.getItem(i));
            if (d.isPresent() && d.get().owner().equals(p.getUniqueId())) return i;
        }
        return -1;
    }

    /** True if the player's own, valid seal is in the offhand. */
    public boolean sealInOffhand(Player p) {
        Optional<SealData> d = SealItems.read(p.getInventory().getItemInOffHand());
        return d.isPresent() && d.get().owner().equals(p.getUniqueId());
    }

    private void give(Player p, ItemStack seal) {
        PlayerInventory inv = p.getInventory();
        if (inv.getItemInOffHand().getType().isAir()) { inv.setItemInOffHand(seal); return; }
        if (inv.firstEmpty() >= 0) { inv.addItem(seal); return; }
        // Inventory full: displace whatever is in the offhand to the ground.
        ItemStack displaced = inv.getItemInOffHand();
        inv.setItemInOffHand(seal);
        p.getWorld().dropItemNaturally(p.getLocation(), displaced);
    }
}
