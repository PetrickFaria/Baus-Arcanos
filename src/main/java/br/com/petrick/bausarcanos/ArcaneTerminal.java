package br.com.petrick.bausarcanos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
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

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server) {
            var support = worldPosition.relative(getBlockState().getValue(ArcaneTerminalBlock.FACING).getOpposite());
            var connector = ArcaneMod.CONNECTOR_BLOCK.get();
            if (server.hasChunkAt(support) && server.getBlockState(support).is(connector)) {
                server.scheduleTick(support, connector, 1);
            }
        }
    }

    ArcaneInventory grid(UUID owner) {
        return grids.computeIfAbsent(owner, ignored -> {
            return new ArcaneInventory(TerminalCraftingGrid.SIZE, this::setChanged);
        });
    }

    boolean ownsGrid(UUID owner, ArcaneInventory grid) {
        return grids.get(owner) == grid;
    }

    void discardEmpty(UUID owner, ArcaneInventory inventory) {
        if (inventory.isEmpty()) grids.remove(owner, inventory);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        var saved = output.childrenList(GRIDS);
        grids.forEach((owner, inventory) -> {
            if (inventory.isEmpty()) return;
            var entry = saved.addChild();
            entry.store(OWNER, UUIDUtil.CODEC, owner);
            ArcaneInventory.save(inventory, entry);
        });
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        grids.clear();
        for (ValueInput entry : input.childrenListOrEmpty(GRIDS)) {
            entry.read(OWNER, UUIDUtil.CODEC).ifPresent(owner -> ArcaneInventory.load(grid(owner), entry));
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel server) dropIngredients(server);
        super.preRemoveSideEffects(pos, state);
    }

    void dropIngredients(ServerLevel level) {
        // Detach all inventories before spawning drops. A menu still open during
        // the removal can only see the emptied inventory it previously held.
        var contents = new ArrayList<>(grids.values());
        grids.clear();
        boolean drops = level.getGameRules().get(GameRules.BLOCK_DROPS);
        for (var inventory : contents) {
            if (drops) Containers.dropContents(level, worldPosition, inventory);
            inventory.clearContent();
        }
    }
}
