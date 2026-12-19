package dev.warseals.item;

import org.bukkit.NamespacedKey;
import org.bukkit.plugin.Plugin;

/** All PersistentDataContainer keys, namespace "warseals". */
public final class Keys {
    public static NamespacedKey SEAL_TYPE, SEAL_TIER, SEAL_OWNER, SPECIAL, DEBRIS,
            PLAYER_VALOR, PLAYER_TYPE, PLAYER_TIER, MOD_RENT_MAIL, MOD_SHACKLE_SPEED, MOD_SHACKLE_JUMP, MOD_GIANT_KB,
            MOD_TRAP_SPEED, MOD_TRAP_JUMP, MOD_WARD_HEALTH, MOD_SNOUT_AXE, MOD_BLOOD_HEALTH, MOD_RAISER_KB, MOD_COAST_MINING, WINGS, WAYFINDER, GHAST_BOMB, EXPLOSIVE_ARROW,
            EXCHANGE_CREDIT, MAKER, OWNER, MOD_BOLT_TRIDENT, PHANTOM_ARROW, HOST_FORTUNE, VEX_MINION, VEX_FANG, SNIPER_SHOT,
            MYTHIC, MYTHIC_INSTANCE, MYTHIC_CLAIMER, MYTHIC_TIME, MOD_MYTHIC_DAMAGE, MOD_MYTHIC_SPEED, MOD_MYTHIC_KB, ALTARS, ALTAR_DISPLAY, MYTHIC_LORE, SECRET,
            TEMPLATE_USES, ITEM_TAG;

    private Keys() { }

    public static void init(Plugin plugin) {
        SEAL_TYPE = new NamespacedKey(plugin, "seal_type");
        SEAL_TIER = new NamespacedKey(plugin, "seal_tier");
        SEAL_OWNER = new NamespacedKey(plugin, "seal_owner");
        SPECIAL = new NamespacedKey(plugin, "special_item");
        DEBRIS = new NamespacedKey(plugin, "debris");
        PLAYER_VALOR = new NamespacedKey(plugin, "valor");
        PLAYER_TYPE = new NamespacedKey(plugin, "type");
        PLAYER_TIER = new NamespacedKey(plugin, "tier");
        MOD_RENT_MAIL = new NamespacedKey(plugin, "rent_mail");
        MOD_SHACKLE_SPEED = new NamespacedKey(plugin, "shackle_speed");
        MOD_SHACKLE_JUMP = new NamespacedKey(plugin, "shackle_jump");
        MOD_GIANT_KB = new NamespacedKey(plugin, "giantsblood_knockback");
        MOD_TRAP_SPEED = new NamespacedKey(plugin, "trap_speed");
        MOD_TRAP_JUMP = new NamespacedKey(plugin, "trap_jump");
        MOD_WARD_HEALTH = new NamespacedKey(plugin, "ward_health");
        MOD_SNOUT_AXE = new NamespacedKey(plugin, "snout_axe_speed");
        MOD_BLOOD_HEALTH = new NamespacedKey(plugin, "bloodtithe_health");
        MOD_RAISER_KB = new NamespacedKey(plugin, "raiser_knockback");
        MOD_COAST_MINING = new NamespacedKey(plugin, "coast_mining");
        WINGS = new NamespacedKey(plugin, "wings_until");
        WAYFINDER = new NamespacedKey(plugin, "wayfinder_compass");
        GHAST_BOMB = new NamespacedKey(plugin, "ghast_bomb");
        EXPLOSIVE_ARROW = new NamespacedKey(plugin, "explosive_arrow");
        EXCHANGE_CREDIT = new NamespacedKey(plugin, "exchange_credit");
        MAKER = new NamespacedKey(plugin, "maker");
        OWNER = new NamespacedKey(plugin, "owner");
        MOD_BOLT_TRIDENT = new NamespacedKey(plugin, "bolt_trident_speed");
        PHANTOM_ARROW = new NamespacedKey(plugin, "phantom_arrow");
        HOST_FORTUNE = new NamespacedKey(plugin, "host_fortune");
        VEX_MINION = new NamespacedKey(plugin, "vex_minion");
        VEX_FANG = new NamespacedKey(plugin, "vex_fang");
        SNIPER_SHOT = new NamespacedKey(plugin, "sniper_shot");
        MYTHIC = new NamespacedKey(plugin, "mythic");
        MYTHIC_INSTANCE = new NamespacedKey(plugin, "mythic_instance");
        MYTHIC_CLAIMER = new NamespacedKey(plugin, "mythic_claimer");
        MYTHIC_TIME = new NamespacedKey(plugin, "mythic_time");
        MOD_MYTHIC_DAMAGE = new NamespacedKey(plugin, "mythic_damage");
        MOD_MYTHIC_SPEED = new NamespacedKey(plugin, "mythic_speed");
        MOD_MYTHIC_KB = new NamespacedKey(plugin, "mythic_knockback");
        ALTARS = new NamespacedKey(plugin, "altars");
        ALTAR_DISPLAY = new NamespacedKey(plugin, "altar_display");
        MYTHIC_LORE = new NamespacedKey(plugin, "mythic_lore");
        SECRET = new NamespacedKey(plugin, "secret_weapon");
        TEMPLATE_USES = new NamespacedKey(plugin, "template_uses");
        ITEM_TAG = new NamespacedKey(plugin, "tag");
    }

    public static NamespacedKey model(String path) { return new NamespacedKey("warseals", path); }
}
