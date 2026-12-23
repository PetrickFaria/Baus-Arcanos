package br.com.petrick.bausarcanos;

import net.minecraft.nbt.CompoundTag;
import com.mojang.serialization.Dynamic;
import net.minecraft.nbt.NbtOps;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;

/** Physical contents of a chest or one private Ender channel. */
final class ArcaneInventory extends SimpleContainer {
    private long revision;
    private final Runnable onChange;

    ArcaneInventory(int size) {
        this(size, () -> {});
    }

    ArcaneInventory(int size, Runnable onChange) {
        super(size);
        this.onChange = onChange;
    }

    static long revision(SimpleContainer inventory) {
        return ((ArcaneInventory) inventory).revision;
    }

    @Override
    public void setChanged() {
        revision++;
        super.setChanged();
        onChange.run();
    }

    @Override
    public void setItem(int slot, ItemStack stack, boolean insideTransaction) {
        if (insideTransaction) {
            // The handler checks capacity on insert. Extraction and rollback can leave
            // a legacy stack above the insertion limit. NeoForge marks the container on commit.
            getItems().set(slot, stack);
        } else {
            super.setItem(slot, stack, false);
        }
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack removed = super.removeItemNoUpdate(slot);
        if (!removed.isEmpty()) revision++;
        return removed;
    }

    static void save(SimpleContainer inventory, ValueOutput output) {
        var items = output.childrenList("Items");
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty()) continue;
            ValueOutput entry = items.addChild();
            entry.putByte("Slot", (byte) slot);
            entry.store(ItemStack.MAP_CODEC, stack.copyWithCount(1));
            entry.putInt("ArcaneCount", stack.getCount());
        }
    }

    static void load(SimpleContainer inventory, ValueInput input) {
        inventory.clearContent();
        for (ValueInput entry : input.childrenListOrEmpty("Items")) {
            int slot = entry.getByteOr("Slot", (byte) -1) & 255;
            if (slot >= inventory.getContainerSize()) continue;
            int legacyCount = entry.getIntOr("Count", 0);
            ItemStack stack = entry.getInt("Count").isPresent()
                ? legacyStack(entry)
                : entry.read(ItemStack.MAP_CODEC).orElse(ItemStack.EMPTY);
            int count = Math.max(Math.max(legacyCount, entry.getIntOr("ArcaneCount", 0)), stack.getCount());
            if (stack.isEmpty()) continue;
            restore(inventory, slot, stack, count);
        }
        inventory.setChanged();
    }

    static void restore(SimpleContainer inventory, int slot, ItemStack stack, int count) {
        if (stack.isEmpty() || count <= 0 || slot < 0 || slot >= inventory.getContainerSize()) return;
        inventory.setItem(slot, stack.copyWithCount(1));
        // Keep counts saved under a different inventory or mod stack limit.
        inventory.getItem(slot).setCount(count);
    }

    private static ItemStack legacyStack(ValueInput entry) {
        var legacy = new CompoundTag();
        legacy.putString("id", entry.getStringOr("id", "minecraft:air"));
        legacy.putByte("Count", (byte) 1);
        entry.read("tag", CompoundTag.CODEC).ifPresent(tag -> legacy.put("tag", tag));
        var updated = DataFixers.getDataFixer().update(References.ITEM_STACK,
            new Dynamic<>(NbtOps.INSTANCE, legacy), 3120,
            net.minecraft.SharedConstants.getCurrentVersion().dataVersion().version());
        ItemStack stack = ItemStack.CODEC.parse(entry.lookup().createSerializationContext(NbtOps.INSTANCE), updated.getValue())
            .resultOrPartial(message -> ArcaneMod.LOGGER.warn("Could not convert a legacy arcane item: {}", message))
            .orElse(ItemStack.EMPTY);
        if (!stack.isEmpty()) {
            entry.read("ForgeCaps", CompoundTag.CODEC).ifPresent(oldCaps ->
                CustomData.update(DataComponents.CUSTOM_DATA, stack,
                    custom -> custom.put("bausarcanos:legacy_forge_caps", oldCaps)));
        }
        return stack;
    }
}
