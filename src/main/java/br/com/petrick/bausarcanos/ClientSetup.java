package br.com.petrick.bausarcanos;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.client.event.*;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.resources.ResourceLocation;
@Mod.EventBusSubscriber(modid=ArcaneMod.ID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public class ClientSetup {
 @SubscribeEvent public static void setup(FMLClientSetupEvent e){e.enqueueWork(()->{MenuScreens.register(ArcaneMod.MENU.get(),ArcaneScreen::new);MenuScreens.register(ArcaneMod.TERMINAL_MENU.get(),ArcaneTerminalScreen::new);BlockEntityRenderers.register(ArcaneMod.CHEST.get(),ArcaneRenderer::new);});}
 @SubscribeEvent public static void terminalLight(ModelEvent.BakingCompleted event){TerminalModelLight.install(event.getModels());}
 @SubscribeEvent public static void models(ModelEvent.RegisterAdditional e){for(Tier t:Tier.values()){e.register(new ResourceLocation(ArcaneMod.ID,"block/body_"+t.id));e.register(new ResourceLocation(ArcaneMod.ID,"block/lid_"+t.id));}}
}
