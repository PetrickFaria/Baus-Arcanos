package br.com.petrick.bausarcanos;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Vector3f;
import java.util.*;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.*;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.BakedModelWrapper;

public class ArcaneRenderer implements BlockEntityRenderer<ArcaneChest> {
 private final Map<String,Parts> cached=new HashMap<>();
 private record Parts(BakedModel source,BakedModel normal,BakedModel luminous){}
 public ArcaneRenderer(BlockEntityRendererProvider.Context context){}
 public void render(ArcaneChest c,float partial,PoseStack p,MultiBufferSource buffers,int light,int overlay){
  Minecraft mc=Minecraft.getInstance();Tier t=c.tier();p.pushPose();
  p.translate(0.5,0,0.5);p.mulPose(Vector3f.YP.rotationDegrees(-c.getBlockState().getValue(ArcaneBlock.FACING).toYRot()+180));p.translate(-0.5,0,-0.5);
  draw(mc,"body_"+t.id,t,p,buffers,light,overlay);
  // Positive X rotates the model's NORTH/front (negative Z) upward.
  // Move the hinge to the rear edge; apply the same transform to every lid quad.
  p.translate(0,LidMotion.HINGE_Y,LidMotion.HINGE_Z);
  p.mulPose(Vector3f.XP.rotationDegrees(LidMotion.angleDegrees(c.oldOpenness,c.openness,partial)));
  p.translate(0,-LidMotion.HINGE_Y,-LidMotion.HINGE_Z);
  draw(mc,"lid_"+t.id,t,p,buffers,light,overlay);p.popPose();
 }
 private void draw(Minecraft mc,String name,Tier tier,PoseStack p,MultiBufferSource buffers,int light,int overlay){
  BakedModel model=mc.getModelManager().getModel(new ResourceLocation(ArcaneMod.ID,"block/"+name));
  var renderer=mc.getBlockRenderer().getModelRenderer();var vertices=buffers.getBuffer(RenderType.cutout());
  if(tier==Tier.VAZIO){renderer.renderModel(p.last(),vertices,null,model,1,1,1,light,overlay);return;}
  Parts parts=cached.get(name);
  // A resource reload replaces model instances: rebuild the two filtered views then.
  if(parts==null||parts.source()!=model){parts=new Parts(model,new MaterialPart(model,tier,false),new MaterialPart(model,tier,true));cached.put(name,parts);}
  renderer.renderModel(p.last(),vertices,null,parts.normal(),1,1,1,light,overlay);
  // Full-bright is native packed Minecraft light, independent of shaders. Textures
  // and diffuse face shading retain their color, contrast and facets.
  renderer.renderModel(p.last(),vertices,null,parts.luminous(),1,1,1,LightTexture.FULL_BRIGHT,overlay);
 }
 static boolean isColoredSprite(Tier tier,ResourceLocation sprite){return tier!=Tier.VAZIO&&sprite.getNamespace().equals(ArcaneMod.ID)&&sprite.getPath().equals("block/accent_"+tier.id);}
 static class MaterialPart extends BakedModelWrapper<BakedModel> {
  private final Tier tier;private final boolean luminous;
  MaterialPart(BakedModel model,Tier tier,boolean luminous){super(model);this.tier=tier;this.luminous=luminous;}
  protected boolean isLuminous(BakedQuad quad){return isColoredSprite(tier,quad.getSprite().getName());}
  private List<BakedQuad> filter(List<BakedQuad> quads){return quads.stream().filter(q->isLuminous(q)==luminous).collect(Collectors.toList());}
  public List<BakedQuad> getQuads(BlockState state,Direction face,RandomSource random){return filter(originalModel.getQuads(state,face,random));}
  // Forge's renderModel calls this overload. BakedModelWrapper otherwise delegates
  // straight to the unfiltered original and draws the whole model full-bright.
  @Override public List<BakedQuad> getQuads(BlockState state,Direction face,RandomSource random,net.minecraftforge.client.model.data.ModelData data,RenderType type){
   return filter(originalModel.getQuads(state,face,random,data,type));
  }
 }
}
