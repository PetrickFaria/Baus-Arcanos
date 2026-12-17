package br.com.petrick.bausarcanos;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector4f;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.zip.ZipFile;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.block.model.ItemTransforms.TransformType;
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
  checkHands(folder.resolveSibling("item"), args[1]);
 }

 private static void checkHands(Path items, String client) throws Exception {
  ItemTransforms vanilla;
  try (var jar = new ZipFile(client)) {
   var entry = jar.getEntry("assets/minecraft/models/item/chest.json");
   vanilla = BlockModel.fromStream(new InputStreamReader(jar.getInputStream(entry), StandardCharsets.UTF_8)).getTransforms();
  }
  int corners = 0;
  for (Tier tier : Tier.values()) {
   String json = Files.readString(items.resolve("bau_" + tier.id + ".json"));
   var arcane = BlockModel.fromString(json).getTransforms();
   for (var view : List.of(TransformType.FIRST_PERSON_RIGHT_HAND, TransformType.FIRST_PERSON_LEFT_HAND,
                          TransformType.THIRD_PERSON_RIGHT_HAND, TransformType.THIRD_PERSON_LEFT_HAND)) {
    boolean left = view == TransformType.FIRST_PERSON_LEFT_HAND || view == TransformType.THIRD_PERSON_LEFT_HAND;
    var reference = new PoseStack();
    var actual = new PoseStack();
    vanilla.getTransform(view).apply(left, reference);
    arcane.getTransform(view).apply(left, actual);
    // Coordinates relative to the item pivot. Vanilla's clasp is on +Z,
    // ours on -Z. Compare the casing, excluding projecting decorations.
    for (int x : new int[]{-7, 7}) for (int z : new int[]{-7, 7}) for (int y : new int[]{-8, 6}) {
     var v = new Vector4f(x / 16f, y / 16f, z / 16f, 1);
     var a = new Vector4f(-x / 16f, (y == 6 ? 6.5f : -8f) / 16f, -z / 16f, 1);
     v.transform(reference.last().pose());
     a.transform(actual.last().pose());
     require(Math.abs(v.x()-a.x()) < 1e-6 && Math.abs(v.y()-a.y()) < 1e-6 && Math.abs(v.z()-a.z()) < 1e-6,
             tier + " " + view + " expected " + v + ", found " + a);
     corners++;
    }
   }
  }
  System.out.println("PASS: " + corners + " casing corners match vanilla via Minecraft hand transforms");
 }
 private static void require(boolean value,String message){if(!value)throw new AssertionError(message);}
}
