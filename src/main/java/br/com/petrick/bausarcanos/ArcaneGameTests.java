package br.com.petrick.bausarcanos;
import net.minecraft.gametest.framework.*;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
@GameTestHolder(ArcaneMod.ID)
@net.minecraftforge.gametest.PrefixGameTestTemplate(false)
public class ArcaneGameTests {
 private static void check(GameTestHelper h,boolean ok,String message){if(!ok)h.fail(message);}

 private static ArcaneChest place(GameTestHelper h,Tier t){BlockPos p=h.absolutePos(new BlockPos(1,1,1));h.getLevel().setBlock(p,ArcaneMod.BLOCKS.get(t).get().defaultBlockState(),3);return (ArcaneChest)h.getLevel().getBlockEntity(p);}
 @GameTest(template="empty",templateNamespace="bausarcanos")
 public static void rejectsOverflow(GameTestHelper h){ArcaneChest c=place(h,Tier.DIAMANTE);for(int i=0;i<10;i++)c.local.setItem(i,new ItemStack(Items.STONE,i+1));Player p=h.makeMockPlayer();ArcaneMenu m=new ArcaneMenu(1,p.getInventory(),c);m.clicked(81,0,ClickType.PICKUP,p);check(h,c.tier()==Tier.DIAMANTE,"Must refuse 10 occupied slots -> 9");check(h,m.getCarried().isEmpty(),"Gem must not be extracted");for(int i=0;i<10;i++)check(h,c.local.getItem(i).getCount()==i+1,"Contents changed on rejection");m.removed(p);h.succeed();}
 @GameTest(template="empty",templateNamespace="bausarcanos")
 public static void compactsWithoutLoss(GameTestHelper h){ArcaneChest c=place(h,Tier.NETHERITA);c.local.setItem(134,new ItemStack(Items.DIAMOND,37));Player p=h.makeMockPlayer();ArcaneMenu m=new ArcaneMenu(1,p.getInventory(),c);m.clicked(81,0,ClickType.PICKUP,p);check(h,c.tier()==Tier.VAZIO,"Must downgrade");check(h,c.local.getItem(0).is(Items.DIAMOND)&&c.local.getItem(0).getCount()==37,"High slot must be retained");check(h,c.local.getItem(134).isEmpty(),"No duplicate at old slot");check(h,m.getCarried().is(ArcaneMod.GEMS.get(Tier.NETHERITA).get()),"Return exactly one old gem");m.removed(p);h.succeed();}
 @GameTest(template="empty",templateNamespace="bausarcanos")
 public static void swapsGemAtomically(GameTestHelper h){ArcaneChest c=place(h,Tier.DIAMANTE);for(int i=0;i<10;i++)c.local.setItem(i,new ItemStack(Items.APPLE));Player p=h.makeMockPlayer();ArcaneMenu m=new ArcaneMenu(1,p.getInventory(),c);m.setCarried(Tier.FERRO.gem());m.clicked(81,0,ClickType.PICKUP,p);check(h,c.tier()==Tier.FERRO,"Must allow direct replacement with >=10 slots");check(h,m.getCarried().is(ArcaneMod.GEMS.get(Tier.DIAMANTE).get()),"Old gem must return");for(int i=0;i<10;i++)check(h,c.local.getItem(i).is(Items.APPLE),"Contents must remain");m.removed(p);h.succeed();}
 @GameTest(template="empty",templateNamespace="bausarcanos")
 public static void enderChannelsPersist(GameTestHelper h){EnderStorage d=new EnderStorage();var owner=java.util.UUID.randomUUID();var other=java.util.UUID.randomUUID();d.inventory(owner,1).setItem(80,new ItemStack(Items.EMERALD,23));check(h,d.inventory(owner,1)==d.inventory(owner,1),"Same owner/channel must share");check(h,d.inventory(owner,2).isEmpty()&&d.inventory(other,1).isEmpty(),"Channels and owners must be isolated");EnderStorage copy=EnderStorage.load(d.save(new CompoundTag()));check(h,copy.inventory(owner,1).getItem(80).getCount()==23,"Last slot must survive save/load");h.succeed();}
 @GameTest(template="empty",templateNamespace="bausarcanos")
 public static void scrollLastRow(GameTestHelper h){ArcaneChest c=place(h,Tier.NETHERITA);Player p=h.makeMockPlayer();p.setPos(c.getBlockPos().getX()+.5,c.getBlockPos().getY()+.5,c.getBlockPos().getZ()+.5);ArcaneMenu m=new ArcaneMenu(1,p.getInventory(),c);check(h,m.clickMenuButton(p,106),"Scroll packet refused");m.slots.get(80).set(new ItemStack(Items.GOLD_INGOT,64));check(h,c.local.getItem(134).getCount()==64,"Last visible slot must map to storage slot 134");m.removed(p);h.succeed();}

 @GameTest(template="empty",templateNamespace="bausarcanos")
 public static void lightVariantsAndGemChanges(GameTestHelper h){
  for(Tier t:Tier.values())for(var facing:net.minecraft.core.Direction.Plane.HORIZONTAL){
   var state=ArcaneMod.BLOCKS.get(t).get().defaultBlockState().setValue(ArcaneBlock.FACING,facing);
   check(h,state.getLightEmission(h.getLevel(),h.absolutePos(new BlockPos(1,1,1)))==(t==Tier.VAZIO?0:10),"Wrong emission for "+t+" facing "+facing);
  }
  ArcaneChest c=place(h,Tier.VAZIO);Player p=h.makeMockPlayer();ArcaneMenu m=new ArcaneMenu(1,p.getInventory(),c);
  m.setCarried(Tier.DIAMANTE.gem());m.clicked(81,0,ClickType.PICKUP,p);
  check(h,c.getBlockState().getLightEmission(h.getLevel(),c.getBlockPos())==10,"Installing gem must restore emission");
  c.local.setItem(98,new ItemStack(Items.DIAMOND,23));CompoundTag save=c.saveWithFullMetadata();ArcaneChest copy=new ArcaneChest(c.getBlockPos(),c.getBlockState());copy.load(save);
  check(h,copy.local.getItem(98).getCount()==23&&copy.getBlockState().getLightEmission()==10,"Save/load must preserve items and emission");
  m.setCarried(ItemStack.EMPTY);m.clicked(81,0,ClickType.PICKUP,p);
  check(h,c.tier()==Tier.VAZIO&&c.getBlockState().getLightEmission(h.getLevel(),c.getBlockPos())==0,"Extracting gem must remove emission");
  check(h,c.local.getItem(0).getCount()==23,"Light changes must preserve inventory");
  m.removed(p);h.succeed();
 }
 @GameTest(template="empty",templateNamespace="bausarcanos")
 public static void realBlockLightAndOpening(GameTestHelper h){
  ArcaneChest c=place(h,Tier.BASE);c.open();c.close();
  check(h,c.getBlockState().getLightEmission()==10,"Opening/closing must not change emission");
  h.runAfterDelay(20,()->{check(h,h.getLevel().getBrightness(net.minecraft.world.level.LightLayer.BLOCK,c.getBlockPos())>=10,"Native light engine did not receive level 10");h.succeed();});
 }
 @GameTest(template="empty",templateNamespace="bausarcanos")
 public static void channelCyclePreservesContents(GameTestHelper h){
  ArcaneChest c=place(h,Tier.ENDER);Player p=h.makeMockPlayer();p.setPos(c.getBlockPos().getX()+.5,c.getBlockPos().getY()+.5,c.getBlockPos().getZ()+.5);ArcaneMenu m=new ArcaneMenu(1,p.getInventory(),c);
  EnderStorage storage=EnderStorage.get(h.getLevel().getServer());for(int n=1;n<=5;n++)storage.inventory(p.getUUID(),n).setItem(0,new ItemStack(Items.DIAMOND,n));
  for(int n=0;n<5;n++){check(h,m.clickMenuButton(p,1),"Channel click rejected");check(h,c.channel==(n+1)%5+1,"Wrong cyclic channel");}
  for(int n=1;n<=5;n++)check(h,storage.inventory(p.getUUID(),n).getItem(0).getCount()==n,"Channel cycle lost or duplicated contents");m.removed(p);h.succeed();
 }
 @GameTest(template="empty",templateNamespace="bausarcanos")
 public static void guiVisualBounds(GameTestHelper h){
  for(int state=1;state<=5;state++)for(int i=0;i<state;i++){
   var e=GuiVisuals.eye(state,i);float size=16*e.scale();float cx=state==1?13:i==4?13.5f:(i%2==0?5.5f:21.5f);float cy=state==1?13:i==4?13.5f:(i<2?5.5f:21.5f);check(h,e.x()+size/2==cx&&e.y()+size/2==cy,"Approved eye center moved");check(h,size==(state==1?18:8),"Eye was not enlarged");check(h,e.x()>=1&&e.y()>=1&&e.x()+size<=26&&e.y()+size<=26,"Eye outside button");
   for(int k=0;k<i;k++){var other=GuiVisuals.eye(state,k);float os=16*other.scale();boolean overlap=e.x()<other.x()+os&&e.x()+size>other.x()&&e.y()<other.y()+os&&e.y()+size>other.y();check(h,!overlap,"Eye icons overlap");}
  }
  for(int total:new int[]{11,15})for(int visible=1;visible<=9;visible++)for(int scroll=0;scroll<=total-visible;scroll++){
   int height=visible*18,thumb=GuiVisuals.thumbHeight(height,visible,total),offset=GuiVisuals.thumbOffset(height,thumb,scroll,total-visible);
   check(h,offset>=0&&offset+thumb<=height,"Scrollbar thumb outside track");
  }h.succeed();
 }
 @GameTest(template="empty",templateNamespace="bausarcanos")
 public static void lidMotionOpensUp(GameTestHelper h){
  check(h,LidMotion.angleDegrees(0,0,1)==0&&LidMotion.angleDegrees(1,1,1)==90,"Incorrect closed/open endpoint");float last=0;
  for(var facing:net.minecraft.core.Direction.Plane.HORIZONTAL)for(int step=0;step<=100;step++){
   float degrees=LidMotion.angleDegrees(0,1,step/100f);double a=Math.toRadians(degrees);
   double y=LidMotion.HINGE_Y+(10f/16-LidMotion.HINGE_Y)*Math.cos(a)-(1f/16-LidMotion.HINGE_Z)*Math.sin(a);
   check(h,y>=10f/16-0.000001,"Front of lid rotated down for "+facing);
   if(step>0)check(h,degrees>=last,"Opening interpolation must be monotonic");last=degrees;
  }h.succeed();
 }

}
