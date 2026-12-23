package br.com.petrick.bausarcanos;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.SheetedDecalTextureGenerator;
import com.mojang.math.Axis;
import java.util.EnumMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

public final class ArcaneRenderer implements BlockEntityRenderer<ArcaneChest, ArcaneRenderer.State> {
    private record Parts(StandaloneModelKey<BlockStateModel> body, StandaloneModelKey<BlockStateModel> lid) {}

    private static final EnumMap<Tier, Parts> MODEL_STATES = new EnumMap<>(Tier.class);

    public ArcaneRenderer(BlockEntityRendererProvider.Context context) {}

    static void registerModels(ModelEvent.RegisterStandalone event) {
        MODEL_STATES.clear();
        for (Tier tier : Tier.values()) {
            MODEL_STATES.put(tier, new Parts(registerPart(event, "body_" + tier.id), registerPart(event, "lid_" + tier.id)));
        }
    }

    private static StandaloneModelKey<BlockStateModel> registerPart(ModelEvent.RegisterStandalone event, String name) {
        var model = Identifier.fromNamespaceAndPath(ArcaneMod.ID, "block/" + name);
        var key = new StandaloneModelKey<BlockStateModel>(model::toString);
        event.register(key, SimpleUnbakedStandaloneModel.blockStateModel(model));
        return key;
    }

    public static final class State extends BlockEntityRenderState {
        Direction facing;
        float lidAngle;
        BlockStateModel body;
        BlockStateModel lid;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ArcaneChest chest, State state, float partial, Vec3 camera, CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(chest, state, partial, camera, crumbling);
        state.facing = chest.getBlockState().getValue(ArcaneBlock.FACING);
        state.lidAngle = LidMotion.angleDegrees(chest.oldOpenness, chest.openness, partial);
        Parts models = MODEL_STATES.get(chest.tier());
        var manager = Minecraft.getInstance().getModelManager();
        state.body = models == null ? null : manager.getStandaloneModel(models.body());
        state.lid = models == null ? null : manager.getStandaloneModel(models.lid());
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector queue, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-state.facing.toYRot() + 180));
        pose.translate(-0.5, 0, -0.5);
        submitPart(state.body, state, pose, queue);

        pose.translate(0, LidMotion.HINGE_Y, LidMotion.HINGE_Z);
        pose.mulPose(Axis.XP.rotationDegrees(state.lidAngle));
        pose.translate(0, -LidMotion.HINGE_Y, -LidMotion.HINGE_Z);
        submitPart(state.lid, state, pose, queue);
        pose.popPose();
    }

    private static void submitPart(BlockStateModel model, State state, PoseStack pose, SubmitNodeCollector queue) {
        if (model == null) return;
        queue.submitBlockModel(pose, RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS), model,
            1f, 1f, 1f, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        if (state.breakProgress != null) {
            var stage = ModelBakery.DESTROY_STAGES.get(state.breakProgress.progress());
            queue.submitCustomGeometry(pose, RenderTypes.crumbling(stage), (partPose, buffer) -> {
                var decal = new SheetedDecalTextureGenerator(buffer,
                    state.breakProgress.cameraPose(), 1f);
                ModelBlockRenderer.renderModel(partPose, decal, model,
                    1f, 1f, 1f, state.lightCoords, OverlayTexture.NO_OVERLAY);
            });
        }
    }
}
