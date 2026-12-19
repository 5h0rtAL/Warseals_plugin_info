package dev.warseals.item;

import dev.warseals.model.AbilitySlot;
import dev.warseals.model.SealData;
import dev.warseals.model.SealType;
import dev.warseals.model.Tier;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class SealItems {
    private SealItems() { }

    public static ItemStack create(SealType type, Tier tier, UUID owner, boolean tarnished) {
        return create(type, tier, owner, tarnished, "F", "Shift+F");
    }

    public static ItemStack create(SealType type, Tier tier, UUID owner, boolean tarnished, String primaryKey, String secondaryKey) {
        ItemStack stack = new ItemStack(Material.AMETHYST_SHARD);
        ItemMeta meta = stack.getItemMeta();
        String hex = type.color().asHexString();
        meta.displayName(Text.item(tarnished
                ? "<gray><st>" + type.displayName() + "</st> <dark_gray>(Tarnished)"
                : "<" + hex + "><bold>" + type.displayName() + "</bold> <gray>" + tier.numeral()));
        List<Component> lore = new ArrayList<>();
        lore.add(Text.item("<gray>Rank: <white>" + tier.displayName()));
        lore.add(Text.item(""));
        lore.add(Text.item("<gray>Hold in <white>offhand</white> to bear its power."));
        lore.add(Text.item("<" + hex + ">[" + primaryKey + "]</" + hex + "> <white>" + type.abilityName(AbilitySlot.PRIMARY)));
        lore.add(tier.atLeast(Tier.KNIGHT)
                ? Text.item("<" + hex + ">[" + secondaryKey + "]</" + hex + "> <white>" + type.abilityName(AbilitySlot.SECONDARY))
                : Text.item("<dark_gray>[" + secondaryKey + "] " + type.abilityName(AbilitySlot.SECONDARY) + " — needs Knight rank"));
        lore.add(Text.item(""));
        if (tarnished) lore.add(Text.item("<red>Tarnished: your Valor is spent. A Writ of Absolution restores it."));
        lore.add(Text.item("<dark_purple>Soulbound"));
        lore.add(ItemIds.line(Material.AMETHYST_SHARD, type.id() + "_" + (tarnished ? "tarnished" : tier.id())));
        meta.lore(lore);
        meta.setItemModel(Keys.model(type.id() + "_" + (tarnished ? "tarnished" : tier.id())));
        meta.setMaxStackSize(1);
        meta.setEnchantmentGlintOverride(tier == Tier.CHAMPION && !tarnished);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(Keys.SEAL_TYPE, PersistentDataType.STRING, type.id());
        pdc.set(Keys.SEAL_TIER, PersistentDataType.INTEGER, tier.index());
        pdc.set(Keys.SEAL_OWNER, PersistentDataType.STRING, owner.toString());
        pdc.set(Keys.ITEM_ID, PersistentDataType.STRING, type.id() + "_" + (tarnished ? "tarnished" : tier.id()));
        stack.setItemMeta(meta);
        return stack;
    }

    public static boolean isSeal(ItemStack stack) {
        return stack != null && stack.hasItemMeta()
                && stack.getItemMeta().getPersistentDataContainer().has(Keys.SEAL_TYPE, PersistentDataType.STRING);
    }

    public static Optional<SealData> read(ItemStack stack) {
        if (!isSeal(stack)) return Optional.empty();
        PersistentDataContainer pdc = stack.getItemMeta().getPersistentDataContainer();
        Optional<SealType> type = SealType.parse(pdc.get(Keys.SEAL_TYPE, PersistentDataType.STRING));
        Integer tier = pdc.get(Keys.SEAL_TIER, PersistentDataType.INTEGER);
        String owner = pdc.get(Keys.SEAL_OWNER, PersistentDataType.STRING);
        if (type.isEmpty() || tier == null || owner == null) return Optional.empty();
        try {
            return Optional.of(new SealData(type.get(), Tier.byIndex(tier), UUID.fromString(owner)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
