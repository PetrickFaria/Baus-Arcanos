package br.com.petrick.bausarcanos;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
public class ArcaneMenu extends AbstractContainerMenu {
 public static final int GEM=81,PLAYER=82;
 static final int STORAGE_Y=48, SLOT_PITCH=18, STORAGE_X=8, PANEL_WIDTH=176, SCROLL_GUTTER=20;
 static final int CHANNEL_SIZE=28, FRAME_WIDTH=3;
 private static final int VIEWPORT_DATA=3;
 private static final int STORAGE_BOTTOM_MARGIN=3, INVENTORY_FROM_STEP=13, INVENTORY_HEIGHT=82, CHANNEL_HEIGHT=32;
 public final BlockPos pos; public final Inventory playerInv;public final ArcaneChest chest;
 private final SimpleContainer dummy=new SimpleContainer(135),gem=new SimpleContainer(1);
 private final ContainerData data;
 private boolean applyingServerSnapshot;
 private int scroll=0,viewport=9;
 public static ArcaneMenu client(int id,Inventory inv,FriendlyByteBuf b){return create(id,inv,b.readBlockPos(),b.readInt(),b.readInt(),null);}
 public ArcaneMenu(int id,Inventory inv,ArcaneChest c){this(id,inv,c.getBlockPos(),c.tier().ordinal(),c.channel,c);c.open();}
 static ArcaneMenu server(int id,Inventory inv,ArcaneChest chest){
  ArcaneMenu menu=create(id,inv,chest.getBlockPos(),chest.tier().ordinal(),chest.channel,chest);
  chest.open();
  return menu;
 }
 private static ArcaneMenu create(int id,Inventory inv,BlockPos pos,int tier,int channel,ArcaneChest c){
  return MenuFactory.ACTIVE.create(id,inv,pos,tier,channel,c);
 }
 @FunctionalInterface
 interface MenuFactory {
  ArcaneMenu create(int id,Inventory inv,BlockPos pos,int tier,int channel,ArcaneChest chest);
  MenuFactory ACTIVE=select();
  private static MenuFactory select(){
   if(ModList.get().isLoaded("stackpack")){
    try {
     return StackpackArcaneMenu.createFactory();
    } catch(LinkageError unavailable){
     // Releases without the storage interface can still open a regular chest.
    }
   }
   return ArcaneMenu::new;
  }
 }
 ArcaneMenu(int id,Inventory inv,BlockPos pos,int tier,int channel,ArcaneChest c){
  super(ArcaneMod.MENU.get(),id);this.pos=pos;this.playerInv=inv;this.chest=c;
  data=c==null?new SimpleContainerData(4):new ContainerData(){
   public int get(int i){return switch(i){case 0->c.tier().ordinal();case 1->c.channel;case 2->scroll;default->viewport;};}
   public void set(int i,int v){if(i==2)scroll=v;if(i==3)viewport=v;}public int getCount(){return 4;}
  };
  if(c==null){data.set(0,tier);data.set(1,channel);data.set(VIEWPORT_DATA,9);}
  for(int i=0;i<81;i++)addSlot(new ViewSlot(i,STORAGE_X+i%9*SLOT_PITCH,STORAGE_Y+i/9*SLOT_PITCH));
  gem.setItem(0,Tier.values()[tier].gem());
  addSlot(new Slot(gem,0,80,22){public boolean mayPlace(ItemStack s){return false;}public boolean mayPickup(Player p){return false;}public int getMaxStackSize(){return 1;}});
  for(int row=0;row<3;row++)for(int col=0;col<9;col++)addSlot(new Slot(inv,col+row*9+9,8+col*18,0));
  for(int col=0;col<9;col++)addSlot(new Slot(inv,col,8+col*18,0));
  addDataSlots(data);layout();
 }
 public Tier tier(){return Tier.values()[Math.clamp(data.get(0),0,7)];}
 public int channel(){return data.get(1);}
 public int visibleRows(){return Math.min(tier().rows,Math.clamp(data.get(VIEWPORT_DATA),1,9));}
 public int scroll(){return Math.clamp(data.get(2),0,Math.max(0,tier().rows-visibleRows()));}
 int hiddenRows(){return tier().rows-visibleRows();}
 boolean showsScrollbar(){return tier().rows>=Tier.OURO.rows;}
 int width(){return PANEL_WIDTH+(showsScrollbar()?SCROLL_GUTTER:0);}
 int inventoryOffset(){return (width()-PANEL_WIDTH)/2;}
 int channelX(){return (width()-CHANNEL_SIZE)/2;}
 int channelY(){return inventoryY()+INVENTORY_HEIGHT;}
 int storageHeight(){return visibleRows()*SLOT_PITCH;}
 int panelStepY(){return STORAGE_Y+storageHeight()+spaceBelowStorage();}
 public int inventoryY(){return panelStepY()+INVENTORY_FROM_STEP;}
 public int height(){return channelY()+channelHeight();}
 int fitRows(int windowHeight){
  if(!showsScrollbar())return tier().rows;
  int fixedHeight=STORAGE_Y+spaceBelowStorage()+INVENTORY_FROM_STEP+INVENTORY_HEIGHT+channelHeight();
  return Math.clamp((windowHeight-fixedHeight)/SLOT_PITCH,1,9);
 }
 private int spaceBelowStorage(){return showsScrollbar()?STORAGE_BOTTOM_MARGIN+FRAME_WIDTH:1;}
 private int channelHeight(){return tier()==Tier.ENDER?CHANNEL_HEIGHT:0;}
 public void layout(){
  slots.get(GEM).x=(width()-16)/2;
  int inventoryX=inventoryOffset()+STORAGE_X;
  int y=inventoryY();
  for(int i=0;i<36;i++){
   Slot slot=slots.get(PLAYER+i);
   slot.x=inventoryX+i%9*SLOT_PITCH;
   slot.y=i<27?y+i/9*SLOT_PITCH:y+58;
  }
 }
 void setViewport(int rows){
  data.set(VIEWPORT_DATA,Math.clamp(rows,1,9));
  layout();
 }
 @Override
 public void setData(int id,int value){
  // The client owns its viewport. The server's initial snapshot and echoes may
  // describe an earlier size; keep accepting the slot on the wire for compatibility.
  if(id==VIEWPORT_DATA&&chest==null)return;
  super.setData(id,value);
  layout();
 }
 @Override
 public void initializeContents(int stateId, List<ItemStack> items, ItemStack carried) {
  applyingServerSnapshot = true;
  try {
   super.initializeContents(stateId, items, carried);
  } finally {
   applyingServerSnapshot = false;
  }
 }
 @Override
 public void setItem(int slot, int stateId, ItemStack stack) {
  applyingServerSnapshot = true;
  try {
   super.setItem(slot, stateId, stack);
  } finally {
   applyingServerSnapshot = false;
  }
 }
 protected final Container storage(){if(chest==null)return dummy;return chest.tier()==Tier.ENDER?EnderStorage.get(((net.minecraft.server.level.ServerLevel) playerInv.player.level()).getServer()).inventory(playerInv.player.getUUID(),chest.channel):chest.local;}
 private class ViewSlot extends Slot {
  final int view;
  ViewSlot(int i,int x,int y){super(dummy,i,x,y);view=i;}
  int actual(){return scroll()*9+view;}
  public boolean isActive(){return view<visibleRows()*9;}
  public boolean mayPlace(ItemStack s){return isActive()&&actual()<tier().capacity();}
  public boolean mayPickup(Player p){return isActive();}
  public ItemStack getItem(){return isActive()?storage().getItem(chest==null?view:actual()):ItemStack.EMPTY;}
  public void set(ItemStack stack) {
   if (chest == null) {
    if (applyingServerSnapshot) {
     // The server may already hold a legacy stack above today's insertion limit.
     dummy.getItems().set(view, stack.copy());
    } else {
     dummy.setItem(view, stack);
    }
   } else if (isActive()) {
    storage().setItem(actual(), stack);
   }
   setChanged();
  }
  public ItemStack remove(int count){return isActive()?storage().removeItem(actual(),count):ItemStack.EMPTY;}
  public void setChanged(){storage().setChanged();}
 }
 protected int storageLimit(Container container,ItemStack stack){
  return Math.min(container.getMaxStackSize(),stack.getMaxStackSize());
 }
 public boolean stillValid(Player p){return p.level().getBlockEntity(pos)==chest&&p.distanceToSqr(pos.getX()+0.5,pos.getY()+0.5,pos.getZ()+0.5)<=64||chest==null&&p.level().isClientSide();}
 public void removed(Player p){super.removed(p);if(chest!=null)chest.close();}
 public void broadcastChanges(){if(chest!=null){viewport=Math.clamp(viewport,1,9);scroll=Math.clamp(scroll,0,hiddenRows());gem.setItem(0,chest.tier().gem());layout();}super.broadcastChanges();}
 public boolean clickMenuButton(Player p,int button){if(chest==null||!stillValid(p))return false;
  if(button>=201&&button<=209){setViewport(button-200);scroll=Math.clamp(scroll,0,hiddenRows());broadcastChanges();return true;}
  if(button>=100&&button<=114){scroll=Math.clamp(button-100,0,Math.max(0,tier().rows-visibleRows()));broadcastChanges();return true;}
  if(button==1&&chest.tier()==Tier.ENDER){chest.channel=chest.channel%5+1;chest.setChanged();scroll=0;broadcastChanges();return true;}return false;
 }
 private void fail(Player p){p.displayClientMessage(Component.literal("Ação Indisponível"), true);}
 private boolean roomFor(ItemStack stack){if(stack.isEmpty())return true;for(int i=0;i<36;i++){ItemStack s=playerInv.getItem(i);if(s.isEmpty()||(ItemStack.isSameItemSameComponents(s,stack)&&s.getCount()<s.getMaxStackSize()))return true;}return false;}
 private boolean transition(Tier target,Player p){
  Tier old=chest.tier();if(target==old)return true;
  if(old==Tier.ENDER||target==Tier.ENDER){if(!chest.local.isEmpty()||old==Tier.ENDER&&!storage().isEmpty()){fail(p);return false;}}
  int occupied=0;for(int i=0;i<135;i++)if(!chest.local.getItem(i).isEmpty())occupied++;
  if(occupied>target.capacity()){fail(p);return false;}
  // Compact copies BEFORE reducing capacity, without merging or discarding stacks.
  java.util.List<ItemStack> keep=new java.util.ArrayList<>();for(int i=0;i<135;i++)if(!chest.local.getItem(i).isEmpty())keep.add(chest.local.getItem(i).copy());
  chest.local.clearContent();for(int i=0;i<keep.size();i++)ArcaneInventory.restore(chest.local, i, keep.get(i), keep.get(i).getCount());
  p.level().setBlock(pos,chest.getBlockState().setValue(ArcaneBlock.TIER,target),3);chest.setChanged();scroll=0;gem.setItem(0,target.gem());return true;
 }
 public void clicked(int slot,int button,ClickType type,Player p){
  if(slot!=GEM){if(slot>=0&&slot<81&&!slots.get(slot).isActive())return;super.clicked(slot,button,type,p);return;}
  if(chest==null)return;
  ItemStack old=chest.tier().gem();
  if(type==ClickType.QUICK_MOVE){if(!old.isEmpty()&&roomFor(old)&&transition(Tier.VAZIO,p)){playerInv.add(old);broadcastChanges();}else if(!old.isEmpty())fail(p);return;}
  if(type!=ClickType.PICKUP||button!=0){fail(p);return;}
  ItemStack carried=getCarried();Tier target=Tier.fromGem(carried);
  if(target==null){fail(p);return;}
  if(!carried.isEmpty()&&!old.isEmpty()&&carried.getCount()>1&&!roomFor(old)){fail(p);return;}
  if(!transition(target,p))return;
  if(carried.isEmpty())setCarried(old);
  else if(carried.getCount()==1)setCarried(old);
  else{carried.shrink(1);if(!old.isEmpty())playerInv.add(old);}
  broadcastChanges();
 }
 public ItemStack quickMoveStack(Player p,int index){
  if(index<0||index>=slots.size()||index==GEM)return ItemStack.EMPTY;
  Slot slot=slots.get(index);if(!slot.isActive()||!slot.hasItem())return ItemStack.EMPTY;
  ItemStack stack=slot.getItem(),copy=stack.copy();
  if(index<81){if(!moveItemStackTo(stack,PLAYER,PLAYER+36,true))return ItemStack.EMPTY;}
  else{
   // Shift-click a gem performs an atomic upgrade, even if old gem is present.
   Tier target=Tier.fromGem(stack);
   if(target!=null&&target!=Tier.VAZIO){if(target==tier())return ItemStack.EMPTY;ItemStack old=chest==null?ItemStack.EMPTY:chest.tier().gem();if(chest==null||!roomFor(old)||!transition(target,p))return ItemStack.EMPTY;stack.shrink(1);if(!old.isEmpty())playerInv.add(old);slot.setChanged();broadcastChanges();return copy;}
   Container c=storage();for(int i=0;i<tier().capacity()&&!stack.isEmpty();i++){ItemStack dst=c.getItem(i);if(!dst.isEmpty()&&ItemStack.isSameItemSameComponents(dst,stack)){int n=Math.min(stack.getCount(),Math.min(storageLimit(c,stack),dst.getMaxStackSize())-dst.getCount());if(n>0){dst.grow(n);stack.shrink(n);c.setChanged();}}}
   for(int i=0;i<tier().capacity()&&!stack.isEmpty();i++)if(c.getItem(i).isEmpty()){int n=Math.min(stack.getCount(),storageLimit(c,stack));if(n>0)c.setItem(i,stack.split(n));}
   if(stack.getCount()==copy.getCount())return ItemStack.EMPTY;
  }
  if(stack.isEmpty())slot.set(ItemStack.EMPTY);else slot.setChanged();return copy;
 }
}
