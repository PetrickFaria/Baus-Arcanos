package br.com.petrick.bausarcanos;

import java.util.List;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.StackedItemContents;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;

/** Presents the terminal's inventory through Minecraft's 3 × 3 recipe container. */
final class TerminalCraftingGrid implements CraftingContainer {
    static final int SIDE = 3;
    static final int SIZE = SIDE * SIDE;
    private final ArcaneTerminalMenu menu;
    private final ArcaneInventory inventory;

    TerminalCraftingGrid(ArcaneTerminalMenu menu, ArcaneInventory inventory) {
        this.menu = menu;
        this.inventory = inventory;
    }

    ArcaneInventory inventory() { return inventory; }

    @Override public int getWidth() { return SIDE; }
    @Override public int getHeight() { return SIDE; }
    @Override public int getContainerSize() { return SIZE; }
    @Override public List<ItemStack> getItems() { return inventory.getItems(); }
    @Override public boolean stillValid(Player player) { return menu.stillValid(player); }
    @Override public boolean isEmpty() { return inventory.isEmpty(); }
    @Override public ItemStack getItem(int slot) { return inventory.getItem(slot); }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack removed = inventory.removeItemNoUpdate(slot);
        if (!removed.isEmpty()) setChanged();
        return removed;
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        ItemStack removed = inventory.removeItem(slot, count);
        if (!removed.isEmpty()) menu.slotsChanged(this);
        return removed;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        inventory.setItem(slot, stack);
        menu.slotsChanged(this);
    }

    @Override
    public void setChanged() {
        inventory.setChanged();
        menu.slotsChanged(this);
    }

    @Override
    public void clearContent() {
        inventory.clearContent();
        menu.slotsChanged(this);
    }

    @Override
    public void fillStackedContents(StackedItemContents contents) {
        for (int i = 0; i < SIZE; i++) contents.accountSimpleStack(inventory.getItem(i));
    }
}
