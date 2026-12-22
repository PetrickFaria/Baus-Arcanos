package br.com.petrick.bausarcanos;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;

/** Physical contents of a chest or one private Ender channel. */
final class ArcaneInventory extends SimpleContainer {
    private long revision;

    ArcaneInventory(int size) {
        super(size);
    }

    static long revision(SimpleContainer inventory) {
        return ((ArcaneInventory) inventory).revision;
    }

    @Override
    public void setChanged() {
        revision++;
        super.setChanged();
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack removed = super.removeItemNoUpdate(slot);
        if (!removed.isEmpty()) revision++;
        return removed;
    }

    static void save(SimpleContainer inventory, CompoundTag tag) {
        ListTag items = new ListTag();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty()) continue;
            CompoundTag entry = stack.save(new CompoundTag());
            entry.putByte("Slot", (byte) slot);
            // Keep the legacy Items format and add a full count where a byte cannot hold it.
            if (stack.getCount() > Byte.MAX_VALUE) entry.putInt("ArcaneCount", stack.getCount());
            items.add(entry);
        }
        tag.put("Items", items);
    }

    static void load(SimpleContainer inventory, CompoundTag tag) {
        inventory.clearContent();
        ListTag items = tag.getList("Items", Tag.TAG_COMPOUND);
        for (int i = 0; i < items.size(); i++) {
            CompoundTag entry = items.getCompound(i);
            int slot = entry.getByte("Slot") & 255;
            if (slot >= inventory.getContainerSize()) continue;

            int extended = Math.max(entry.getInt("ArcaneCount"), entry.getInt("Count"));
            ItemStack stack;
            if (extended > Byte.MAX_VALUE) {
                CompoundTag copy = entry.copy();
                copy.putByte("Count", (byte) 1);
                stack = ItemStack.of(copy);
            } else {
                stack = ItemStack.of(entry);
            }
            if (stack.isEmpty()) continue;
            int count = extended > Byte.MAX_VALUE ? extended : stack.getCount();
            inventory.setItem(slot, stack);
            // Retain existing items even if a stack limit was lowered between sessions.
            inventory.getItem(slot).setCount(count);
        }
        inventory.setChanged();
    }
}
