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
}
