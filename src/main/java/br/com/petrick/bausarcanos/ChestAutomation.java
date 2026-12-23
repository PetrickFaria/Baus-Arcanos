package br.com.petrick.bausarcanos;

import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** Restricts automation to the current tier's physical storage. */
final class ChestAutomation implements ResourceHandler<ItemResource> {
    private final ArcaneChest chest;
    private final ResourceHandler<ItemResource> inventory;

    ChestAutomation(ArcaneChest chest) {
        this.chest = chest;
        inventory = VanillaContainerWrapper.of(chest.local);
    }

    @Override
    public int size() {
        return chest.isRemoved() || chest.tier() == Tier.ENDER ? 0 : chest.tier().capacity();
    }

    private boolean exposed(int slot) {
        return slot >= 0 && slot < size();
    }

    @Override
    public ItemResource getResource(int slot) {
        return exposed(slot) ? inventory.getResource(slot) : ItemResource.EMPTY;
    }

    @Override
    public long getAmountAsLong(int slot) {
        return exposed(slot) ? inventory.getAmountAsLong(slot) : 0;
    }

    @Override
    public long getCapacityAsLong(int slot, ItemResource resource) {
        return exposed(slot) ? inventory.getCapacityAsLong(slot, resource) : 0;
    }

    @Override
    public boolean isValid(int slot, ItemResource resource) {
        return exposed(slot) && inventory.isValid(slot, resource);
    }

    @Override
    public int insert(int slot, ItemResource resource, int amount, TransactionContext transaction) {
        return exposed(slot) ? inventory.insert(slot, resource, amount, transaction) : 0;
    }

    @Override
    public int extract(int slot, ItemResource resource, int amount, TransactionContext transaction) {
        return exposed(slot) ? inventory.extract(slot, resource, amount, transaction) : 0;
    }
}
