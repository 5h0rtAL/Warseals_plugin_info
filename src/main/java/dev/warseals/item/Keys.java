package dev.warseals.item;

import org.bukkit.NamespacedKey;
import org.bukkit.plugin.Plugin;

/** All PersistentDataContainer keys, namespace "warseals". */
public final class Keys {
    public static NamespacedKey SEAL_TYPE, SEAL_TIER, SEAL_OWNER, SPECIAL, DEBRIS,
            PLAYER_VALOR, PLAYER_TYPE, PLAYER_TIER, MOD_RENT_MAIL, MOD_SHACKLE_SPEED, MOD_SHACKLE_JUMP, MOD_GIANT_KB,
            MOD_TRAP_SPEED, MOD_TRAP_JUMP, MOD_WARD_HEALTH, MOD_SNOUT_AXE, MOD_BLOOD_HEALTH, MOD_RAISER_KB, MOD_COAST_MINING, WINGS, WAYFINDER, GHAST_BOMB, EXPLOSIVE_ARROW;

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
    }

    public static NamespacedKey model(String path) { return new NamespacedKey("warseals", path); }
}
