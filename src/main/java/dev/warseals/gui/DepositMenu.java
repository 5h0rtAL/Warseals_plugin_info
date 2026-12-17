package dev.warseals.gui;

import dev.warseals.data.ValorService;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * A menu with some slots the player may put their own items into (the rest are buttons and frame).
 * Whatever is still in those slots when the menu closes goes back to the player.
 */
public class DepositMenu extends Menu {
    private final Set<Integer> inputs;
    private Runnable onChange = () -> { };
    private boolean returned;

    public DepositMenu(int rows, String title, Set<Integer> inputs) {
        super(rows, title);
        this.inputs = inputs;
    }

    public DepositMenu(int rows, net.kyori.adventure.text.Component title, Set<Integer> inputs) {
        super(rows, title);
        this.inputs = inputs;
    }

    public void onChange(Runnable r) { this.onChange = r; }

    public boolean isInput(int slot) { return inputs.contains(slot); }

    /** The items currently placed in the input slots. */
    public List<ItemStack> deposited() {
        List<ItemStack> out = new ArrayList<>();
        for (int s : inputs) {
            ItemStack it = getInventory().getItem(s);
            if (it != null && !it.isEmpty()) out.add(it);
        }
        return out;
    }

    public void clearInputs() { for (int s : inputs) getInventory().setItem(s, null); }

    /** Gives back everything still in the input slots (once). */
    public void giveBack(Player p) {
        if (returned) return;
        returned = true;
        for (int s : inputs) {
            ItemStack it = getInventory().getItem(s);
            if (it == null || it.isEmpty()) continue;
            getInventory().setItem(s, null);
            ValorService.giveOrDrop(p, it);
        }
    }

    /** Returns true when the click should be allowed through to vanilla. */
    boolean allow(InventoryClickEvent e) {
        if (e.getAction() == InventoryAction.COLLECT_TO_CURSOR) return false;
        boolean top = e.getClickedInventory() != null && e.getClickedInventory().equals(getInventory());
        if (!top) {
            // from the player's own inventory: fine, shift-clicks only land in empty input slots (everything else is filled)
            return true;
        }
        return isInput(e.getRawSlot());
    }

    boolean allow(InventoryDragEvent e) {
        int size = getInventory().getSize();
        for (int raw : e.getRawSlots()) if (raw < size && !isInput(raw)) return false;
        return true;
    }

    void changed() { onChange.run(); }
}
