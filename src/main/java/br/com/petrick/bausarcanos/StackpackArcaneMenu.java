package br.com.petrick.bausarcanos;

import br.com.petrickfaria.stackpack.sort.StorageSortAccess;
import br.com.petrickfaria.stackpack.stack.ContextualSlot;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Optional implementation of Stackpack's storage contract for a paged chest menu. */
final class StackpackArcaneMenu extends ArcaneMenu implements StorageSortAccess {
    StackpackArcaneMenu(int id, Inventory inventory, BlockPos pos, int tier, int channel, ArcaneChest chest) {
        super(id, inventory, pos, tier, channel, chest);
        for (Slot slot : slots.subList(0, GEM)) {
            if (slot instanceof ContextualSlot contextual) contextual.stackpack$markStorageView();
        }
    }

    static MenuFactory createFactory() {
        // Resolve the opt-in interfaces before fixing the factory for the lifetime of the game.
        if (!ContextualSlot.class.isAssignableFrom(Slot.class)) return ArcaneMenu::new;
        return StackpackArcaneMenu::new;
    }

    @Override
    public List<Slot> stackpack$storageGrid() {
        return slots.subList(0, visibleRows() * 9);
    }

    @Override
    public List<Slot> stackpack$storageSlots() {
        if (chest == null || !playerInv.player.level().hasChunkAt(pos) || chest.isRemoved() || !stillValid(playerInv.player)) {
            return List.of();
        }

        // The displayed slots scroll. Sorting needs each physical slot once, including
        // slots below the viewport, and uses the current player's selected Ender channel.
        Container inventory = storage();
        List<Slot> physical = new ArrayList<>(tier().capacity());
        for (int index = 0; index < tier().capacity(); index++) {
            Slot slot = new Slot(inventory, index, 0, 0, Slot.Section.CONTAINER);
            if (slot instanceof ContextualSlot contextual) contextual.stackpack$markStorageView();
            physical.add(slot);
        }
        return physical;
    }

    @Override
    public int stackpack$storageSelection() {
        return channel();
    }

    @Override
    protected int storageLimit(Container container, ItemStack stack) {
        // The visible view slots are marked for Stackpack's native per-item limit.
        // The physical inventory can have more rows, but all its slots share that limit.
        return slots.get(0).getMaxStackSize(stack);
    }
}
