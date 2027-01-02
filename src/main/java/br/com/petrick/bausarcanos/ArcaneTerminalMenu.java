package br.com.petrick.bausarcanos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.block.state.BlockState;

final class ArcaneTerminalMenu extends AbstractContainerMenu {
    static final int SLOT_DISPLAY_LIMIT = 999;
    static final int RESULT_SLOT = 0;
    static final int CRAFT_START = 1;
    static final int PLAYER_START = 10;
    static final int QUERY_LIMIT = 48;
    static final int ID_ASC = 0;
    static final int ID_DESC = 1;
    static final int COUNT_DESC = 2;
    static final int COUNT_ASC = 3;

    record Entry(NetworkStorage.Group group, int count) {}

    private final Inventory inventory;
    private final BlockPos pos;
    private final ArcaneConnector connector;
    private final ArcaneTerminal terminal;
    private final NetworkStorage storage;
    private final TerminalCraftingGrid craft;
    private final ResultContainer result = new ResultContainer();
    private boolean bulkCraft;
    private boolean bulkTransfer;
    private boolean closing;

    private String query = "";
    private Set<Integer> localizedMatches = Set.of();
    private int sort = ID_ASC;
    private List<NetworkStorage.Group> ordered = List.of();
    private List<Entry> page = List.of();
    private TerminalLayout viewport = TerminalLayout.STANDARD;
    private TerminalLayout pagedViewport;
    private long maxRow;
    private long row;
    private long requestedRow;
    private long revision;
    private long sentRevision;
    private int knownInventoryCount = -1;
    private boolean filterDirty = true;
    private boolean pageDirty = true;

    static ArcaneTerminalMenu client(int id, Inventory inventory, FriendlyByteBuf buffer) {
        return new ArcaneTerminalMenu(id, inventory, buffer.readBlockPos(), null, null);
    }

    ArcaneTerminalMenu(int id, Inventory inventory, ArcaneTerminal terminal, ArcaneConnector connector) {
        this(id, inventory, terminal.getBlockPos(), terminal, connector);
    }

    private ArcaneTerminalMenu(int id, Inventory inventory, BlockPos pos, ArcaneTerminal terminal,
                               ArcaneConnector connector) {
        super(ArcaneMod.TERMINAL_MENU.get(), id);
        this.pos = pos.immutable();
        this.inventory = inventory;
        this.connector = connector;
        this.terminal = terminal;
        var ingredients = terminal == null ? new ArcaneInventory(TerminalCraftingGrid.SIZE)
            : terminal.grid(inventory.player.getUUID());
        this.craft = new TerminalCraftingGrid(this, ingredients);
        this.storage = connector == null ? null : new NetworkStorage(connector, inventory.player);
        addSlot(new ResultSlot(inventory.player, craft, result, 0, 0, 0));
        for (int i = 0; i < TerminalCraftingGrid.SIZE; i++) addSlot(new Slot(craft, i, 0, 0));
        // Crafting and player slots use vanilla interactions. Network entries are records.
        for (int i = TerminalLayout.PLAYER_COLUMNS; i < 4 * TerminalLayout.PLAYER_COLUMNS; i++) {
            addSlot(new Slot(inventory, i, 0, 0));
        }
        for (int i = 0; i < TerminalLayout.PLAYER_COLUMNS; i++) addSlot(new Slot(inventory, i, 0, 0));
        positionSlots(TerminalLayout.STANDARD);
        if (!craft.isEmpty()) slotsChanged(craft);
    }

    void positionSlots(TerminalLayout layout) {
        Slot resultSlot = getSlot(RESULT_SLOT);
        resultSlot.x = layout.resultX();
        resultSlot.y = layout.resultY();
        for (int i = 0; i < TerminalCraftingGrid.SIZE; i++) {
            Slot slot = getSlot(CRAFT_START + i);
            slot.x = layout.craftX() + i % 3 * TerminalLayout.SLOT;
            slot.y = layout.craftY() + i / 3 * TerminalLayout.SLOT;
        }
        for (int i = 0; i < 3 * TerminalLayout.PLAYER_COLUMNS; i++) {
            Slot slot = getSlot(PLAYER_START + i);
            slot.x = layout.inventoryX() + i % TerminalLayout.PLAYER_COLUMNS * TerminalLayout.SLOT;
            slot.y = layout.inventoryY() + i / TerminalLayout.PLAYER_COLUMNS * TerminalLayout.SLOT;
        }
        for (int i = 0; i < TerminalLayout.PLAYER_COLUMNS; i++) {
            Slot slot = getSlot(PLAYER_START + 3 * TerminalLayout.PLAYER_COLUMNS + i);
            slot.x = layout.inventoryX() + i * TerminalLayout.SLOT;
            slot.y = layout.hotbarY();
        }
    }

    @Override
    public boolean stillValid(Player player) {
        if (closing || player != inventory.player) return false;
        if (connector == null) return player.level().isClientSide();
        BlockPos anchor = connector.getBlockPos();
        if (terminal == null || terminal.isRemoved() || connector.isRemoved()
            || !terminal.ownsGrid(player.getUUID(), craft.inventory()) || player.distanceToSqr(pos.getX()+0.5, pos.getY()+0.5, pos.getZ()+0.5) > 64
            || !player.level().hasChunkAt(pos) || !player.level().hasChunkAt(anchor)
            || player.level().getBlockEntity(pos) != terminal
            || player.level().getBlockEntity(anchor) != connector) return false;
        BlockState state = player.level().getBlockState(pos);
        return state.is(ArcaneMod.TERMINAL_BLOCK.get())
            && pos.relative(state.getValue(ArcaneTerminalBlock.FACING).getOpposite()).equals(anchor)
            && state.canSurvive(player.level(), pos);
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
            ? NetworkStorage.store(inventory, inventory.getNonEquipmentItems().size(), stack)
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
        if (NetworkStorage.availableSpace(inventory, inventory.getNonEquipmentItems().size(), output, NetworkStorage.Key.of(output), count) < count) {
            return ItemStack.EMPTY;
        }
        int inserted = NetworkStorage.store(inventory, inventory.getNonEquipmentItems().size(), output);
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
        if (container != craft || storage == null || bulkCraft || !stillValid(inventory.player)) return;
        Player player = inventory.player;
        if (!(player.level() instanceof ServerLevel level)) return;
        var input = craft.asCraftInput();
        var recipe = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level);
        ItemStack output = ItemStack.EMPTY;
        result.setRecipeUsed(null);
        if (recipe.isPresent()) {
            var match = recipe.get();
            boolean allowed = player instanceof ServerPlayer server
                ? result.setRecipeUsed(server, match)
                : !level.getGameRules().get(GameRules.LIMITED_CRAFTING) || match.value().isSpecial();
            if (allowed) {
                result.setRecipeUsed(match);
                output = match.value().assemble(input, level.registryAccess());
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

    @Override
    public void removed(Player player) {
        closing = true;
        super.removed(player);
        if (terminal != null) terminal.discardEmpty(player.getUUID(), craft.inventory());
        result.clearContent();
    }

    @Override public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.container != result && super.canTakeItemForPickAll(stack, slot);
    }

    void setView(Player player, String text, int order, long offset, int[] localIds, TerminalLayout layout) {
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
        viewport = layout;
        requestedRow = offset;
        pageDirty = true;
        broadcastChanges();
    }

    void clickVirtual(Player player, long expectedRevision, int index, int button, boolean shift) {
        if (storage == null || !stillValid(player) || revision != expectedRevision
            || index < 0 || index >= viewport.capacity() || button < 0 || button > 1) return;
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
            } else if (shift) storage.shiftWithdrawToPlayer(entry.group(), entry.count());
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
        }
    }

    boolean updatePage() {
        boolean contentsChanged = storage.refresh();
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
        long newMax = Math.max(0, (total + viewport.columns() - 1) / viewport.columns() - viewport.rows());
        long newRow = Math.min(requestedRow, newMax);
        requestedRow = newRow;
        int capacity = viewport.capacity();
        var visible = new ArrayList<Entry>(capacity);
        long skip = newRow * viewport.columns();

        for (var group : ordered) {
            long chunks = (group.count() + SLOT_DISPLAY_LIMIT - 1) / SLOT_DISPLAY_LIMIT;
            if (skip >= chunks) {
                skip -= chunks;
                continue;
            }
            for (long index = skip; index < chunks && visible.size() < capacity; index++) {
                int count = (int) Math.min(SLOT_DISPLAY_LIMIT, group.count() - index * SLOT_DISPLAY_LIMIT);
                visible.add(new Entry(group, count));
            }
            skip = 0;
            if (visible.size() == capacity) break;
        }
        int inventoryCount = storage.inventoryCount();
        boolean changed = !viewport.equals(pagedViewport) || newRow != row || newMax != maxRow || inventoryCount != knownInventoryCount
            || !sameDisplay(visible) || revision == 0;
        page = List.copyOf(visible);
        pagedViewport = viewport;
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
            if (before.count() != after.count() || before.group().count() != after.group().count()
                || !before.group().key().equals(after.group().key())) return false;
        }
        return true;
    }

    List<Entry> page() { return page; }
    long revision() { return revision; }
    long row() { return row; }
    long maxRow() { return maxRow; }
    TerminalLayout viewport() { return viewport; }
    int inventoryCount() { return knownInventoryCount; }
}
