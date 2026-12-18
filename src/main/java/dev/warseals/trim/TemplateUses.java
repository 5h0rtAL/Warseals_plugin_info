package dev.warseals.trim;

import dev.warseals.Warseals;
import dev.warseals.item.Keys;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.HumanEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.SmithItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.SmithingInventory;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

/**
 * Lets one armor trim smithing template apply several trims (trims.template-uses, 4 by default) before it's used up.
 * The uses left are stored on the template and shown in its lore. A template that has never been used has no tag and
 * counts as full, so templates from loot still stack with each other. In a stack, the top template is the one being
 * worn down; when it runs out, one template leaves the stack and the rest are full again.
 */
public final class TemplateUses implements Listener {
    private static final String LORE_PREFIX = "Uses left: ";
    private final Warseals plugin;

    public TemplateUses(Warseals plugin) { this.plugin = plugin; }

    static boolean isTrimTemplate(ItemStack it) {
        return it != null && !it.isEmpty() && it.getType().name().endsWith("_ARMOR_TRIM_SMITHING_TEMPLATE");
    }

    /** Uses left on this template: the stored value, or the full amount for an untouched one. */
    public static int usesLeft(ItemStack it, int max) {
        Integer v = it.getPersistentDataContainer().get(Keys.TEMPLATE_USES, PersistentDataType.INTEGER);
        return v == null ? max : Math.max(1, Math.min(max, v));
    }

    /** A copy of the template with {@code uses} left; {@code uses >= max} gives back a plain, untagged template. */
    static ItemStack withUses(ItemStack template, int uses, int max) {
        ItemStack it = template.clone();
        it.editPersistentDataContainer(pdc -> {
            if (uses >= max) pdc.remove(Keys.TEMPLATE_USES);
            else pdc.set(Keys.TEMPLATE_USES, PersistentDataType.INTEGER, uses);
        });
        it.editMeta(meta -> {
            List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
            lore.removeIf(line -> PlainTextComponentSerializer.plainText().serialize(line).startsWith(LORE_PREFIX));
            if (uses < max) {
                lore.add(Component.text(LORE_PREFIX + uses + "/" + max, NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false));
            }
            meta.lore(lore.isEmpty() ? null : lore);
        });
        return it;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSmith(SmithItemEvent e) {
        int max = plugin.cfg().trimTemplateUses();
        if (max <= 1) return;
        SmithingInventory inv = e.getInventory();
        ItemStack before = inv.getInputTemplate();
        if (!isTrimTemplate(before)) return;
        ItemStack snapshot = before.clone();
        int amount = snapshot.getAmount();
        int uses = usesLeft(snapshot, max);
        HumanEntity who = e.getWhoClicked();

        // The game takes the template away after this event; put it back one tick later with one use fewer.
        Bukkit.getScheduler().runTask(plugin, () -> {
            ItemStack now = inv.getInputTemplate();
            boolean consumed = amount == 1
                    ? now == null || now.isEmpty()
                    : now != null && now.getAmount() == amount - 1 && now.isSimilar(snapshot);
            if (!consumed) return;   // the click didn't take a result, or the slot changed in between

            ItemStack restored;
            if (uses > 1) {
                restored = withUses(snapshot, uses - 1, max);
                restored.setAmount(amount);
            } else if (amount > 1) {
                restored = withUses(snapshot, max, max);   // that one is used up; the rest of the stack is full
                restored.setAmount(amount - 1);
            } else {
                return;   // last use of the last template
            }
            // If the table was closed in the same tick, skip rather than risk handing out a second template.
            if (inv.equals(who.getOpenInventory().getTopInventory())) inv.setInputTemplate(restored);
        });
    }
}
