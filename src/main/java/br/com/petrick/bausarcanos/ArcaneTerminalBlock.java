package br.com.petrick.bausarcanos;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

final class ArcaneTerminalBlock extends Block implements EntityBlock {
    static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
    private static final double INSET = 2.5;
    private static final double EDGE = 16 - INSET;
    private static final VoxelShape NORTH = box(INSET, INSET, 14.4, EDGE, EDGE, 16);
    private static final VoxelShape EAST = box(0, INSET, INSET, 1.6, EDGE, EDGE);
    private static final VoxelShape SOUTH = box(INSET, INSET, 0, EDGE, EDGE, 1.6);
    private static final VoxelShape WEST = box(14.4, INSET, INSET, 16, EDGE, EDGE);
    private static final VoxelShape UP = box(INSET, 0, INSET, EDGE, 1.6, EDGE);
    private static final VoxelShape DOWN = box(INSET, 14.4, INSET, EDGE, 16, EDGE);

    private static final MapCodec<ArcaneTerminalBlock> CODEC = simpleCodec(ArcaneTerminalBlock::new);

    @Override
    protected MapCodec<ArcaneTerminalBlock> codec() {
        return CODEC;
    }

    ArcaneTerminalBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        BlockPos pos = context.getClickedPos();
        BlockPos support = pos.relative(face.getOpposite());
        BlockState state = defaultBlockState().setValue(FACING, face);
        return state.canSurvive(context.getLevel(), pos) && !ArcaneConnectorBlock.hasTerminal(context.getLevel(), support)
            ? state : null;
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction face = state.getValue(FACING);
        BlockState support = level.getBlockState(pos.relative(face.getOpposite()));
        return support.is(ArcaneMod.CONNECTOR_BLOCK.get());
    }

    @Override
    public BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks,
                                  BlockPos pos, Direction direction, BlockPos neighborPos,
                                  BlockState neighbor, RandomSource random) {
        if (direction == state.getValue(FACING).getOpposite() && !canSurvive(state, level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case EAST -> EAST;
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            case UP -> UP;
            case DOWN -> DOWN;
            case NORTH -> NORTH;
        };
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ArcaneTerminal(pos, state);
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                            BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer) {
            BlockPos support = pos.relative(state.getValue(FACING).getOpposite());
            if (level.hasChunkAt(support) && canSurvive(state, level, pos)
                && level.getBlockEntity(support) instanceof ArcaneConnector connector
                && level.getBlockEntity(pos) instanceof ArcaneTerminal terminal) {
                serverPlayer.openMenu(new SimpleMenuProvider(
                    (id, inv, ignored) -> new ArcaneTerminalMenu(id, inv, terminal, connector),
                    Component.translatable("block.bausarcanos.central_arcana")), buffer -> buffer.writeBlockPos(pos));
            }
        }
        return InteractionResult.SUCCESS;
    }
}
