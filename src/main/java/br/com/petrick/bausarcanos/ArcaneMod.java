package br.com.petrick.bausarcanos;

import java.util.EnumMap;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
@Mod(ArcaneMod.ID)
public class ArcaneMod {
 public static final String ID="bausarcanos";
 public static final DeferredRegister<Block> BLOCK_REG=DeferredRegister.create(ForgeRegistries.BLOCKS,ID);
 public static final DeferredRegister<Item> ITEM_REG=DeferredRegister.create(ForgeRegistries.ITEMS,ID);
 public static final DeferredRegister<BlockEntityType<?>> BE_REG=DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES,ID);
 public static final DeferredRegister<MenuType<?>> MENU_REG=DeferredRegister.create(ForgeRegistries.MENU_TYPES,ID);
 public static final EnumMap<Tier,RegistryObject<Block>> BLOCKS=new EnumMap<>(Tier.class);
 public static final EnumMap<Tier,RegistryObject<Item>> GEMS=new EnumMap<>(Tier.class);
 public static final CreativeModeTab TAB=new CreativeModeTab(ID){public ItemStack makeIcon(){return new ItemStack(BLOCKS.get(Tier.BASE).get());}};
 static {
  for(Tier t:Tier.values()){
   BLOCKS.put(t,BLOCK_REG.register("bau_"+t.id,()->new ArcaneBlock(t)));
   ITEM_REG.register("bau_"+t.id,()->new BlockItem(BLOCKS.get(t).get(),new Item.Properties().tab(TAB)));
   if(t!=Tier.VAZIO)GEMS.put(t,ITEM_REG.register("gema_"+(t==Tier.BASE?"ametista":t==Tier.ENDER?"fim":t.id),()->new Item(new Item.Properties().tab(TAB))));
  }
 }
 public static final RegistryObject<BlockEntityType<ArcaneChest>> CHEST=BE_REG.register("bau_arcano",()->BlockEntityType.Builder.of(ArcaneChest::new,BLOCKS.values().stream().map(RegistryObject::get).toArray(Block[]::new)).build(null));
 public static final RegistryObject<MenuType<ArcaneMenu>> MENU=MENU_REG.register("bau_arcano",()->IForgeMenuType.create(ArcaneMenu::client));
 public static final RegistryObject<Block> CONNECTOR_BLOCK = BLOCK_REG.register("conector_arcano", ArcaneConnectorBlock::new);
 public static final RegistryObject<Block> TERMINAL_BLOCK = BLOCK_REG.register("central_arcana", ArcaneTerminalBlock::new);
 public static final RegistryObject<Item> CONNECTOR_ITEM = ITEM_REG.register("conector_arcano",
     () -> new BlockItem(CONNECTOR_BLOCK.get(), new Item.Properties().tab(TAB)));
 public static final RegistryObject<Item> TERMINAL_ITEM = ITEM_REG.register("central_arcana",
     () -> new BlockItem(TERMINAL_BLOCK.get(), new Item.Properties().tab(TAB)));
 public static final RegistryObject<BlockEntityType<ArcaneConnector>> CONNECTOR_ENTITY = BE_REG.register("conector_arcano",
     () -> BlockEntityType.Builder.of(ArcaneConnector::new, CONNECTOR_BLOCK.get()).build(null));
 public static final RegistryObject<BlockEntityType<ArcaneTerminal>> TERMINAL_ENTITY = BE_REG.register("central_arcana",
     () -> BlockEntityType.Builder.of(ArcaneTerminal::new, TERMINAL_BLOCK.get()).build(null));
 public static final RegistryObject<MenuType<ArcaneTerminalMenu>> TERMINAL_MENU = MENU_REG.register("central_arcana",
     () -> IForgeMenuType.create(ArcaneTerminalMenu::client));
 public ArcaneMod(){var bus=FMLJavaModLoadingContext.get().getModEventBus();BLOCK_REG.register(bus);ITEM_REG.register(bus);BE_REG.register(bus);MENU_REG.register(bus);TerminalPackets.register();}
}
