package br.com.petrick.bausarcanos;

import java.util.Map;
import java.util.TreeMap;
import java.util.stream.IntStream;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.recipebook.PlaceRecipe;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;

/** Recipe-book placement uses Minecraft's matcher and grid layout. */
final class TerminalRecipes {
    // A compact recipe-book hint is enough to decide availability for a 3×3 recipe.
    static final int STOCK_LIMIT = 8192;
    private static final int COUNT_LIMIT = Integer.MAX_VALUE / 16;

    private TerminalRecipes() {}

    private static boolean unmodified(ItemStack stack, NetworkStorage.Key key) {
        return !stack.isEmpty() && !stack.hasTag() && key.equals(NetworkStorage.Key.of(new ItemStack(stack.getItem())));
    }

    private static boolean unmodified(ItemStack stack) {
        return !stack.isEmpty() && !stack.hasTag() && unmodified(stack, NetworkStorage.Key.of(stack));
    }

    static Map<Integer, Integer> stock(NetworkStorage storage) {
        Map<Integer, Integer> counts = new TreeMap<>();
        for (NetworkStorage.Group group : storage.groups()) {
            if (unmodified(group.icon(), group.key())) {
                int id = StackedContents.getStackingIndex(group.icon());
                counts.merge(id, (int) Math.min(COUNT_LIMIT, group.count()), TerminalRecipes::addCount);
            }
        }
        return counts;
    }

    private static int addCount(int a, int b) {
        return (int) Math.min(COUNT_LIMIT, (long) a + b);
    }

    private static void account(StackedContents contents, int id, int count) {
        contents.contents.put(id, addCount(contents.contents.get(id), count));
    }

    static void accountStock(StackedContents contents, int[] counts) {
        for (int i = 0; i < counts.length; i += 2) account(contents, counts[i], counts[i + 1]);
    }

    private static void accountPlain(StackedContents contents, Container container, int capacity) {
        for (int i = 0; i < capacity; i++) {
            ItemStack stack = container.getItem(i);
            if (unmodified(stack)) account(contents, StackedContents.getStackingIndex(stack), stack.getCount());
        }
    }

    private static StackedContents available(Inventory inventory, CraftingContainer grid, NetworkStorage storage) {
        var contents = new StackedContents();
        accountPlain(contents, inventory, inventory.items.size());
        accountPlain(contents, grid, grid.getContainerSize());
        stock(storage).forEach((id, count) -> account(contents, id, count));
        return contents;
    }

    static boolean place(CraftingRecipe recipe, boolean all, Inventory inventory, CraftingContainer grid,
                         NetworkStorage storage, Runnable returnGrid) {
        if (recipe.isSpecial() || recipe.getIngredients().isEmpty() || !recipe.canCraftInDimensions(3, 3)
            || recipe.getIngredients().stream().anyMatch(ingredient -> !ingredient.isEmpty() && !ingredient.isSimple())) {
            // Recipes with custom matching remain usable by placing their exact stacks manually.
            return false;
        }
        storage.refresh();
        if (!available(inventory, grid, storage).canCraft(recipe, null)) return false;

        int target = 1;
        if (!all && recipe.matches(grid, inventory.player.level)) {
            int min = IntStream.range(0, grid.getContainerSize()).mapToObj(grid::getItem)
                .filter(stack -> !stack.isEmpty()).mapToInt(ItemStack::getCount).min().orElse(0);
            target = min < grid.getMaxStackSize() ? min+1 : min;
        }

        returnGrid.run();
        if (!grid.isEmpty()) return false;

        storage.refresh();
        StackedContents source = available(inventory, grid, storage);
        var selection = new IntArrayList();
        int maximum = source.getBiggestCraftableStack(recipe, grid.getMaxStackSize(), null);
        if (maximum == 0) return false;
        int count = all ? maximum : Math.min(maximum, target);
        if (!source.canCraft(recipe, selection, count)) return false;
        for (int id : selection) {
            if (id != 0) count = Math.min(count, StackedContents.fromStackingIndex(id).getMaxStackSize());
        }
        if (count <= 0) return false;

        int[] layout = new int[9];
        PlaceRecipe<Integer> layoutReader = (ids, slot, amount, row, col) -> layout[slot-1] = ids.next();
        layoutReader.placeRecipe(3, 3, 0, recipe, selection.iterator(), count);

        // Debit actual slots on the server. Even if a hook altered availability,
        // the grid receives only the real stacks that were removed.
        for (int cell = 0; cell < layout.length; cell++) {
            if (layout[cell] == 0) continue;
            ItemStack desired = StackedContents.fromStackingIndex(layout[cell]);
            ItemStack taken = take(inventory, storage, desired, count);
            if (!taken.isEmpty()) grid.setItem(cell, taken);
        }
        return recipe.matches(grid, inventory.player.level);
    }

    private static ItemStack take(Inventory inventory, NetworkStorage storage, ItemStack desired, int count) {
        Item item = desired.getItem();
        ItemStack result = ItemStack.EMPTY;
        int remaining = count;
        for (int i = 0; i < inventory.items.size() && remaining > 0; i++) {
            ItemStack present = inventory.getItem(i);
            if (present.isEmpty() || !present.is(item) || !unmodified(present)) continue;
            ItemStack added = inventory.removeItem(i, remaining);
            if (added.isEmpty()) continue;
            if (result.isEmpty()) result = added;
            else result.grow(added.getCount());
            remaining -= added.getCount();
        }
        if (remaining > 0) {
            var group = new NetworkStorage.Group(NetworkStorage.Key.of(desired), desired, remaining);
            ItemStack added = storage.withdraw(group, remaining);
            if (result.isEmpty()) result = added;
            else if (!added.isEmpty()) result.grow(added.getCount());
        }
        if (!result.isEmpty()) inventory.setChanged();
        return result;
    }
}
