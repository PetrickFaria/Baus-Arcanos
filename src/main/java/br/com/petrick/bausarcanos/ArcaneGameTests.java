package br.com.petrick.bausarcanos;
import io.netty.buffer.Unpooled;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.minecraft.gametest.framework.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.GameType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.*;

public class ArcaneGameTests {
 private static void check(GameTestHelper h,boolean ok,String message){if(!ok)h.fail(message);}

 private static ArcaneChest place(GameTestHelper h,Tier t){BlockPos p=h.absolutePos(new BlockPos(1,1,1));h.getLevel().setBlock(p,ArcaneMod.BLOCKS.get(t).get().defaultBlockState(),3);return (ArcaneChest)h.getLevel().getBlockEntity(p);}

 public static void rejectsOverflow(GameTestHelper h){ArcaneChest c=place(h,Tier.DIAMANTE);for(int i=0;i<10;i++)c.local.setItem(i,new ItemStack(Items.STONE,i+1));Player p=h.makeMockPlayer(GameType.SURVIVAL);ArcaneMenu m=new ArcaneMenu(1,p.getInventory(),c);m.clicked(81,0,ClickType.PICKUP,p);check(h,c.tier()==Tier.DIAMANTE,"Must refuse 10 occupied slots -> 9");check(h,m.getCarried().isEmpty(),"Gem must not be extracted");for(int i=0;i<10;i++)check(h,c.local.getItem(i).getCount()==i+1,"Contents changed on rejection");m.removed(p);h.succeed();}

 public static void compactsWithoutLoss(GameTestHelper h){ArcaneChest c=place(h,Tier.NETHERITA);c.local.setItem(134,new ItemStack(Items.DIAMOND,37));Player p=h.makeMockPlayer(GameType.SURVIVAL);ArcaneMenu m=new ArcaneMenu(1,p.getInventory(),c);m.clicked(81,0,ClickType.PICKUP,p);check(h,c.tier()==Tier.VAZIO,"Must downgrade");check(h,c.local.getItem(0).is(Items.DIAMOND)&&c.local.getItem(0).getCount()==37,"High slot must be retained");check(h,c.local.getItem(134).isEmpty(),"No duplicate at old slot");check(h,m.getCarried().is(ArcaneMod.GEMS.get(Tier.NETHERITA).get()),"Return exactly one old gem");m.removed(p);h.succeed();}

 public static void swapsGemAtomically(GameTestHelper h){ArcaneChest c=place(h,Tier.DIAMANTE);for(int i=0;i<10;i++)c.local.setItem(i,new ItemStack(Items.APPLE));Player p=h.makeMockPlayer(GameType.SURVIVAL);ArcaneMenu m=new ArcaneMenu(1,p.getInventory(),c);m.setCarried(Tier.FERRO.gem());m.clicked(81,0,ClickType.PICKUP,p);check(h,c.tier()==Tier.FERRO,"Must allow direct replacement with >=10 slots");check(h,m.getCarried().is(ArcaneMod.GEMS.get(Tier.DIAMANTE).get()),"Old gem must return");for(int i=0;i<10;i++)check(h,c.local.getItem(i).is(Items.APPLE),"Contents must remain");m.removed(p);h.succeed();}

 public static void enderChannelsPersist(GameTestHelper h){EnderStorage d=new EnderStorage();var owner=java.util.UUID.randomUUID();var other=java.util.UUID.randomUUID();d.inventory(owner,1).setItem(80,new ItemStack(Items.EMERALD,23));check(h,d.inventory(owner,1)==d.inventory(owner,1),"Same owner/channel must share");check(h,d.inventory(owner,2).isEmpty()&&d.inventory(other,1).isEmpty(),"Channels and owners must be isolated");var ops=h.getLevel().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);EnderStorage copy=EnderStorage.CODEC.parse(ops,EnderStorage.CODEC.encodeStart(ops,d).getOrThrow()).getOrThrow();check(h,copy.inventory(owner,1).getItem(80).getCount()==23,"Last slot must survive save/load");h.succeed();}

 public static void scrollLastRow(GameTestHelper h){ArcaneChest c=place(h,Tier.NETHERITA);Player p=h.makeMockPlayer(GameType.SURVIVAL);p.setPos(c.getBlockPos().getX()+.5,c.getBlockPos().getY()+.5,c.getBlockPos().getZ()+.5);ArcaneMenu m=new ArcaneMenu(1,p.getInventory(),c);check(h,m.clickMenuButton(p,106),"Scroll packet refused");m.slots.get(80).set(new ItemStack(Items.GOLD_INGOT,64));check(h,c.local.getItem(134).getCount()==64,"Last visible slot must map to storage slot 134");m.removed(p);h.succeed();}

 public static void legacyCountSurvivesMenuSync(GameTestHelper h) {
  ArcaneChest chest = place(h, Tier.NETHERITA);
  Player player = h.makeMockPlayer(GameType.SURVIVAL);
  ArcaneInventory.restore(chest.local, 0, new ItemStack(Items.IRON_INGOT), 300);
  chest.local.setItem(1, new ItemStack(Items.GOLD_INGOT, 23));
  ArcaneMenu server = new ArcaneMenu(1, player.getInventory(), chest);
  ArcaneMenu client = new ArcaneMenu(1, player.getInventory(), chest.getBlockPos(), Tier.NETHERITA.ordinal(), 1, null);
  var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
  try {
   var snapshot = new ClientboundContainerSetContentPacket(1, 1,
       server.slots.stream().map(Slot::getItem).toList(), ItemStack.EMPTY);
   ClientboundContainerSetContentPacket.STREAM_CODEC.encode(buffer, snapshot);
   var received = ClientboundContainerSetContentPacket.STREAM_CODEC.decode(buffer);
   client.initializeContents(received.stateId(), received.items(), received.carriedItem());
   check(h, client.getSlot(0).getItem().getCount() == 300, "Opening the chest must display all 300 ingots");
   check(h, client.getSlot(1).getItem().getCount() == 23, "Normal stacks must keep their counts");
   check(h, chest.local.getItem(0).getCount() == 300, "Synchronizing the menu must not change the stored stack");

   buffer.clear();
   ItemStack updated = chest.local.getItem(0).copyWithCount(236);
   var update = new ClientboundContainerSetSlotPacket(1, 2, 0, updated);
   ClientboundContainerSetSlotPacket.STREAM_CODEC.encode(buffer, update);
   var receivedUpdate = ClientboundContainerSetSlotPacket.STREAM_CODEC.decode(buffer);
   client.setItem(receivedUpdate.getSlot(), receivedUpdate.getStateId(), receivedUpdate.getItem());
   check(h, client.getSlot(0).getItem().getCount() == 236, "Slot updates must preserve counts above the insertion limit");
   client.setItem(0, 3, ItemStack.EMPTY);
   check(h, client.getSlot(0).getItem().isEmpty(), "Empty slot updates must clear the displayed stack");

   int limit = updated.getMaxStackSize();
   client.getSlot(0).set(updated.copy());
   server.getSlot(1).set(updated.copy());
   check(h, client.getSlot(0).getItem().getCount() == limit && chest.local.getItem(1).getCount() == limit,
       "Ordinary slot writes must still apply the insertion limit");
  } finally {
   buffer.release();
   server.removed(player);
  }
  h.succeed();
 }

 public static void transactionalAutomationPreservesLegacyStacks(GameTestHelper h) {
  var chest = place(h, Tier.VAZIO);
  var inventory = h.getLevel().getCapability(Capabilities.Item.BLOCK, chest.getBlockPos(), Direction.UP);
  if (inventory == null) throw new IllegalStateException("Arcane Chest item capability was not registered");
  check(h, inventory.size() == 9, "Automation must see the current tier only");
  var iron = ItemResource.of(Items.IRON_INGOT);
  ArcaneInventory.restore(chest.local, 0, iron.toStack(), 300);

  try (var transaction = Transaction.openRoot()) {
   check(h, inventory.extract(0, iron, 64, transaction) == 64, "Legacy automation extraction failed");
   check(h, inventory.getAmountAsInt(0) == 236, "Extraction clamped the remaining legacy stack");
  }
  check(h, inventory.getAmountAsInt(0) == 300, "A rolled-back extraction lost items");

  try (var transaction = Transaction.openRoot()) {
   check(h, inventory.insert(0, iron, 1, transaction) == 0, "Automation must honor the current insertion limit");
   check(h, inventory.extract(0, iron, 64, transaction) == 64, "Committed extraction failed");
   transaction.commit();
  }
  check(h, chest.local.getItem(0).getCount() == 236, "Committed extraction lost or duplicated items");

  try (var transaction = Transaction.openRoot()) {
   check(h, inventory.insert(1, iron, 100, transaction) == 64, "Automation exceeded the insertion limit");
   check(h, inventory.insert(9, iron, 1, transaction) == 0, "Automation accessed a hidden slot");
   transaction.commit();
  }
  var ender = place(h, Tier.ENDER);
  var enderInventory = h.getLevel().getCapability(Capabilities.Item.BLOCK, ender.getBlockPos(), Direction.UP);
  check(h, enderInventory != null && enderInventory.size() == 0, "Automation must not expose private Ender channels");
  h.succeed();
 }

 public static void lightVariantsAndGemChanges(GameTestHelper h){
  for(Tier t:Tier.values())for(var facing:net.minecraft.core.Direction.Plane.HORIZONTAL){
   var state=ArcaneMod.BLOCKS.get(t).get().defaultBlockState().setValue(ArcaneBlock.FACING,facing);
   check(h,state.getLightEmission()==(t==Tier.VAZIO?0:10),"Wrong emission for "+t+" facing "+facing);
  }
  ArcaneChest c=place(h,Tier.VAZIO);Player p=h.makeMockPlayer(GameType.SURVIVAL);ArcaneMenu m=new ArcaneMenu(1,p.getInventory(),c);
  m.setCarried(Tier.DIAMANTE.gem());m.clicked(81,0,ClickType.PICKUP,p);
  check(h,c.getBlockState().getLightEmission()==10,"Installing gem must restore emission");
  c.local.setItem(98,new ItemStack(Items.DIAMOND,23));CompoundTag save=c.saveWithFullMetadata(h.getLevel().registryAccess());ArcaneChest copy=new ArcaneChest(c.getBlockPos(),c.getBlockState());copy.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, h.getLevel().registryAccess(), save));
  check(h,copy.local.getItem(98).getCount()==23&&copy.getBlockState().getLightEmission()==10,"Save/load must preserve items and emission");
  m.setCarried(ItemStack.EMPTY);m.clicked(81,0,ClickType.PICKUP,p);
  check(h,c.tier()==Tier.VAZIO&&c.getBlockState().getLightEmission()==0,"Extracting gem must remove emission");
  check(h,c.local.getItem(0).getCount()==23,"Light changes must preserve inventory");
  m.removed(p);h.succeed();
 }

 public static void realBlockLightAndOpening(GameTestHelper h){
  ArcaneChest c=place(h,Tier.BASE);c.open();c.close();
  check(h,c.getBlockState().getLightEmission()==10,"Opening/closing must not change emission");
  h.succeedWhen(() -> check(h,
      h.getLevel().getBrightness(net.minecraft.world.level.LightLayer.BLOCK, c.getBlockPos()) >= 10,
      "Native light engine did not receive level 10"));
 }

 public static void channelCyclePreservesContents(GameTestHelper h){
  ArcaneChest c=place(h,Tier.ENDER);Player p=h.makeMockPlayer(GameType.SURVIVAL);p.setPos(c.getBlockPos().getX()+.5,c.getBlockPos().getY()+.5,c.getBlockPos().getZ()+.5);ArcaneMenu m=new ArcaneMenu(1,p.getInventory(),c);
  EnderStorage storage=EnderStorage.get(h.getLevel().getServer());for(int n=1;n<=5;n++)storage.inventory(p.getUUID(),n).setItem(0,new ItemStack(Items.DIAMOND,n));
  for(int n=0;n<5;n++){check(h,m.clickMenuButton(p,1),"Channel click rejected");check(h,c.channel==(n+1)%5+1,"Wrong cyclic channel");}
  for(int n=1;n<=5;n++)check(h,storage.inventory(p.getUUID(),n).getItem(0).getCount()==n,"Channel cycle lost or duplicated contents");m.removed(p);h.succeed();
 }

 public static void guiVisualBounds(GameTestHelper h){
  for(int state=1;state<=5;state++)for(int i=0;i<state;i++){
   var e=GuiVisuals.eye(state,i);float size=16*e.scale();check(h,size==(state==1?23:state==5?10:11),"Wrong adaptive icon size");if(state==1||state==5&&i==4)check(h,e.x()+size/2==13.5f&&e.y()+size/2==13.5f,"Center eye is not centered");check(h,e.x()>=1&&e.y()>=1&&e.x()+size<=26&&e.y()+size<=26,"Eye outside button");
   for(int k=0;k<i;k++){var other=GuiVisuals.eye(state,k);float os=16*other.scale();boolean overlap=e.x()<other.x()+os&&e.x()+size>other.x()&&e.y()<other.y()+os&&e.y()+size>other.y();if(state!=5)check(h,!overlap,"Eye icons overlap");else{float dx=e.x()+size/2-(other.x()+os/2),dy=e.y()+size/2-(other.y()+os/2);check(h,Math.sqrt(dx*dx+dy*dy)>=.4375f*(size+os),"Visible vanilla eyes overlap");}}
  }
  var pairA=GuiVisuals.eye(2,0);var pairB=GuiVisuals.eye(2,1);
  check(h,pairA.y()==pairB.y()&&pairA.y()+pairA.scale()*8==13.5f&&pairA.x()<pairB.x(),"Two eyes must share centered horizontal row");
  var triA=GuiVisuals.eye(3,0);var triB=GuiVisuals.eye(3,1);var triC=GuiVisuals.eye(3,2);
  check(h,triA.y()==triB.y()&&triC.y()>triA.y()&&triC.x()+triC.scale()*8==13.5f,"Three eyes must form downward triangle");
  check(h,GuiVisuals.eye(4,0).x()==GuiVisuals.eye(4,2).x()&&GuiVisuals.eye(4,1).x()==GuiVisuals.eye(4,3).x()&&GuiVisuals.eye(4,0).y()<GuiVisuals.eye(4,2).y(),"Four eyes must form centered two by two");
  for(int total:new int[]{11,15})for(int visible=1;visible<=9;visible++)for(int scroll=0;scroll<=total-visible;scroll++){
   int height=visible*18,thumb=GuiVisuals.thumbHeight(height,visible,total),offset=GuiVisuals.thumbOffset(height,thumb,scroll,total-visible);
   check(h,offset>=0&&offset+thumb<=height,"Scrollbar thumb outside track");
  }for(int textWidth:new int[]{0,70,91,143})check(h,GuiVisuals.titleX(194,textWidth)+textWidth/2f==97,"Title is not centered in full panel");h.succeed();
 }

 public static void lidMotionOpensUp(GameTestHelper h){
  check(h,LidMotion.angleDegrees(0,0,1)==0&&LidMotion.angleDegrees(1,1,1)==90,"Incorrect closed/open endpoint");float last=0;
  for(var facing:net.minecraft.core.Direction.Plane.HORIZONTAL)for(int step=0;step<=100;step++){
   float degrees=LidMotion.angleDegrees(0,1,step/100f);double a=Math.toRadians(degrees);
   double y=LidMotion.HINGE_Y+(10f/16-LidMotion.HINGE_Y)*Math.cos(a)-(1f/16-LidMotion.HINGE_Z)*Math.sin(a);
   check(h,y>=10f/16-0.000001,"Front of lid rotated down for "+facing);
   if(step>0)check(h,degrees>=last,"Opening interpolation must be monotonic");last=degrees;
  }h.succeed();
 }

 public static void gemRecipeProgression(GameTestHelper h){
  var menu=new net.minecraft.world.inventory.AbstractContainerMenu(null,0){
   public ItemStack quickMoveStack(Player p,int i){return ItemStack.EMPTY;}
   public boolean stillValid(Player p){return true;}
  };
  Tier[] tiers={Tier.BASE,Tier.COBRE,Tier.FERRO,Tier.OURO,Tier.ESMERALDA,Tier.DIAMANTE,Tier.NETHERITA,Tier.ENDER};
  Item[] centers={Items.AMETHYST_SHARD,Items.COPPER_BLOCK,Items.IRON_BLOCK,Items.GOLD_BLOCK,Items.EMERALD_BLOCK,Items.DIAMOND_BLOCK,Items.NETHERITE_INGOT,Items.ENDER_EYE};
  Tier[] previous={Tier.BASE,Tier.BASE,Tier.COBRE,Tier.FERRO,Tier.OURO,Tier.ESMERALDA,Tier.DIAMANTE,Tier.BASE};
  for(int n=0;n<tiers.length;n++){
   var grid=new net.minecraft.world.inventory.TransientCraftingContainer(menu,3,3);
   if(n==0){for(int slot:new int[]{1,3,4,5,7})grid.setItem(slot,new ItemStack(Items.AMETHYST_SHARD));}
   else{
    for(int slot:new int[]{0,2,6,8})grid.setItem(slot,new ItemStack(Items.AMETHYST_SHARD));
    for(int slot:new int[]{3,5,7})grid.setItem(slot,Tier.BASE.gem());
    grid.setItem(1,previous[n].gem());grid.setItem(4,new ItemStack(centers[n]));
   }
   var match=h.getLevel().recipeAccess().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,grid.asCraftInput(),h.getLevel());
   check(h,match.isPresent(),"Missing gem recipe for "+tiers[n]);
   var expected=tiers[n].gem();
   check(h,match.get().value().assemble(grid.asCraftInput(), h.getLevel().registryAccess()).is(expected.getItem()),"Wrong gem output for "+tiers[n]);
   if(previous[n]!=Tier.BASE){grid.setItem(1,Tier.BASE.gem());check(h,h.getLevel().recipeAccess().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,grid.asCraftInput(),h.getLevel()).isEmpty(),"Conflicting old recipe remains for "+tiers[n]);}
  }
  var grid=new net.minecraft.world.inventory.TransientCraftingContainer(menu,3,3);
  for(int i=0;i<9;i++)grid.setItem(i,new ItemStack(Items.SMOOTH_STONE));
  grid.setItem(1,Tier.COBRE.gem());
  grid.setItem(4,new ItemStack(Items.CHEST));
  var craft=h.getLevel().recipeAccess().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,grid.asCraftInput(),h.getLevel());
  check(h,craft.isPresent()&&craft.get().value().assemble(grid.asCraftInput(),h.getLevel().registryAccess())
      .is(ArcaneMod.BLOCKS.get(Tier.COBRE).get().asItem()),"Copper chest recipe must match the other Arcane Chests");
  h.succeed();
 }

 public static void registeredIdsRemainCompatible(GameTestHelper h){
  String[] oldMenuIds={"vazio","base","ferro","ouro","esmeralda","diamante","netherita","ender"};
  for(int i=0;i<oldMenuIds.length;i++)check(h,Tier.fromMenuId(i).id.equals(oldMenuIds[i]),"Existing menu ID changed: "+i);
  check(h,Tier.PROGRESSION.stream().map(Tier::capacity).toList().equals(java.util.List.of(9,27,36,45,63,81,99,135,81)),
      "Chest capacities or progression changed");
  for(Tier t:Tier.values()){
   String id="bausarcanos:bau_"+t.id;
   check(h,net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(ArcaneMod.BLOCKS.get(t).get()).toString().equals(id),"Block ID changed: "+t);
   check(h,net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(ArcaneMod.BLOCKS.get(t).get().asItem()).toString().equals(id),"Item ID changed: "+t);
  }h.succeed();
 }
}
