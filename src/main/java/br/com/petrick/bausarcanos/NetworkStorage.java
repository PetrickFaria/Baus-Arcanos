package br.com.petrick.bausarcanos;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.fml.ModList;

/** Server-side projections and transfers over currently reachable real inventories. */
final class NetworkStorage {
    record Source(SimpleContainer inventory, int capacity) {}
    record Group(Key key, ItemStack icon, long count) {}
    private record Snapshot(int capacity, long revision, List<Group> groups) {}

    record Key(Identifier id, DataComponentPatch data) {
        static Key of(ItemStack stack) {
            return new Key(BuiltInRegistries.ITEM.getKey(stack.getItem()), stack.getComponentsPatch());
        }
    }

    private final ArcaneConnector connector;
    private final Player player;
    private final Map<SimpleContainer, Snapshot> snapshots = new IdentityHashMap<>();
    private final Map<Key, Group> totals = new LinkedHashMap<>();
    private List<Source> sources = List.of();
    private List<Group> groups = List.of();

    NetworkStorage(ArcaneConnector connector, Player player) {
        this.connector = connector;
        this.player = player;
    }

    private List<Source> resolveSources() {
        var result = new ArrayList<Source>();
        var seen = new IdentityHashMap<SimpleContainer, Boolean>();
        for (ArcaneChest chest : connector.chests()) {
            if (chest.isRemoved()) continue;
            Tier tier = chest.tier();
            SimpleContainer contents = tier == Tier.ENDER
                ? EnderStorage.get(((net.minecraft.server.level.ServerLevel) player.level()).getServer()).inventory(player.getUUID(), chest.channel)
                : chest.local;
            if (seen.put(contents, true) == null) result.add(new Source(contents, tier.capacity()));
        }
        return result;
    }

    boolean refresh() {
        List<Source> current = resolveSources();
        boolean changed = !sources.equals(current);
        if (changed) {
            sources = current;
            var reachable = new IdentityHashMap<SimpleContainer, Boolean>();
            for (Source source : sources) reachable.put(source.inventory(), true);
            snapshots.entrySet().removeIf(entry -> {
                if (reachable.containsKey(entry.getKey())) return false;
                applyGroups(entry.getValue().groups(), -1);
                return true;
            });
        }
        for (Source source : sources) {
            SimpleContainer inventory = source.inventory();
            long revision = ArcaneInventory.revision(inventory);
            Snapshot cached = snapshots.get(inventory);
            if (cached == null || cached.revision() != revision || cached.capacity() != source.capacity()) {
                List<Group> updated = summarize(source);
                applyGroups(updated, 1);
                if (cached != null) applyGroups(cached.groups(), -1);
                snapshots.put(inventory, new Snapshot(source.capacity(), revision, updated));
                changed = true;
            }
        }
        if (changed) groups = List.copyOf(totals.values());
        return changed;
    }

    private void applyGroups(List<Group> updates, int sign) {
        for (Group group : updates) {
            totals.compute(group.key(), (key, previous) -> {
                long count = (previous == null ? 0 : previous.count()) + sign * group.count();
                return count > 0 ? new Group(key, group.icon(), count) : null;
            });
        }
    }

    List<Group> groups() {
        return groups;
    }

    int inventoryCount() {
        return sources.size();
    }

    private static List<Group> summarize(Source source) {
        Map<Key, Group> items = new LinkedHashMap<>();
        for (int slot = 0; slot < source.capacity(); slot++) {
            ItemStack stack = source.inventory().getItem(slot);
            if (stack.isEmpty()) continue;
            Key key = Key.of(stack);
            items.merge(key, new Group(key, copyWithCount(stack, 1), stack.getCount()), NetworkStorage::combine);
        }
        return List.copyOf(items.values());
    }

    private static Group combine(Group left, Group right) {
        return new Group(left.key(), left.icon(), left.count() + right.count());
    }

    static ItemStack copyWithCount(ItemStack stack, int count) {
        if (count <= 0) return ItemStack.EMPTY;
        ItemStack copy = stack.copy();
        copy.setCount(count);
        return copy;
    }

    private static int room(Container inventory, ItemStack present, ItemStack incoming, Key key) {
        int limit = inventory.getMaxStackSize(incoming);
        if (present.isEmpty()) return Math.max(0, limit);
        if (!present.is(incoming.getItem())
            || !key.equals(Key.of(present))) return 0;
        return Math.max(0, Math.min(limit, inventory.getMaxStackSize(present)) - present.getCount());
    }

    int deposit(ItemStack stack, int requested) {
        if (stack.isEmpty() || requested <= 0) return 0;
        // Re-resolve at the time of mutation. The virtual listing is never an inventory.
        List<Source> current = resolveSources();
        Key key = Key.of(stack);
        int amount = Math.min(stack.getCount(), requested);
        int remaining = amount;
        for (boolean empty : new boolean[]{false, true}) {
            for (Source source : current) {
                remaining -= offer(source.inventory(), source.capacity(), stack, key, remaining, empty);
                if (remaining == 0) return amount;
            }
        }
        return amount - remaining;
    }

    ItemStack withdraw(Group item, int requested) {
        ItemStack result = ItemStack.EMPTY;
        int remaining = requested;
        for (Source source : resolveSources()) {
            for (int slot = 0; slot < source.capacity() && remaining > 0; slot++) {
                ItemStack stack = source.inventory().getItem(slot);
                if (stack.isEmpty() || !stack.is(item.icon().getItem()) || !item.key().equals(Key.of(stack))) continue;
                ItemStack part = source.inventory().removeItem(slot, remaining);
                if (part.isEmpty()) continue;
                if (result.isEmpty()) result = part;
                else result.grow(part.getCount());
                remaining -= part.getCount();
            }
            if (remaining <= 0) break;
        }
        return result;
    }

    int shiftWithdrawToPlayer(Group item, int entryCount) {
        Inventory inventory = player.getInventory();
        // StackPack supplies the current per-item limit, including non-stackable items.
        // Virtual entries are pages of a group, so even its last entry can fill one stack.
        int requested = ModList.get().isLoaded("stackpack") ? inventory.getMaxStackSize(item.icon()) : entryCount;
        return withdrawTo(item, requested, inventory, inventory.getNonEquipmentItems().size());
    }

    int withdrawTo(Group item, int requested, Container target, int slots) {
        int space = availableSpace(target, slots, item.icon(), item.key(), requested);
        if (space == 0) return 0;
        ItemStack taken = withdraw(item, space);
        if (taken.isEmpty()) return 0;
        int count = taken.getCount();
        int inserted = store(target, slots, taken);
        if (inserted < count) {
            // Hook-modified destinations may accept less than the computed amount.
            ItemStack leftover = copyWithCount(taken, count - inserted);
            int returned = deposit(leftover, leftover.getCount());
            leftover.shrink(returned);
            if (!leftover.isEmpty()) player.getInventory().placeItemBackInInventory(leftover);
        }
        return inserted;
    }

    static int availableSpace(Container target, int slots, ItemStack stack, Key key, int requested) {
        int space = 0;
        for (int slot = 0; slot < slots && space < requested; slot++) {
            if (target.canPlaceItem(slot, stack)) {
                int room = room(target, target.getItem(slot), stack, key);
                space += Math.min(requested - space, room);
            }
        }
        return space;
    }

    static int store(Container target, int slots, ItemStack stack) {
        if (stack.isEmpty()) return 0;
        Key key = Key.of(stack);
        int count = stack.getCount();
        int inserted = offer(target, slots, stack, key, count, false);
        inserted += offer(target, slots, stack, key, count - inserted, true);
        if (inserted > 0) target.setChanged();
        return inserted;
    }

    private static int offer(Container inventory, int slots, ItemStack incoming, Key key,
                             int requested, boolean empty) {
        if (requested <= 0) return 0;
        int remaining = requested;
        for (int slot = 0; slot < slots && remaining > 0; slot++) {
            ItemStack present = inventory.getItem(slot);
            if (present.isEmpty() != empty || !inventory.canPlaceItem(slot, incoming)) continue;
            int count = Math.min(remaining, room(inventory, present, incoming, key));
            if (count <= 0) continue;
            if (empty) {
                inventory.setItem(slot, copyWithCount(incoming, count));
                remaining -= Math.min(count, inventory.getItem(slot).getCount());
            } else {
                present.grow(count);
                inventory.setChanged();
                remaining -= count;
            }
        }
        return requested - remaining;
    }
}
