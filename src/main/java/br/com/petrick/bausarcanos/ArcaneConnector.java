package br.com.petrick.bausarcanos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** A connector caches paths to loaded chests and owns no item stacks. */
final class ArcaneConnector extends BlockEntity {
    static final int RANGE = 7;
    private List<ArcaneChest> topology;

    ArcaneConnector(BlockPos pos, BlockState state) {
        super(ArcaneMod.CONNECTOR_ENTITY.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel serverLevel) {
            NetworkTopology.register(serverLevel, this);
            serverLevel.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
        }
    }

    @Override
    public void setRemoved() {
        if (level instanceof ServerLevel serverLevel) NetworkTopology.unregister(serverLevel, this);
        invalidateTopology();
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        if (level instanceof ServerLevel serverLevel) NetworkTopology.unregister(serverLevel, this);
        invalidateTopology();
        super.onChunkUnloaded();
    }

    void invalidateTopology() {
        topology = null;
    }

    boolean inRange(BlockPos pos) {
        return Math.abs(pos.getX() - worldPosition.getX()) <= RANGE
            && Math.abs(pos.getY() - worldPosition.getY()) <= RANGE
            && Math.abs(pos.getZ() - worldPosition.getZ()) <= RANGE;
    }

    List<ArcaneChest> chests() {
        if (!(level instanceof ServerLevel serverLevel) || isRemoved()) return List.of();
        if (topology != null) return topology;
        NetworkTopology.register(serverLevel, this);

        var connected = new ArrayList<ArcaneChest>();
        var visited = new HashSet<BlockPos>();
        var pending = new ArrayDeque<BlockPos>();
        visited.add(worldPosition);
        pending.add(worldPosition);
        while (!pending.isEmpty()) {
            BlockPos pos = pending.removeFirst();
            for (Direction face : Direction.values()) {
                BlockPos next = pos.relative(face);
                if (!inRange(next) || !visited.add(next) || !level.hasChunkAt(next)) continue;
                if (level.getBlockEntity(next) instanceof ArcaneChest chest && !chest.isRemoved()) {
                    connected.add(chest);
                    pending.add(next);
                }
            }
        }
        topology = List.copyOf(connected);
        return topology;
    }
}
