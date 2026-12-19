package dev.warseals.item;

import dev.warseals.lang.Lang;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Non-seal Warseals items. All share a PAPER base and are told apart by PDC + item_model. */
public enum SpecialItem {
    ACCOLADE_SCROLL("<gold>Accolade Scroll", "Right-click to raise your seal from <white>Squire</white> to <white>Knight</white>."),
    CHAMPIONS_WRIT("<yellow><bold>Champion's Writ", "Right-click to raise your seal from <white>Knight</white> to <white>Champion</white>."),
    CONQUERORS_EMBER("<red>Conqueror's Ember", "Taken from a worthy foe. Forges a Champion's Writ."),
    VALOR_TOKEN("<aqua>Valor Token", "Right-click to gain <white>1 Valor</white>."),
    PILGRIMS_WRIT("<green>Pilgrim's Writ", "Right-click to swear to a new seal. Rank is kept."),
    WRIT_OF_ABSOLUTION("<light_purple>Writ of Absolution", "Right-click to restore a <white>Tarnished</white> seal to 1 Valor."),
    // these two take their text from lang/en_us.yml (item.<id>.name / .description)
    WARHEART(null, null),
    ALTAR(null, null, Material.LODESTONE);

    private final String name;
    private final String description;
    private final Material base;

    SpecialItem(String name, String description) { this(name, description, Material.PAPER); }

    SpecialItem(String name, String description, Material base) { this.name = name; this.description = description; this.base = base; }

    public String id() { return name().toLowerCase(Locale.ROOT); }
    public String displayName() { return name != null ? name : Lang.raw("item." + id() + ".name"); }
    private String description() { return description != null ? description : Lang.raw("item." + id() + ".description"); }
    public Material base() { return base; }

    public ItemStack create(int amount) {
        ItemStack stack = new ItemStack(base, Math.max(1, amount));
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Text.item(displayName()));
        meta.lore(List.of(Text.item("<gray>" + description()), Text.item("<dark_gray>Warseals"), ItemIds.line(base, id())));
        meta.setItemModel(Keys.model(id()));
        meta.setEnchantmentGlintOverride(this == CHAMPIONS_WRIT || this == CONQUERORS_EMBER || this == WARHEART);
        meta.getPersistentDataContainer().set(Keys.SPECIAL, PersistentDataType.STRING, id());
        meta.getPersistentDataContainer().set(Keys.ITEM_TAG, PersistentDataType.STRING, id());
        stack.setItemMeta(meta);
        return stack;
    }

    public static Optional<SpecialItem> of(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return Optional.empty();
        return parse(stack.getItemMeta().getPersistentDataContainer().get(Keys.SPECIAL, PersistentDataType.STRING));
    }

    public static Optional<SpecialItem> parse(String id) {
        if (id == null) return Optional.empty();
        for (SpecialItem s : values()) if (s.id().equalsIgnoreCase(id.trim())) return Optional.of(s);
        return Optional.empty();
    }
}
