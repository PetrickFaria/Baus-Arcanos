package br.com.petrick.bausarcanos;

import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.sounds.*;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.*;
import net.minecraftforge.items.wrapper.InvWrapper;
public class ArcaneChest extends BlockEntity implements MenuProvider {
 public final SimpleContainer local=new SimpleContainer(135);
 public int channel=1,openers=0;public float openness=0,oldOpenness=0;
 private LazyOptional<IItemHandler> handler=LazyOptional.of(()->new InvWrapper(local){
  public int getSlots(){return tier()==Tier.ENDER?0:tier().capacity();}
  public ItemStack insertItem(int slot,ItemStack stack,boolean simulate){return slot>=0&&slot<getSlots()?super.insertItem(slot,stack,simulate):stack;}
  public ItemStack extractItem(int slot,int count,boolean simulate){return slot>=0&&slot<getSlots()?super.extractItem(slot,count,simulate):ItemStack.EMPTY;}
 });
 public ArcaneChest(BlockPos p,BlockState s){super(ArcaneMod.CHEST.get(),p,s);local.addListener(x->{setChanged();if(level!=null)level.updateNeighbourForOutputSignal(worldPosition,getBlockState().getBlock());});}
 public Tier tier(){return getBlockState().getValue(ArcaneBlock.TIER);}
 public Component getDisplayName(){return Component.translatable("block.bausarcanos.bau_"+tier().id);}
 public AbstractContainerMenu createMenu(int id,Inventory inv,Player p){return new ArcaneMenu(id,inv,this);}
 public void open(){if(level!=null&&!level.isClientSide){openers++;syncOpen();}}
 public void close(){if(level!=null&&!level.isClientSide){openers=Math.max(0,openers-1);syncOpen();}}
 private void syncOpen(){level.blockEvent(worldPosition,getBlockState().getBlock(),1,openers);if(openers==1||openers==0)level.playSound(null,worldPosition,tier()==Tier.ENDER?(openers==0?SoundEvents.ENDER_CHEST_CLOSE:SoundEvents.ENDER_CHEST_OPEN):(openers==0?SoundEvents.CHEST_CLOSE:SoundEvents.CHEST_OPEN),SoundSource.BLOCKS,0.5f,0.95f);}
 public boolean triggerEvent(int id,int value){if(id==1){openers=value;return true;}return super.triggerEvent(id,value);}
 public static void tick(Level l,BlockPos p,BlockState s,ArcaneChest c){c.oldOpenness=c.openness;c.openness=net.minecraft.util.Mth.clamp(c.openness+(c.openers>0?0.1f:-0.1f),0,1);}
 protected void saveAdditional(CompoundTag t){super.saveAdditional(t);var items=NonNullList.withSize(135,ItemStack.EMPTY);for(int i=0;i<135;i++)items.set(i,local.getItem(i));ContainerHelper.saveAllItems(t,items);t.putInt("Channel",channel);}
 public void load(CompoundTag t){super.load(t);var items=NonNullList.withSize(135,ItemStack.EMPTY);ContainerHelper.loadAllItems(t,items);for(int i=0;i<135;i++)local.setItem(i,items.get(i));channel=net.minecraft.util.Mth.clamp(t.getInt("Channel"),1,5);}
 public <T> LazyOptional<T> getCapability(Capability<T> cap,Direction side){if(cap==ForgeCapabilities.ITEM_HANDLER)return handler.cast();return super.getCapability(cap,side);}
 public void invalidateCaps(){super.invalidateCaps();handler.invalidate();}
 public void reviveCaps(){super.reviveCaps();handler=LazyOptional.of(()->new InvWrapper(local){public int getSlots(){return tier()==Tier.ENDER?0:tier().capacity();}});}
}
