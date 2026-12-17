package dev.warseals.item;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;

import java.util.Locale;

/**
 * The namespaced ID each item shows on its tooltip, in the form used by the server commands:
 * {@code Minecraft:Netherite_Sword [warseals:emberfall]}. The first part is the vanilla base material,
 * the bracketed part is the Warseals item model that gives the item its look.
 */
public final class ItemIds {
    private ItemIds() { }

    /** The vanilla ID of a base material, title-cased per word: NETHERITE_SWORD becomes Minecraft:Netherite_Sword. */
    public static String vanilla(Material material) {
        return "Minecraft:" + title(material.name());
    }

    public static Component line(Material base, String model) {
        return Text.item("<dark_gray>" + vanilla(base) + " <gray>[warseals:" + model + "]");
    }

    static String title(String name) {
        StringBuilder sb = new StringBuilder();
        for (String part : name.toLowerCase(Locale.ROOT).split("_")) {
            if (part.isEmpty()) continue;
            if (sb.length() > 0) sb.append('_');
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return sb.toString();
    }
}
