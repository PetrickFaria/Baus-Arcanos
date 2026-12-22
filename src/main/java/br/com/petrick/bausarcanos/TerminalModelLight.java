package br.com.petrick.bausarcanos;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.QuadTransformers;
import net.minecraftforge.client.model.data.ModelData;

/** Applies maximum light to the separate rune and amethyst masks. */
final class TerminalModelLight extends BakedModelWrapper<BakedModel> {
    private static final ResourceLocation CONNECTOR_RUNES = new ResourceLocation(ArcaneMod.ID, "block/conector_luz");
    private static final ResourceLocation CONNECTOR_AMETHYST = new ResourceLocation(ArcaneMod.ID, "block/conector_ametista_luz");
    private static final ResourceLocation TERMINAL_RUNES = new ResourceLocation(ArcaneMod.ID, "block/central_luz");
    private final Map<BakedQuad, BakedQuad> lit = new ConcurrentHashMap<>();

    private TerminalModelLight(BakedModel model) {
        super(model);
    }

    static void install(Map<ResourceLocation, BakedModel> models) {
        models.replaceAll((id, model) -> {
            String path = id.getPath();
            return id.getNamespace().equals(ArcaneMod.ID) && (path.equals("conector_arcano")
                || path.equals("central_arcana")) ? new TerminalModelLight(model) : model;
        });
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
        return light(originalModel.getQuads(state, side, random));
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data,
                                   RenderType layer) {
        return light(originalModel.getQuads(state, side, random, data, layer));
    }

    private List<BakedQuad> light(List<BakedQuad> quads) {
        return quads.stream().map(quad -> {
            ResourceLocation material = quad.getSprite().getName();
            if (!material.equals(CONNECTOR_RUNES) && !material.equals(TERMINAL_RUNES)
                && !material.equals(CONNECTOR_AMETHYST)) return quad;
            return lit.computeIfAbsent(quad, QuadTransformers.settingMaxEmissivity()::process);
        }).toList();
    }
}
