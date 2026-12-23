package br.com.petrick.bausarcanos;

import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.sounds.*;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
public class ArcaneChest extends BlockEntity implements MenuProvider {
 public final SimpleContainer local;
 public int channel=1,openers=0;public float openness=0,oldOpenness=0;
 private final ChestAutomation automation;
 public ArcaneChest(BlockPos p, BlockState s) {
  super(ArcaneMod.CHEST.get(), p, s);
  local = new ArcaneInventory(135, this::contentsChanged);
  automation = new ChestAutomation(this);
 }
 ResourceHandler<ItemResource> automation() { return automation; }
 private void contentsChanged() {
  setChanged();
  if (level != null) level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
 }
 public Tier tier(){return getBlockState().getValue(ArcaneBlock.TIER);}
 public Component getDisplayName(){return Component.translatable("block.bausarcanos.bau_"+tier().id);}
 public AbstractContainerMenu createMenu(int id,Inventory inv,Player p){return ArcaneMenu.server(id,inv,this);}
 public void open(){if(level!=null&&!level.isClientSide()){openers++;syncOpen();}}
 public void close(){if(level!=null&&!level.isClientSide()){openers=Math.max(0,openers-1);syncOpen();}}
 private void syncOpen(){level.blockEvent(worldPosition,getBlockState().getBlock(),1,openers);if(openers==1||openers==0)level.playSound(null,worldPosition,tier()==Tier.ENDER?(openers==0?SoundEvents.ENDER_CHEST_CLOSE:SoundEvents.ENDER_CHEST_OPEN):(openers==0?SoundEvents.CHEST_CLOSE:SoundEvents.CHEST_OPEN),SoundSource.BLOCKS,0.5f,0.95f);}
 public boolean triggerEvent(int id,int value){if(id==1){openers=value;return true;}return super.triggerEvent(id,value);}
 public static void tick(Level l,BlockPos p,BlockState s,ArcaneChest c){c.oldOpenness=c.openness;c.openness=Math.clamp(c.openness+(c.openers>0?0.1f:-0.1f),0,1);}
 @Override
 protected void saveAdditional(ValueOutput output) {
  super.saveAdditional(output);
  ArcaneInventory.save(local, output);
  output.putInt("Channel", channel);
 }
 @Override
 protected void loadAdditional(ValueInput input) {
  super.loadAdditional(input);
  ArcaneInventory.load(local, input);
  channel = Math.clamp(input.getIntOr("Channel", 1), 1, 5);
 }
 @Override
 public void preRemoveSideEffects(BlockPos pos, BlockState state) {
  if (level instanceof ServerLevel server) Containers.dropContents(server, pos, local);
  super.preRemoveSideEffects(pos, state);
 }
}
