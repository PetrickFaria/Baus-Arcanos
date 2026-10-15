package br.com.petrick.bausarcanos;

import java.util.*;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;

/** Regression for the actual five-argument Forge getQuads dispatch; no OpenGL required. */
public final class VerifyVisualModels {
 public static void main(String[] args) throws Exception{
  var colored=new BakedQuad(new int[32],1,Direction.NORTH,null,false);
  var metal=new BakedQuad(new int[32],0,Direction.NORTH,null,false);
  var gold=new BakedQuad(new int[32],2,Direction.NORTH,null,false);
  List<BakedQuad> source=List.of(colored,metal,gold);
  BakedModel model=new BakedModelWrapper<BakedModel>(null){
   public List<BakedQuad> getQuads(BlockState s,Direction d,RandomSource r){return source;}
   public List<BakedQuad> getQuads(BlockState s,Direction d,RandomSource r,ModelData md,RenderType rt){return source;}
  };
  int calls=0;
  for(Tier tier:Tier.values()){
   ArcaneRenderer.MaterialPart normal=new ArcaneRenderer.MaterialPart(model,tier,false){protected boolean isLuminous(BakedQuad q){return tier!=Tier.VAZIO&&q.getTintIndex()==1;}};
   ArcaneRenderer.MaterialPart glow=new ArcaneRenderer.MaterialPart(model,tier,true){protected boolean isLuminous(BakedQuad q){return tier!=Tier.VAZIO&&q.getTintIndex()==1;}};
   for(Direction face:new Direction[]{null,Direction.NORTH,Direction.SOUTH,Direction.EAST,Direction.WEST,Direction.UP,Direction.DOWN}){
    var random=RandomSource.create(42);int expected=tier==Tier.VAZIO?0:1;
    var g=glow.getQuads(null,face,random,ModelData.EMPTY,null);
    var n=normal.getQuads(null,face,random,ModelData.EMPTY,null);
    require(g.size()==expected,"Forge path emitted complete model for "+tier);
    require(n.size()==source.size()-expected,"Normal pass lost neutral faces");
    require(Collections.disjoint(g,n),"Faces drawn in both passes");
    require(glow.getQuads(null,face,random).equals(g)&&normal.getQuads(null,face,random).equals(n),"Vanilla/Forge selection differs");calls+=4;
   }
   for(String tex:new String[]{"panel","metal","dark","gold","black","eye_white"})require(!ArcaneRenderer.isColoredSprite(tier,new ResourceLocation(ArcaneMod.ID,"block/"+tex)),"Neutral material emitted: "+tex);
   for(Tier color:Tier.values())require(ArcaneRenderer.isColoredSprite(tier,new ResourceLocation(ArcaneMod.ID,"block/accent_"+color.id))==(tier!=Tier.VAZIO&&tier==color),"Wrong variant's accent emitted");
  }
  int parsed=0;
  var folder=java.nio.file.Path.of(args[0],"src/main/resources/assets/bausarcanos/models/block");
  for(Tier tier:Tier.values())for(String part:new String[]{"body_","full_","lid_"}){
   var json=java.nio.file.Files.readString(folder.resolve(part+tier.id+".json"));
   var blockModel=net.minecraft.client.renderer.block.model.BlockModel.fromString(json);
   require(!blockModel.getElements().isEmpty(),"Minecraft model parser returned no elements");parsed++;
  }
  System.out.println("PASS: "+parsed+" interior models parsed by Minecraft");
  System.out.println("PASS: "+calls+" real vanilla/Forge getQuads dispatches; localized materials, neutral exclusion and Vazio");
 }
 private static void require(boolean value,String message){if(!value)throw new AssertionError(message);}
}
