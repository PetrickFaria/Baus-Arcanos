package br.com.petrick.bausarcanos;

import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.eventbus.api.listener.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;

@Mod.EventBusSubscriber(modid = ArcaneMod.ID, value = Dist.CLIENT)
public final class ClientSetup {
    private static final DeferredRegister<MenuScreens.ScreenConstructor<?, ?>> SCREENS =
        DeferredRegister.create(ClientRegistries.MENU_SCREEN, ArcaneMod.ID);
    private static final DeferredRegister<BlockEntityRendererProvider<?, ?>> RENDERERS =
        DeferredRegister.create(ClientRegistries.BLOCK_ENTITY_RENDERER, ArcaneMod.ID);

    static {
        SCREENS.register("bau_arcano", () -> (MenuScreens.ScreenConstructor<ArcaneMenu, ArcaneScreen>) ArcaneScreen::new);
        SCREENS.register("central_arcana",
            () -> (MenuScreens.ScreenConstructor<ArcaneTerminalMenu, ArcaneTerminalScreen>) ArcaneTerminalScreen::new);
        RENDERERS.register("bau_arcano", () -> (BlockEntityRendererProvider<ArcaneChest, ArcaneRenderer.State>) ArcaneRenderer::new);
    }

    static void register(BusGroup bus) {
        SCREENS.register(bus);
        RENDERERS.register(bus);
    }

    @SubscribeEvent
    public static void models(ModelEvent.RegisterModelStateDefinitions event) {
        ArcaneRenderer.registerModels(event);
    }
}
