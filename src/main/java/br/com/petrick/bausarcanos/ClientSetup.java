package br.com.petrick.bausarcanos;

import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.eventbus.api.listener.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = ArcaneMod.ID, value = Dist.CLIENT)
public final class ClientSetup {
    @SubscribeEvent
    public static void screens(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            MenuScreens.register(ArcaneMod.MENU.get(), ArcaneScreen::new);
            MenuScreens.register(ArcaneMod.TERMINAL_MENU.get(), ArcaneTerminalScreen::new);
        });
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ArcaneMod.CHEST.get(), ArcaneRenderer::new);
    }

    @SubscribeEvent
    public static void models(ModelEvent.RegisterModelStateDefinitions event) {
        ArcaneRenderer.registerModels(event);
    }
}
