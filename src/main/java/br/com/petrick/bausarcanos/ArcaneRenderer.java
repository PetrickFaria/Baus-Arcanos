package br.com.petrick.bausarcanos;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.resources.model.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
public class ArcaneRenderer implements BlockEntityRenderer<ArcaneChest> {
 public ArcaneRenderer(BlockEntityRendererProvider.Context context){}
 public void render(ArcaneChest c,float partial,PoseStack p,MultiBufferSource buffers,int light,int overlay){
  Minecraft mc=Minecraft.getInstance();Tier t=c.tier();p.pushPose();p.translate(0.5,0,0.5);p.mulPose(Vector3f.YP.rotationDegrees(-c.getBlockState().getValue(ArcaneBlock.FACING).toYRot()+180));p.translate(-0.5,0,-0.5);
  draw(mc,"body_"+t.id,p,buffers,light,overlay);
  float a=Mth.lerp(partial,c.oldOpenness,c.openness);a=1-(float)Math.pow(1-a,3);
  p.translate(0,10.0/16,14.0/16);p.mulPose(Vector3f.XP.rotationDegrees(-a*90));p.translate(0,-10.0/16,-14.0/16);draw(mc,"lid_"+t.id,p,buffers,light,overlay);p.popPose();
 }
 private void draw(Minecraft mc,String name,PoseStack p,MultiBufferSource buffers,int light,int overlay){BakedModel model=mc.getModelManager().getModel(new ResourceLocation(ArcaneMod.ID,"block/"+name));mc.getBlockRenderer().getModelRenderer().renderModel(p.last(),buffers.getBuffer(RenderType.cutout()),null,model,1,1,1,light,overlay);}
}
