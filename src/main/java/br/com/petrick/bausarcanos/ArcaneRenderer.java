package br.com.petrick.bausarcanos;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.SheetedDecalTextureGenerator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockModelPart;
import net.minecraft.client.renderer.block.model.SimpleModelWrapper;
import net.minecraft.client.renderer.block.model.SingleVariant;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.NeoForgeRenderPipelines;
import net.neoforged.neoforge.client.NeoForgeRenderTypes;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

public final class ArcaneRenderer implements BlockEntityRenderer<ArcaneChest, ArcaneRenderer.State> {
    private static final RenderType EMISSIVE_INLAY = RenderType.create("bausarcanos_emissive_inlay",
        RenderSetup.builder(NeoForgeRenderPipelines.ENTITY_UNLIT_TRANSLUCENT)
            .withTexture("Sampler0", TextureAtlas.LOCATION_BLOCKS)
            .useLightmap()
            .useOverlay()
            .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
            .createRenderSetup());

    private record Parts(StandaloneModelKey<Mesh> body, StandaloneModelKey<Mesh> lid) {}

    private record Mesh(SingleVariant model, List<BakedQuad> lit, List<BakedQuad> emissive, List<BakedQuad> inlay) {
        static Mesh of(BlockModelPart part) {
            var quads = new ArrayList<>(part.getQuads(null));
            for (Direction direction : Direction.values()) quads.addAll(part.getQuads(direction));
            var lit = new ArrayList<BakedQuad>();
            var emissive = new ArrayList<BakedQuad>();
            var inlay = new ArrayList<BakedQuad>();
            for (BakedQuad quad : quads) {
                if (quad.lightEmission() != 15) {
                    lit.add(quad);
                } else {
                    Identifier sprite = quad.sprite().contents().name();
                    if (ArcaneMod.ID.equals(sprite.getNamespace()) && sprite.getPath().startsWith("block/inlay_glow_")) {
                        inlay.add(quad);
                    } else {
                        emissive.add(quad);
                    }
                }
            }
            return new Mesh(new SingleVariant(part), List.copyOf(lit), List.copyOf(emissive), List.copyOf(inlay));
        }
    }

    private static final EnumMap<Tier, Parts> MODEL_STATES = new EnumMap<>(Tier.class);
    private static StandaloneModelKey<Mesh> stackFeet;

    public ArcaneRenderer(BlockEntityRendererProvider.Context context) {}

    static void registerModels(ModelEvent.RegisterStandalone event) {
        MODEL_STATES.clear();
        for (Tier tier : Tier.values()) {
            MODEL_STATES.put(tier, new Parts(registerPart(event, "body_" + tier.id), registerPart(event, "lid_" + tier.id)));
        }
        stackFeet = registerPart(event, "stack_feet");
    }

    private static StandaloneModelKey<Mesh> registerPart(ModelEvent.RegisterStandalone event, String name) {
        var model = Identifier.fromNamespaceAndPath(ArcaneMod.ID, "block/" + name);
        var key = new StandaloneModelKey<Mesh>(model::toString);
        event.register(key, new SimpleUnbakedStandaloneModel<>(model, (resolved, baker) ->
            Mesh.of(SimpleModelWrapper.bake(baker, resolved, BlockModelRotation.IDENTITY))));
        return key;
    }

    public static final class State extends BlockEntityRenderState {
        Direction facing;
        float lidAngle;
        Mesh body;
        Mesh lid;
        Mesh footExtensions;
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
        state.footExtensions = null;
        // The extensions meet the four fixed corner positions only while
        // the lower lid is closed. Keep them clear of its opening path.
        var level = chest.getLevel();
        if (models != null && stackFeet != null && level != null
            && level.getBlockEntity(chest.getBlockPos().below()) instanceof ArcaneChest lower
            && !lower.isRemoved() && LidMotion.angleDegrees(lower.oldOpenness, lower.openness, partial) == 0f) {
            state.footExtensions = manager.getStandaloneModel(stackFeet);
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector queue, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-state.facing.toYRot() + 180));
        pose.translate(-0.5, 0, -0.5);
        submitPart(state.body, state, pose, queue);
        submitPart(state.footExtensions, state, pose, queue);

        pose.translate(0, LidMotion.HINGE_Y, LidMotion.HINGE_Z);
        pose.mulPose(Axis.XP.rotationDegrees(state.lidAngle));
        pose.translate(0, -LidMotion.HINGE_Y, -LidMotion.HINGE_Z);
        submitPart(state.lid, state, pose, queue);
        pose.popPose();
    }

    private static void submitPart(Mesh mesh, State state, PoseStack pose, SubmitNodeCollector queue) {
        if (mesh == null) return;
        int sceneLight = state.lightCoords;
        queue.submitCustomGeometry(pose, RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS),
            (partPose, buffer) -> drawQuads(partPose, buffer, mesh.lit(), sceneLight));
        if (!mesh.emissive().isEmpty()) {
            // The entity cutout pipeline applies directional shading even at maximum lightmap coordinates.
            queue.submitCustomGeometry(pose, NeoForgeRenderTypes.getUnlitUnsortedTranslucent(TextureAtlas.LOCATION_BLOCKS),
                (partPose, buffer) -> drawQuads(partPose, buffer, mesh.emissive(), LightTexture.FULL_BRIGHT));
        }
        if (!mesh.inlay().isEmpty()) {
            // These masks sit almost on the colored inlays. Apply vanilla's view-space depth offset
            // after drawing the casing, so the passes remain distinct without moving the artwork.
            queue.order(1).submitCustomGeometry(pose, EMISSIVE_INLAY,
                (partPose, buffer) -> drawQuads(partPose, buffer, mesh.inlay(), LightTexture.FULL_BRIGHT));
        }
        if (state.breakProgress != null) {
            var breaking = state.breakProgress;
            var stage = ModelBakery.DESTROY_STAGES.get(breaking.progress());
            queue.order(2).submitCustomGeometry(pose, RenderTypes.crumbling(stage), (partPose, buffer) -> {
                var decal = new SheetedDecalTextureGenerator(buffer, breaking.cameraPose(), 1f);
                ModelBlockRenderer.renderModel(partPose, decal, mesh.model(),
                    1f, 1f, 1f, sceneLight, OverlayTexture.NO_OVERLAY);
            });
        }
    }

    private static void drawQuads(PoseStack.Pose pose, VertexConsumer buffer, List<BakedQuad> quads, int light) {
        for (BakedQuad quad : quads) buffer.putBulkData(pose, quad, 1f, 1f, 1f, 1f, light, OverlayTexture.NO_OVERLAY);
    }
}
