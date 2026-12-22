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

/** Regression for the Forge model geometry, emissivity and hand transforms; no OpenGL required. */
public final class VerifyVisualModels {
 public static void main(String[] args) throws Exception{
  var folder = Path.of(args[0],"src/main/resources/assets/bausarcanos/models/block");
  int parsed = 0;
  int brightFaces = 0;
  for (Tier tier : Tier.values()) for (String part : List.of("body_", "full_", "lid_")) {
   var model = BlockModel.fromString(Files.readString(folder.resolve(part + tier.id + ".json")));
   if (model.getParentLocation() != null) {
    Path parent = folder.getParent().resolve(model.getParentLocation().getPath() + ".json");
    model.parent = BlockModel.fromString(Files.readString(parent));
   }
   require(!model.getElements().isEmpty(),"Minecraft model parser returned no elements for " + tier);
   int local = 0;
   for (var element : model.getElements()) for (var face : element.faces.values()) {
    boolean glow = tier != Tier.VAZIO && (face.texture.equals("#accent") || face.texture.equals("#glow"));
    require(face.emissivity == (glow ? 15 : 0), "Unexpected emissivity for " + face.texture + " on " + tier);
    if (glow) local++;
   }
   require(tier == Tier.VAZIO ? local == 0 : local > 0, "Missing localized light");
   brightFaces += local;
   parsed++;
  }
  System.out.println("PASS: " + parsed + " chest models and parent references parsed by Minecraft");
  System.out.println("PASS: " + brightFaces + " gem and rune faces emit packed light, every neutral face does not");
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
