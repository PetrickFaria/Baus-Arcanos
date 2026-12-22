package br.com.petrick.bausarcanos;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector3f;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;

public class ArcaneRenderer implements BlockEntityRenderer<ArcaneChest> {
    private static final RenderType CHEST_LAYER = RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS);
    private final Map<String, ModelFaces> models = new HashMap<>();

    record Face(BakedQuad quad, boolean luminous) {
        int light(int surroundings) { return luminous ? LightTexture.FULL_BRIGHT : surroundings; }
    }

    private record ModelFaces(BakedModel source, List<Face> faces) {}

    public ArcaneRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(ArcaneChest chest, float partial, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        var modelManager = Minecraft.getInstance().getModelManager();
        VertexConsumer vertices = buffers.getBuffer(CHEST_LAYER);
        Tier tier = chest.tier();

        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Vector3f.YP.rotationDegrees(-chest.getBlockState().getValue(ArcaneBlock.FACING).toYRot() + 180));
        pose.translate(-0.5, 0, -0.5);
        String body = "body_" + tier.id;
        draw(body, modelManager.getModel(new ResourceLocation(ArcaneMod.ID, "block/" + body)), tier,
            pose.last(), vertices, light, overlay);

        // The lid, its gem and the rune overlays share the same rear hinge.
        pose.translate(0, LidMotion.HINGE_Y, LidMotion.HINGE_Z);
        pose.mulPose(Vector3f.XP.rotationDegrees(LidMotion.angleDegrees(chest.oldOpenness, chest.openness, partial)));
        pose.translate(0, -LidMotion.HINGE_Y, -LidMotion.HINGE_Z);
        String lid = "lid_" + tier.id;
        draw(lid, modelManager.getModel(new ResourceLocation(ArcaneMod.ID, "block/" + lid)), tier,
            pose.last(), vertices, light, overlay);
        pose.popPose();
    }

    static boolean isLuminous(Tier tier, ResourceLocation sprite) {
        return tier != Tier.VAZIO && sprite.getNamespace().equals(ArcaneMod.ID)
            && (sprite.getPath().equals("block/accent_" + tier.id)
                || sprite.getPath().equals("block/inlay_glow_" + tier.id));
    }

    private void draw(String name, BakedModel model, Tier tier, PoseStack.Pose pose, VertexConsumer vertices,
                      int light, int overlay) {
        ModelFaces cached = models.get(name);
        if (cached == null || cached.source() != model) {
            var quads = new ArrayList<>(model.getQuads(null, null, RandomSource.create(42)));
            for (Direction side : Direction.values()) quads.addAll(model.getQuads(null, side, RandomSource.create(42)));
            cached = new ModelFaces(model, quads.stream().map(quad ->
                new Face(quad, isLuminous(tier, quad.getSprite().getName()))).toList());
            models.put(name, cached);
        }
        // Supply the light explicitly to the entity batch. The baked UV2 is also kept
        // for item rendering, but the world renderer does not depend on merging it.
        for (Face face : cached.faces()) {
            vertices.putBulkData(pose, face.quad(), 1, 1, 1, face.light(light), overlay);
        }
    }
}
