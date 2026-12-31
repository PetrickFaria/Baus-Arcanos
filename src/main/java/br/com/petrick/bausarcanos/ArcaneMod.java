package br.com.petrick.bausarcanos;

import java.util.EnumMap;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
@Mod(ArcaneMod.ID)
public class ArcaneMod {
 static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
 public static final String ID="bausarcanos";
 public static final DeferredRegister<Block> BLOCK_REG=DeferredRegister.create(Registries.BLOCK,ID);
 public static final DeferredRegister<Item> ITEM_REG=DeferredRegister.create(Registries.ITEM,ID);
 public static final DeferredRegister<BlockEntityType<?>> BE_REG=DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,ID);
 public static final DeferredRegister<MenuType<?>> MENU_REG=DeferredRegister.create(Registries.MENU,ID);
 public static final EnumMap<Tier,DeferredHolder<Block, Block>> BLOCKS=new EnumMap<>(Tier.class);
 public static final EnumMap<Tier,DeferredHolder<Item, Item>> GEMS=new EnumMap<>(Tier.class);
 private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
 public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register(ID, () -> CreativeModeTab.builder()
   .title(Component.translatable("itemGroup.bausarcanos"))
   .icon(() -> BLOCKS.get(Tier.BASE).get().asItem().getDefaultInstance())
   .displayItems((parameters, output) -> {
     Tier.PROGRESSION.forEach(tier -> output.accept(BLOCKS.get(tier).get()));
     Tier.PROGRESSION.stream().filter(GEMS::containsKey).forEach(tier -> output.accept(GEMS.get(tier).get()));
     output.accept(ArcaneMod.CONNECTOR_ITEM.get());
     output.accept(ArcaneMod.TERMINAL_ITEM.get());
   }).build());
 static {
  for(Tier t:Tier.values()){
   String chestId = "bau_" + t.id;
   BLOCKS.put(t, BLOCK_REG.register(chestId, () -> new ArcaneBlock(t, blockProperties(chestId)
     .noOcclusion().lightLevel(state -> state.getValue(ArcaneBlock.TIER) == Tier.VAZIO ? 0 : 10))));
   ITEM_REG.register(chestId, () -> new BlockItem(BLOCKS.get(t).get(), itemProperties(chestId).useBlockDescriptionPrefix()));
   if (t != Tier.VAZIO) {
    String gemId = "gema_" + (t == Tier.BASE ? "ametista" : t == Tier.ENDER ? "fim" : t.id);
    GEMS.put(t, ITEM_REG.register(gemId, () -> new Item(itemProperties(gemId))));
   }
  }
 }
 public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ArcaneChest>> CHEST=BE_REG.register("bau_arcano",()->new BlockEntityType<>(ArcaneChest::new, BLOCKS.values().stream().map(DeferredHolder::get).collect(Collectors.toUnmodifiableSet())));
 public static final DeferredHolder<MenuType<?>, MenuType<ArcaneMenu>> MENU=MENU_REG.register("bau_arcano",()->IMenuTypeExtension.create(ArcaneMenu::client));
 public static final DeferredHolder<Block, Block> CONNECTOR_BLOCK = BLOCK_REG.register("conector_arcano", () -> new ArcaneConnectorBlock(blockProperties("conector_arcano")));
 public static final DeferredHolder<Block, Block> TERMINAL_BLOCK = BLOCK_REG.register("central_arcana", () -> new ArcaneTerminalBlock(blockProperties("central_arcana").strength(2).noOcclusion()));
 public static final DeferredHolder<Item, Item> CONNECTOR_ITEM = ITEM_REG.register("conector_arcano",
     () -> new BlockItem(CONNECTOR_BLOCK.get(), itemProperties("conector_arcano").useBlockDescriptionPrefix()));
 public static final DeferredHolder<Item, Item> TERMINAL_ITEM = ITEM_REG.register("central_arcana",
     () -> new BlockItem(TERMINAL_BLOCK.get(), itemProperties("central_arcana").useBlockDescriptionPrefix()));
 public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ArcaneConnector>> CONNECTOR_ENTITY = BE_REG.register("conector_arcano",
     () -> new BlockEntityType<>(ArcaneConnector::new, Set.of(CONNECTOR_BLOCK.get())));
 public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ArcaneTerminal>> TERMINAL_ENTITY = BE_REG.register("central_arcana",
     () -> new BlockEntityType<>(ArcaneTerminal::new, Set.of(TERMINAL_BLOCK.get())));
 public static final DeferredHolder<MenuType<?>, MenuType<ArcaneTerminalMenu>> TERMINAL_MENU = MENU_REG.register("central_arcana",
     () -> IMenuTypeExtension.create(ArcaneTerminalMenu::client));
 private static Block.Properties blockProperties(String id) {
  return Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(ID, id))).mapColor(MapColor.METAL).strength(3.5f).sound(SoundType.METAL);
 }
 private static Item.Properties itemProperties(String id) {
  return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(ID, id)));
 }
 public ArcaneMod(IEventBus bus) {
  BLOCK_REG.register(bus);
  ITEM_REG.register(bus);
  BE_REG.register(bus);
  MENU_REG.register(bus);
  TABS.register(bus);
  ArcaneTestFunctions.register(bus);
  bus.addListener(TerminalPackets::register);
  bus.addListener(ArcaneMod::registerCapabilities);
 }
 private static void registerCapabilities(RegisterCapabilitiesEvent event) {
  event.registerBlockEntity(Capabilities.Item.BLOCK, CHEST.get(), (chest, side) -> chest.automation());
 }
}
