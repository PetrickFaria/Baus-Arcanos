package br.com.petrick.bausarcanos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundPlaceGhostRecipePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.inventory.RecipeBookType;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;

final class ArcaneTerminalMenu extends RecipeBookMenu<CraftingContainer> {
    static final int COLUMNS = 9;
    static final int ROWS = 5;
    static final int VISIBLE = COLUMNS * ROWS;
    static final int SLOT_DISPLAY_LIMIT = 999;
    static final int GRID_X = 16;
    static final int GRID_Y = 43;
    static final int CRAFT_X = 52;
    static final int CRAFT_Y = 151;
    static final int RESULT_X = 145;
    static final int RESULT_Y = 169;
    static final int INVENTORY_Y = 221;
    static final int HOTBAR_Y = 279;
    static final int HEIGHT = 301;
    static final int RESULT_SLOT = 0;
    static final int CRAFT_START = 1;
    static final int PLAYER_START = 10;
    static final int CLEAR_BUTTON = 1;
    static final int QUERY_LIMIT = 48;
    static final int ID_ASC = 0;
    static final int ID_DESC = 1;
    static final int COUNT_DESC = 2;
    static final int COUNT_ASC = 3;

    record Entry(NetworkStorage.Group group, int count) {}

    private final Inventory inventory;
    private final BlockPos pos;
    private final ArcaneConnector connector;
    private final NetworkStorage storage;
    private final CraftingContainer craft = new CraftingContainer(this, 3, 3);
    private final ResultContainer result = new ResultContainer();
    private boolean bulkCraft;
    private boolean bulkTransfer;
    private boolean closing;
    private boolean bookOpen;
    private boolean stockDirty = true;
    private int[] clientStock = new int[0];

    private String query = "";
    private Set<Integer> localizedMatches = Set.of();
    private int sort = ID_ASC;
    private List<NetworkStorage.Group> ordered = List.of();
    private List<Entry> page = List.of();
    private long maxRow;
    private long row;
    private long requestedRow;
    private long revision;
    private long sentRevision;
    private int knownInventoryCount = -1;
    private boolean filterDirty = true;
    private boolean pageDirty = true;

    static ArcaneTerminalMenu client(int id, Inventory inventory, FriendlyByteBuf buffer) {
        return new ArcaneTerminalMenu(id, inventory, buffer.readBlockPos(), null);
    }

    ArcaneTerminalMenu(int id, Inventory inventory, BlockPos pos, ArcaneConnector connector) {
        super(ArcaneMod.TERMINAL_MENU.get(), id);
        this.pos = pos.immutable();
        this.inventory = inventory;
        this.connector = connector;
        this.storage = connector == null ? null : new NetworkStorage(connector, inventory.player);
        addSlot(new ResultSlot(inventory.player, craft, result, 0, RESULT_X, RESULT_Y));
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) addSlot(new Slot(craft, r * 3 + c, CRAFT_X + c * 18, CRAFT_Y + r * 18));
        }
        // Crafting and player slots use vanilla interactions. Network entries are records.
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < COLUMNS; c++) {
                addSlot(new Slot(inventory, COLUMNS + r * COLUMNS + c,
                    GRID_X + c * 18, INVENTORY_Y + r * 18));
            }
        }
        for (int c = 0; c < COLUMNS; c++) {
            addSlot(new Slot(inventory, c, GRID_X + c * 18, HOTBAR_Y));
        }
    }

    @Override
    public boolean stillValid(Player player) {
        if (player != inventory.player) return false;
        if (connector == null) return player.level.isClientSide;
        BlockPos anchor = connector.getBlockPos();
        if (connector.isRemoved() || player.distanceToSqr(pos.getX()+0.5, pos.getY()+0.5, pos.getZ()+0.5) > 64
            || !player.level.hasChunkAt(pos) || !player.level.hasChunkAt(anchor)
            || player.level.getBlockEntity(anchor) != connector) return false;
        BlockState state = player.level.getBlockState(pos);
        return state.is(ArcaneMod.TERMINAL_BLOCK.get())
            && pos.relative(state.getValue(ArcaneTerminalBlock.FACING).getOpposite()).equals(anchor)
            && state.canSurvive(player.level, pos);
    }

    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        if (!stillValid(player)) return;
        if (storage != null && slot == RESULT_SLOT && type == ClickType.QUICK_MOVE) {
            // Vanilla repeats quickMoveStack until a recipe or the destination runs out.
            // Recompute the result every time, but send one update for the whole click.
            bulkTransfer = true;
            try {
                super.clicked(slot, button, type, player);
            } finally {
                bulkTransfer = false;
                broadcastChanges();
            }
        } else {
            super.clicked(slot, button, type, player);
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (storage == null || !stillValid(player) || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.mayPickup(player) || !slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        if (index == RESULT_SLOT) return quickCraft(player, slot);
        int inserted = index < PLAYER_START
            ? NetworkStorage.store(inventory, inventory.items.size(), stack)
            : storage.deposit(stack, stack.getCount());
        if (inserted == 0) return ItemStack.EMPTY;
        ItemStack moved = NetworkStorage.copyWithCount(stack, inserted);
        int remaining = stack.getCount()-inserted;
        if (index < PLAYER_START) slot.set(NetworkStorage.copyWithCount(stack, remaining));
        else {
            stack.shrink(inserted);
            if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
            else slot.setChanged();
        }
        slot.onTake(player, moved);
        broadcastChanges();
        return moved;
    }

    private ItemStack quickCraft(Player player, Slot slot) {
        ItemStack output = slot.getItem().copy();
        int count = output.getCount();
        if (NetworkStorage.availableSpace(inventory, inventory.items.size(), output, NetworkStorage.Key.of(output), count) < count) {
            return ItemStack.EMPTY;
        }
        int inserted = NetworkStorage.store(inventory, inventory.items.size(), output);
        if (inserted <= 0) return ItemStack.EMPTY;
        slot.remove(count);
        inBatch(() -> slot.onTake(player, output));
        if (inserted < count) {
            ItemStack overflow = NetworkStorage.copyWithCount(output, count-inserted);
            overflow.shrink(storage.deposit(overflow, overflow.getCount()));
            if (!overflow.isEmpty()) inventory.placeItemBackInInventory(overflow);
        }
        broadcastChanges();
        return output;
    }

    @Override
    public void slotsChanged(Container container) {
        if (container != craft || storage == null || bulkCraft || closing) return;
        Player player = inventory.player;
        var recipe = player.level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, craft, player.level);
        ItemStack output = ItemStack.EMPTY;
        result.setRecipeUsed(null);
        if (recipe.isPresent()) {
            CraftingRecipe match = recipe.get();
            boolean allowed = player instanceof ServerPlayer server
                ? result.setRecipeUsed(player.level, server, match)
                : !player.level.getGameRules().getBoolean(GameRules.RULE_LIMITED_CRAFTING) || match.isSpecial();
            if (allowed) {
                result.setRecipeUsed(match);
                output = match.assemble(craft);
            }
        }
        result.setItem(0, output);
        if (!bulkTransfer && player instanceof ServerPlayer server
            && server.connection != null && server.containerMenu == this) {
            setRemoteSlot(RESULT_SLOT, output);
            server.connection.send(new ClientboundContainerSetSlotPacket(containerId, incrementStateId(), RESULT_SLOT, output));
        }
    }

    private void inBatch(Runnable mutation) {
        bulkCraft = true;
        try {
            mutation.run();
        } finally {
            bulkCraft = false;
            slotsChanged(craft);
        }
    }

    private void returnGrid() { returnGrid(true); }

    private void returnGrid(boolean toNetwork) {
        for (int i = 0; i < craft.getContainerSize(); i++) {
            ItemStack stack = craft.getItem(i);
            if (stack.isEmpty()) continue;
            ItemStack remainder = stack.copy();
            if (toNetwork) remainder.shrink(storage.deposit(remainder, remainder.getCount()));
            remainder.shrink(NetworkStorage.store(inventory, inventory.items.size(), remainder));
            craft.setItem(i, remainder.isEmpty() ? ItemStack.EMPTY : remainder);
        }
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (button != CLEAR_BUTTON || storage == null || !stillValid(player)) return false;
        inBatch(this::returnGrid);
        broadcastChanges();
        return true;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        closing = true;
        if (storage != null) {
            if (player.isAlive() && (!(player instanceof ServerPlayer server) || !server.hasDisconnected())) {
                returnGrid(stillValid(player));
            }
            clearContainer(player, craft);
        }
        result.clearContent();
    }

    @Override
    public void handlePlacement(boolean all, Recipe<?> recipe, ServerPlayer player) {
        if (!(recipe instanceof CraftingRecipe crafting) || storage == null || !stillValid(player)
            || !player.getRecipeBook().contains(crafting)) return;
        if (!placeRecipe(crafting, all) && player.connection != null) {
            player.connection.send(new ClientboundPlaceGhostRecipePacket(containerId, crafting));
        }
    }

    boolean placeRecipe(CraftingRecipe recipe, boolean all) {
        boolean placed;
        bulkCraft = true;
        try {
            placed = TerminalRecipes.place(recipe, all, inventory, craft, storage, this::returnGrid);
            filterDirty = true;
            stockDirty = true;
        } finally {
            bulkCraft = false;
            slotsChanged(craft);
        }
        broadcastChanges();
        return placed;
    }

    @Override public void fillCraftSlotsStackedContents(StackedContents contents) {
        craft.fillStackedContents(contents);
        if (storage == null) TerminalRecipes.accountStock(contents, clientStock);
    }

    @Override public void clearCraftingContent() { craft.clearContent(); result.clearContent(); }
    @Override public boolean recipeMatches(Recipe<? super CraftingContainer> recipe) {
        return recipe.matches(craft, inventory.player.level);
    }
    @Override public int getResultSlotIndex() { return RESULT_SLOT; }
    @Override public int getGridWidth() { return 3; }
    @Override public int getGridHeight() { return 3; }
    @Override public int getSize() { return PLAYER_START; }
    @Override public RecipeBookType getRecipeBookType() { return RecipeBookType.CRAFTING; }
    @Override public boolean shouldMoveToInventory(int slot) { return slot != RESULT_SLOT; }
    @Override public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.container != result && super.canTakeItemForPickAll(stack, slot);
    }

    void setBookOpen(Player player, boolean open) {
        if (storage == null || !stillValid(player)) return;
        if (bookOpen != open) {
            bookOpen = open;
            stockDirty = true;
        }
        if (bookOpen) broadcastChanges();
    }

    void receiveStock(int[] counts) { clientStock = counts; }

    void setView(Player player, String text, int order, long offset, int[] localIds) {
        if (storage == null || !stillValid(player) || text.length() > QUERY_LIMIT
            || order < ID_ASC || order > COUNT_ASC || offset < 0
            || localIds.length > TerminalPackets.LOCALIZED_LIMIT) return;
        String normalized = text.strip().toLowerCase(Locale.ROOT);
        // Client translations are only a display filter, never a source of items or counts.
        Set<Integer> matches = Arrays.stream(localIds).filter(id -> id >= 0).boxed()
            .collect(Collectors.toUnmodifiableSet());
        if (!query.equals(normalized) || order != sort || !matches.equals(localizedMatches)) {
            query = normalized;
            localizedMatches = matches;
            sort = order;
            filterDirty = true;
        }
        requestedRow = offset;
        pageDirty = true;
        broadcastChanges();
    }

    void clickVirtual(Player player, long expectedRevision, int index, int button, boolean shift) {
        if (storage == null || !stillValid(player) || revision != expectedRevision
            || index < 0 || index >= VISIBLE || button < 0 || button > 1) return;
        ItemStack carried = getCarried();
        if (!carried.isEmpty() && !shift) {
            int inserted = storage.deposit(carried, button == 1 ? 1 : carried.getCount());
            if (inserted != 0) {
                carried.shrink(inserted);
                if (carried.isEmpty()) setCarried(ItemStack.EMPTY);
            }
        } else if (index < page.size() && carried.isEmpty()) {
            Entry entry = page.get(index);
            if (shift && button == 1) {
                inBatch(() -> storage.withdrawTo(entry.group(), entry.count(), craft, craft.getContainerSize()));
            } else if (shift) storage.withdrawToPlayer(entry.group(), entry.count());
            else {
                int stack = Math.min(entry.count(), entry.group().icon().getMaxStackSize());
                int requested = button == 1 ? (stack + 1) / 2 : stack;
                setCarried(storage.withdraw(entry.group(), requested));
            }
        }
        broadcastChanges();
    }

    @Override
    public void broadcastChanges() {
        if (bulkTransfer) return;
        super.broadcastChanges();
        if (storage == null || !stillValid(inventory.player)) return;
        updatePage();
        if (inventory.player instanceof ServerPlayer player && player.connection != null && player.containerMenu == this) {
            if (revision != sentRevision) {
                TerminalPackets.sendPage(player, this);
                sentRevision = revision;
            }
            if (bookOpen && stockDirty) {
                Map<Integer, Integer> stock = TerminalRecipes.stock(storage);
                TerminalPackets.sendStock(player, containerId, stock);
                stockDirty = false;
            }
        }
    }

    boolean updatePage() {
        boolean contentsChanged = storage.refresh();
        if (contentsChanged) stockDirty = true;
        if (contentsChanged || filterDirty) {
            Comparator<NetworkStorage.Group> byId = Comparator.comparing(group -> group.key().id().toString());
            Comparator<NetworkStorage.Group> byCount = Comparator.comparingLong(NetworkStorage.Group::count);
            Comparator<NetworkStorage.Group> ordering = switch (sort) {
                case COUNT_DESC -> byCount.reversed().thenComparing(byId);
                case COUNT_ASC -> byCount.thenComparing(byId);
                case ID_DESC -> byId.reversed();
                default -> byId;
            };
            ordered = storage.groups().stream()
                .filter(group -> query.isEmpty() || group.key().id().toString().contains(query)
                    || localizedMatches.contains(Item.getId(group.icon().getItem()))
                    || group.icon().getHoverName().getString().toLowerCase(Locale.ROOT).contains(query))
                .sorted(ordering).toList();
            pageDirty = true;
            filterDirty = false;
        }
        if (!pageDirty) return false;
        long total = 0;
        for (var group : ordered) total += (group.count() + SLOT_DISPLAY_LIMIT - 1) / SLOT_DISPLAY_LIMIT;
        long newMax = Math.max(0, (total + COLUMNS - 1) / COLUMNS - ROWS);
        long newRow = Math.min(requestedRow, newMax);
        requestedRow = newRow;
        var visible = new ArrayList<Entry>(VISIBLE);
        long skip = newRow * COLUMNS;

        for (var group : ordered) {
            long chunks = (group.count() + SLOT_DISPLAY_LIMIT - 1) / SLOT_DISPLAY_LIMIT;
            if (skip >= chunks) {
                skip -= chunks;
                continue;
            }
            for (long index = skip; index < chunks && visible.size() < VISIBLE; index++) {
                int count = (int) Math.min(SLOT_DISPLAY_LIMIT, group.count() - index * SLOT_DISPLAY_LIMIT);
                visible.add(new Entry(group, count));
            }
            skip = 0;
            if (visible.size() == VISIBLE) break;
        }
        int inventoryCount = storage.inventoryCount();
        boolean changed = newRow != row || newMax != maxRow || inventoryCount != knownInventoryCount
            || !sameDisplay(visible) || revision == 0;
        page = List.copyOf(visible);
        row = newRow;
        maxRow = newMax;
        knownInventoryCount = inventoryCount;
        pageDirty = false;
        if (changed) revision++;
        return changed;
    }

    private boolean sameDisplay(List<Entry> visible) {
        if (visible.size() != page.size()) return false;
        for (int i = 0; i < visible.size(); i++) {
            Entry before = page.get(i);
            Entry after = visible.get(i);
            if (before.count() != after.count() || !before.group().key().equals(after.group().key())) return false;
        }
        return true;
    }

    List<Entry> page() { return page; }
    long revision() { return revision; }
    long row() { return row; }
    long maxRow() { return maxRow; }
    int inventoryCount() { return knownInventoryCount; }
}
