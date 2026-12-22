package br.com.petrick.bausarcanos;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.resources.ResourceLocation;

public class ArcaneRenderer implements BlockEntityRenderer<ArcaneChest> {
 public ArcaneRenderer(BlockEntityRendererProvider.Context context){}
 public void render(ArcaneChest c,float partial,PoseStack p,MultiBufferSource buffers,int light,int overlay){
  Minecraft mc=Minecraft.getInstance();Tier t=c.tier();p.pushPose();
  p.translate(0.5,0,0.5);p.mulPose(Vector3f.YP.rotationDegrees(-c.getBlockState().getValue(ArcaneBlock.FACING).toYRot()+180));p.translate(-0.5,0,-0.5);
  draw(mc,"body_"+t.id,p,buffers,light,overlay);
  // Positive X rotates the model's NORTH/front (negative Z) upward.
  // Move the hinge to the rear edge; apply the same transform to every lid quad.
  p.translate(0,LidMotion.HINGE_Y,LidMotion.HINGE_Z);
  p.mulPose(Vector3f.XP.rotationDegrees(LidMotion.angleDegrees(c.oldOpenness,c.openness,partial)));
  p.translate(0,-LidMotion.HINGE_Y,-LidMotion.HINGE_Z);
  draw(mc,"lid_"+t.id,p,buffers,light,overlay);p.popPose();
 }
 private void draw(Minecraft mc,String name,PoseStack p,MultiBufferSource buffers,int light,int overlay){
  var model=mc.getModelManager().getModel(new ResourceLocation(ArcaneMod.ID,"block/"+name));
  var renderer=mc.getBlockRenderer().getModelRenderer();
  // Forge bakes the lightmap from the emissivity of each decorated face.
  renderer.renderModel(p.last(),buffers.getBuffer(RenderType.cutout()),null,model,1,1,1,light,overlay);
 }
}
