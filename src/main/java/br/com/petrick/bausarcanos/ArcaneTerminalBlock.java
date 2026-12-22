package br.com.petrick.bausarcanos;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.Material;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.NetworkHooks;

final class ArcaneTerminalBlock extends HorizontalDirectionalBlock implements EntityBlock {
    private static final double INSET = 1.16;
    private static final double EDGE = 16 - INSET;
    private static final VoxelShape NORTH = box(INSET, INSET, 14.4, EDGE, EDGE, 16);
    private static final VoxelShape EAST = box(0, INSET, INSET, 1.6, EDGE, EDGE);
    private static final VoxelShape SOUTH = box(INSET, INSET, 0, EDGE, EDGE, 1.6);
    private static final VoxelShape WEST = box(14.4, INSET, INSET, 16, EDGE, EDGE);

    ArcaneTerminalBlock() {
        super(Properties.of(Material.METAL).strength(2).sound(SoundType.METAL).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        if (!face.getAxis().isHorizontal()) return null;
        BlockState state = defaultBlockState().setValue(FACING, face);
        return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction face = state.getValue(FACING);
        BlockState support = level.getBlockState(pos.relative(face.getOpposite()));
        return support.is(ArcaneMod.CONNECTOR_BLOCK.get()) && support.getValue(FACING) == face;
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
                                  LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction == state.getValue(FACING).getOpposite() && !canSurvive(state, level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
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
            default -> NORTH;
        };
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ArcaneTerminal(pos, state);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!state.is(next.getBlock()) && level instanceof ServerLevel server
            && level.getBlockEntity(pos) instanceof ArcaneTerminal terminal) {
            terminal.dropIngredients(server);
        }
        super.onRemove(state, level, pos, next, moving);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer) {
            BlockPos support = pos.relative(state.getValue(FACING).getOpposite());
            if (level.hasChunkAt(support) && canSurvive(state, level, pos)
                && level.getBlockEntity(support) instanceof ArcaneConnector connector
                && level.getBlockEntity(pos) instanceof ArcaneTerminal terminal) {
                NetworkHooks.openScreen(serverPlayer, new SimpleMenuProvider(
                    (id, inv, ignored) -> new ArcaneTerminalMenu(id, inv, terminal, connector),
                    Component.translatable("block.bausarcanos.central_arcana")), pos);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
