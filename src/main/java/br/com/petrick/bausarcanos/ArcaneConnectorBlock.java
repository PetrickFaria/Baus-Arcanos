package br.com.petrick.bausarcanos;

import com.mojang.serialization.MapCodec;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

final class ArcaneConnectorBlock extends BaseEntityBlock {
    static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    private static final Map<Direction, BooleanProperty> MOUNTS = Map.of(
        Direction.NORTH, BooleanProperty.create("mounted_north"),
        Direction.EAST, BooleanProperty.create("mounted_east"),
        Direction.SOUTH, BooleanProperty.create("mounted_south"),
        Direction.WEST, BooleanProperty.create("mounted_west"),
        Direction.UP, BooleanProperty.create("mounted_up"),
        Direction.DOWN, BooleanProperty.create("mounted_down"));

    private static final double CORNER_SIZE = 2.125;
    private static final double INFILL_MIN = 2.5;
    private static final double INFILL_MAX = 13.5;
    private static final double INFILL_DEPTH = 0.89;
    private static final VoxelShape CORNER_OCCLUSION = cornerOcclusion();
    private static final Map<Direction, VoxelShape> INFILL_OCCLUSION = Map.of(
        Direction.NORTH, box(INFILL_MIN, INFILL_MIN, 0, INFILL_MAX, INFILL_MAX, INFILL_DEPTH),
        Direction.EAST, box(16 - INFILL_DEPTH, INFILL_MIN, INFILL_MIN, 16, INFILL_MAX, INFILL_MAX),
        Direction.SOUTH, box(INFILL_MIN, INFILL_MIN, 16 - INFILL_DEPTH, INFILL_MAX, INFILL_MAX, 16),
        Direction.WEST, box(0, INFILL_MIN, INFILL_MIN, INFILL_DEPTH, INFILL_MAX, INFILL_MAX),
        Direction.UP, box(INFILL_MIN, 16 - INFILL_DEPTH, INFILL_MIN, INFILL_MAX, 16, INFILL_MAX),
        Direction.DOWN, box(INFILL_MIN, 0, INFILL_MIN, INFILL_MAX, INFILL_DEPTH, INFILL_MAX));

    private static final MapCodec<ArcaneConnectorBlock> CODEC = simpleCodec(ArcaneConnectorBlock::new);

    @Override
    protected MapCodec<ArcaneConnectorBlock> codec() {
        return CODEC;
    }

    ArcaneConnectorBlock(Properties properties) {
        super(properties);
        BlockState state = stateDefinition.any().setValue(FACING, Direction.NORTH);
        for (var mount : MOUNTS.values()) state = state.setValue(mount, false);
        registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
        for (Direction face : Direction.values()) builder.add(MOUNTS.get(face));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        BlockState rotated = state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
        for (Direction face : Direction.values()) {
            rotated = rotated.setValue(MOUNTS.get(rotation.rotate(face)), mounted(state, face));
        }
        return rotated;
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        BlockState mirrored = state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
        for (Direction face : Direction.values()) {
            mirrored = mirrored.setValue(MOUNTS.get(mirror.mirror(face)), mounted(state, face));
        }
        return mirrored;
    }

    static boolean mounted(BlockState state, Direction face) {
        return state.getValue(MOUNTS.get(face));
    }

    private static VoxelShape cornerOcclusion() {
        VoxelShape shape = Shapes.empty();
        double[] starts = {0, 16 - CORNER_SIZE};
        for (double x : starts) {
            for (double y : starts) {
                for (double z : starts) {
                    shape = Shapes.or(shape, box(x, y, z, x + CORNER_SIZE, y + CORNER_SIZE, z + CORNER_SIZE));
                }
            }
        }
        return shape;
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state) {
        // Only the corner cubes and a mounted infill reach the block boundary.
        // The inset frame and panels leave room to see the neighboring block's face.
        VoxelShape shape = CORNER_OCCLUSION;
        for (Direction face : Direction.values()) {
            if (mounted(state, face)) shape = Shapes.or(shape, INFILL_OCCLUSION.get(face));
        }
        return shape;
    }

    @Override
    protected int getLightBlock(BlockState state) {
        // Keep the connector's previous light attenuation independent of face culling.
        return 15;
    }

    static boolean hasTerminal(LevelReader level, BlockPos pos) {
        for (Direction face : Direction.values()) {
            BlockPos neighbor = pos.relative(face);
            if (level.hasChunkAt(neighbor) && isMountedTerminal(level.getBlockState(neighbor), face)) return true;
        }
        return false;
    }

    private static boolean isMountedTerminal(BlockState state, Direction face) {
        return state.is(ArcaneMod.TERMINAL_BLOCK.get()) && state.getValue(ArcaneTerminalBlock.FACING) == face;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction face, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        return state.setValue(MOUNTS.get(face), isMountedTerminal(neighbor, face));
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        // Reconcile old saves and terminals loaded separately across chunk boundaries.
        BlockState updated = state;
        for (Direction face : Direction.values()) {
            BlockPos neighbor = pos.relative(face);
            if (level.hasChunkAt(neighbor)) {
                updated = updated.setValue(MOUNTS.get(face), isMountedTerminal(level.getBlockState(neighbor), face));
            }
        }
        if (updated != state) level.setBlock(pos, updated, Block.UPDATE_CLIENTS);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ArcaneConnector(pos, state);
    }
}
