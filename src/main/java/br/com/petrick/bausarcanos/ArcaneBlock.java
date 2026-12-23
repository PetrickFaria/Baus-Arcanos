package br.com.petrick.bausarcanos;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.storage.loot.LootParams;
import java.util.List;
public class ArcaneBlock extends BaseEntityBlock {
 public static final EnumProperty<Direction> FACING=HorizontalDirectionalBlock.FACING;
 public static final EnumProperty<Tier> TIER=EnumProperty.create("tier",Tier.class);
 private static final VoxelShape SHAPE=Block.box(1,0,1,15,15,15);
 private static final MapCodec<ArcaneBlock> CODEC = RecordCodecBuilder.mapCodec(builder -> builder.group(
     StringRepresentable.fromEnum(Tier::values).fieldOf("tier").forGetter(block -> block.defaultBlockState().getValue(TIER)),
     propertiesCodec()).apply(builder, ArcaneBlock::new));
 @Override
 protected MapCodec<ArcaneBlock> codec() { return CODEC; }
 public ArcaneBlock(Tier tier, Properties properties) {
  super(properties);
  registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(TIER, tier));
 }
 protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACING,TIER);}
 public BlockState getStateForPlacement(BlockPlaceContext c){return defaultBlockState().setValue(FACING,c.getHorizontalDirection().getOpposite());}
 public BlockState rotate(BlockState s,Rotation r){return s.setValue(FACING,r.rotate(s.getValue(FACING)));}
 public BlockState mirror(BlockState s,Mirror m){return s.rotate(m.getRotation(s.getValue(FACING)));}
 public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){return SHAPE;}
 public RenderShape getRenderShape(BlockState s){return RenderShape.INVISIBLE;}
 public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new ArcaneChest(p,s);}
 public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l,BlockState s,BlockEntityType<T> t){return createTickerHelper(t,ArcaneMod.CHEST.get(),ArcaneChest::tick);}
 public InteractionResult useWithoutItem(BlockState s,Level l,BlockPos pos,Player p,BlockHitResult hit){
  if(!l.isClientSide()&&p instanceof ServerPlayer sp&&l.getBlockEntity(pos) instanceof ArcaneChest chest){
   if(l.getBlockState(pos.above()).isRedstoneConductor(l,pos.above()))return InteractionResult.CONSUME;
   sp.openMenu(chest,b->{b.writeBlockPos(pos);b.writeInt(chest.tier().ordinal());b.writeInt(chest.channel);});
  }return InteractionResult.SUCCESS;
 }
 @Override
 public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
  super.onPlace(state, level, pos, old, moving);
  if (state.getBlock()!=old.getBlock()) NetworkTopology.chestChanged(level, pos);
 }
 @Override
 protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean moving) {
  NetworkTopology.chestChanged(level, pos);
  level.updateNeighbourForOutputSignal(pos, this);
  super.affectNeighborsAfterRemoval(state, level, pos, moving);
 }
 public List<ItemStack> getDrops(BlockState s,LootParams.Builder b){return List.of(new ItemStack(ArcaneMod.BLOCKS.get(s.getValue(TIER)).get()));}
 public ItemStack getCloneItemStack(LevelReader l,BlockPos p,BlockState s,boolean includeData){return new ItemStack(ArcaneMod.BLOCKS.get(s.getValue(TIER)).get());}
 public boolean hasAnalogOutputSignal(BlockState s){return true;}
 public int getAnalogOutputSignal(BlockState s,Level l,BlockPos p,Direction direction){if(!(l.getBlockEntity(p) instanceof ArcaneChest c)||c.tier()==Tier.ENDER)return 0;float fullness=0;int occupied=0;for(int i=0;i<c.tier().capacity();i++){ItemStack stack=c.local.getItem(i);if(!stack.isEmpty()){occupied++;fullness+=Math.min(1f,(float)stack.getCount()/Math.max(1,Math.min(c.local.getMaxStackSize(),stack.getMaxStackSize())));}}return net.minecraft.util.Mth.floor(fullness/c.tier().capacity()*14)+(occupied>0?1:0);}
}
