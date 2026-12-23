package br.com.petrick.bausarcanos;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

@EventBusSubscriber(modid = ArcaneMod.ID, value = Dist.CLIENT)
public final class ClientSetup {
    @SubscribeEvent
    public static void screens(RegisterMenuScreensEvent event) {
        event.register(ArcaneMod.MENU.get(), ArcaneScreen::new);
        event.register(ArcaneMod.TERMINAL_MENU.get(), ArcaneTerminalScreen::new);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ArcaneMod.CHEST.get(), ArcaneRenderer::new);
    }

    @SubscribeEvent
    public static void models(ModelEvent.RegisterStandalone event) {
        ArcaneRenderer.registerModels(event);
    }

    @SubscribeEvent
    public static void payloads(RegisterClientPayloadHandlersEvent event) {
        event.register(TerminalPackets.Page.TYPE, (page, context) -> ArcaneTerminalScreen.receive(page));
    }
}
