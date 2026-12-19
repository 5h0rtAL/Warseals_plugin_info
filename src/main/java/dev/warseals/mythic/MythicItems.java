package dev.warseals.mythic;

import dev.warseals.config.SealsConfig;
import dev.warseals.item.ItemIds;
import dev.warseals.item.Keys;
import dev.warseals.lang.Lang;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemRarity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.UseCooldownComponent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.tag.DamageTypeTags;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Builds and reads Mythical Weapon items. */
public final class MythicItems {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneId.systemDefault());

    private MythicItems() { }

    public static String date(long millis) { return DATE.format(Instant.ofEpochMilli(millis)); }

    /** The weapon's coloured name, for chat messages. */
    public static Component name(MythicWeapon w) { return Lang.get("mythic." + w.id() + ".name"); }

    public static ItemStack create(SealsConfig cfg, MythicWeapon w, ClaimBook.Claim claim) {
        ItemStack stack = new ItemStack(w.base());
        ItemMeta meta = stack.getItemMeta();
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(Keys.MYTHIC, PersistentDataType.STRING, w.id());
        pdc.set(Keys.ITEM_TAG, PersistentDataType.STRING, w.id());
        pdc.set(Keys.MYTHIC_INSTANCE, PersistentDataType.STRING, claim.instance().toString());
        pdc.set(Keys.MYTHIC_CLAIMER, PersistentDataType.STRING, claim.name());
        pdc.set(Keys.MYTHIC_TIME, PersistentDataType.LONG, claim.time());

        double damage = cfg.mythicNum(w.id(), "damage", 8), speed = cfg.mythicNum(w.id(), "speed", 1.6);
        meta.addAttributeModifier(Attribute.ATTACK_DAMAGE,
                new AttributeModifier(Keys.MOD_MYTHIC_DAMAGE, damage - 1, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
        meta.addAttributeModifier(Attribute.ATTACK_SPEED,
                new AttributeModifier(Keys.MOD_MYTHIC_SPEED, speed - 4, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
        if (w == MythicWeapon.WORLDBREAKER) {
            meta.addAttributeModifier(Attribute.KNOCKBACK_RESISTANCE,
                    new AttributeModifier(Keys.MOD_MYTHIC_KB, 1, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
        }
        if (w == MythicWeapon.SKYREND) {
            meta.addEnchant(Enchantment.LOYALTY, 3, true);
            meta.addEnchant(Enchantment.CHANNELING, 1, true);
        }
        meta.setUnbreakable(true);
        meta.setRarity(ItemRarity.EPIC);
        meta.setEnchantmentGlintOverride(true);
        meta.setDamageResistant(DamageTypeTags.IS_FIRE);
        meta.setItemModel(Keys.model(w.id()));
        UseCooldownComponent cd = meta.getUseCooldown();
        cd.setCooldownSeconds(0.05f);
        cd.setCooldownGroup(new NamespacedKey("warseals", w.id()));
        meta.setUseCooldown(cd);
        meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);
        stack.setItemMeta(meta);
        refresh(stack, cfg);
        return stack;
    }

    /** Rewrites name and lore (after a config or language reload, or when Mythical Weapons are switched on or off). */
    public static void refresh(ItemStack stack, SealsConfig cfg) {
        Optional<MythicWeapon> ow = weapon(stack);
        if (ow.isEmpty()) return;
        MythicWeapon w = ow.get();
        ItemMeta meta = stack.getItemMeta();
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        String claimer = pdc.getOrDefault(Keys.MYTHIC_CLAIMER, PersistentDataType.STRING, "?");
        long time = pdc.getOrDefault(Keys.MYTHIC_TIME, PersistentDataType.LONG, 0L);
        String base = "mythic." + w.id();

        meta.displayName(Lang.item(base + ".name"));
        List<Component> lore = new ArrayList<>();
        lore.add(Lang.item(base + ".title"));
        lore.addAll(Lang.itemList(base + ".lore"));
        lore.add(Component.empty());
        lore.add(Lang.itemRaw(Lang.raw("mythic.passive-label") + Lang.raw(base + ".passive")));
        String cooldown = fmt(cfg.mythicNum(w.id(), "cooldown", 20) * cfg.mythicGlobal("cooldown-multiplier", 1));
        lore.add(Lang.itemRaw(Lang.raw(w.sneakToCast() ? "mythic.active-label-sneak" : "mythic.active-label")
                + Lang.raw(base + ".active") + Lang.raw("mythic.cooldown-suffix"), Lang.str("cooldown", cooldown)));
        lore.add(Component.empty());
        lore.add(Lang.item(cfg.mythicsUnique() ? "mythic.one-of-a-kind" : "mythic.one-per-player"));
        lore.add(Lang.item("mythic.claimed-by", Lang.str("player", claimer), Lang.str("time", date(time))));
        if (!cfg.mythicsEnabled()) lore.add(Lang.item("mythic.dormant"));
        lore.add(ItemIds.line(w.base(), w.id()));
        meta.lore(lore);
        meta.getPersistentDataContainer().set(Keys.MYTHIC_LORE, PersistentDataType.INTEGER, loreVersion);
        stack.setItemMeta(meta);
    }

    /** Bumped on every reload, so items rewrite their text once when they're next seen. */
    private static int loreVersion = 1;

    public static void bumpLore() { loreVersion++; }

    /** Rewrites the text only if it was written before the last reload. */
    public static void refreshIfStale(ItemStack stack, SealsConfig cfg) {
        if (!isMythic(stack)) return;
        Integer v = stack.getPersistentDataContainer().get(Keys.MYTHIC_LORE, PersistentDataType.INTEGER);
        if (v == null || v != loreVersion) refresh(stack, cfg);
    }

    static String fmt(double d) { return d == Math.rint(d) ? String.valueOf((long) d) : String.format(java.util.Locale.ROOT, "%.1f", d); }

    public static boolean isMythic(ItemStack stack) { return weapon(stack).isPresent(); }

    public static Optional<MythicWeapon> weapon(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return Optional.empty();
        return MythicWeapon.parse(stack.getPersistentDataContainer().get(Keys.MYTHIC, PersistentDataType.STRING));
    }

    public static Optional<UUID> instance(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return Optional.empty();
        String s = stack.getPersistentDataContainer().get(Keys.MYTHIC_INSTANCE, PersistentDataType.STRING);
        try { return s == null ? Optional.empty() : Optional.of(UUID.fromString(s)); } catch (IllegalArgumentException e) { return Optional.empty(); }
    }
}
