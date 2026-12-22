package br.com.petrick.bausarcanos;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.ModelEvent;

public final class ArcaneRenderer implements BlockEntityRenderer<ArcaneChest, ArcaneRenderer.State> {
    private record Parts(BlockState body, BlockState lid) {}
    private record BakedParts(BlockStateModel source, List<BlockStateModelPart> parts) {}

    private static final int[] NO_TINTS = {};
    private static final EnumMap<Tier, Parts> MODEL_STATES = new EnumMap<>(Tier.class);
    private final java.util.Map<BlockState, BakedParts> baked = new java.util.IdentityHashMap<>();

    public ArcaneRenderer(BlockEntityRendererProvider.Context context) {}

    static void registerModels(ModelEvent.RegisterModelStateDefinitions event) {
        MODEL_STATES.clear();
        for (Tier tier : Tier.values()) {
            MODEL_STATES.put(tier, new Parts(registerPart(event, "body_" + tier.id), registerPart(event, "lid_" + tier.id)));
        }
    }

    private static BlockState registerPart(ModelEvent.RegisterModelStateDefinitions event, String name) {
        var definition = new StateDefinition.Builder<Block, BlockState>(Blocks.AIR).create(Block::defaultBlockState, BlockState::new);
        event.register(Identifier.fromNamespaceAndPath(ArcaneMod.ID, name), definition);
        return definition.any();
    }

    public static final class State extends BlockEntityRenderState {
        Direction facing;
        float lidAngle;
        List<BlockStateModelPart> body = List.of();
        List<BlockStateModelPart> lid = List.of();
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
        if (models == null) return;
        state.body = bakedParts(models.body());
        state.lid = bakedParts(models.lid());
    }

    private List<BlockStateModelPart> bakedParts(BlockState state) {
        BlockStateModel model = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state);
        BakedParts cached = baked.get(state);
        if (cached != null && cached.source() == model) return cached.parts();
        var parts = new ArrayList<BlockStateModelPart>();
        model.collectParts(RandomSource.create(42), parts);
        cached = new BakedParts(model, List.copyOf(parts));
        baked.put(state, cached);
        return cached.parts();
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector queue, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.rotate(Axis.YP.rotationDegrees(-state.facing.toYRot() + 180));
        pose.translate(-0.5, 0, -0.5);
        submitPart(state.body, state, pose, queue);

        pose.translate(0, LidMotion.HINGE_Y, LidMotion.HINGE_Z);
        pose.rotate(Axis.XP.rotationDegrees(state.lidAngle));
        pose.translate(0, -LidMotion.HINGE_Y, -LidMotion.HINGE_Z);
        submitPart(state.lid, state, pose, queue);
        pose.popPose();
    }

    private static void submitPart(List<BlockStateModelPart> parts, State state, PoseStack pose, SubmitNodeCollector queue) {
        queue.submitBlockModel(pose, RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS), parts,
            NO_TINTS, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        if (state.breakProgress != null) {
            queue.submitBreakingBlockModel(pose, parts, state.breakProgress.progress(), false);
        }
    }
}
