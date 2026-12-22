package br.com.petrick.bausarcanos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Owns the private crafting grids for one physical Arcane Terminal. */
final class ArcaneTerminal extends BlockEntity {
    private static final String GRIDS = "CraftingGrids";
    private static final String OWNER = "Owner";
    private final Map<UUID, ArcaneInventory> grids = new HashMap<>();

    ArcaneTerminal(BlockPos pos, BlockState state) {
        super(ArcaneMod.TERMINAL_ENTITY.get(), pos, state);
    }

    ArcaneInventory grid(UUID owner) {
        return grids.computeIfAbsent(owner, ignored -> {
            var inventory = new ArcaneInventory(TerminalCraftingGrid.SIZE);
            inventory.addListener(changed -> setChanged());
            return inventory;
        });
    }

    boolean ownsGrid(UUID owner, ArcaneInventory grid) {
        return grids.get(owner) == grid;
    }

    void discardEmpty(UUID owner, ArcaneInventory inventory) {
        if (inventory.isEmpty()) grids.remove(owner, inventory);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        var saved = new ListTag();
        grids.forEach((owner, inventory) -> {
            if (inventory.isEmpty()) return;
            var entry = new CompoundTag();
            entry.putUUID(OWNER, owner);
            ArcaneInventory.save(inventory, entry);
            saved.add(entry);
        });
        tag.put(GRIDS, saved);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        grids.clear();
        ListTag saved = tag.getList(GRIDS, Tag.TAG_COMPOUND);
        for (int i = 0; i < saved.size(); i++) {
            CompoundTag entry = saved.getCompound(i);
            if (entry.hasUUID(OWNER)) ArcaneInventory.load(grid(entry.getUUID(OWNER)), entry);
        }
    }

    void dropIngredients(ServerLevel level) {
        // Detach all inventories before spawning drops. A menu still open during
        // the removal can only see the emptied inventory it previously held.
        var contents = new ArrayList<>(grids.values());
        grids.clear();
        boolean drops = level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS);
        for (var inventory : contents) {
            if (drops) Containers.dropContents(level, worldPosition, inventory);
            inventory.clearContent();
        }
    }
}
