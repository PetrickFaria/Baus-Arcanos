import br.com.petrick.bausarcanos.Tier;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.JsonOps;
import org.joml.Vector4f;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.pack.PackFormat;
import net.minecraft.world.item.ItemDisplayContext;

/** Regression for the Forge model geometry, emissivity and hand transforms; no OpenGL required. */
public final class VerifyVisualModels {
 public static void main(String[] args) throws Exception{
  var resources = Path.of(args[0], "src/main/resources");
  checkPackMetadata(resources.resolve("pack.mcmeta"));
  var folder = resources.resolve("assets/bausarcanos/models/block");
  int parsed = 0;
  int brightFaces = 0;
  for (Tier tier : Tier.values()) for (String part : List.of("body_", "full_", "lid_")) {
   var model = readModel(folder.resolve(part + tier.id + ".json"));
   if (!model.has("elements") && model.has("parent")) {
    var parent = Identifier.parse(model.get("parent").getAsString());
    model = readModel(folder.getParent().resolve(parent.getPath() + ".json"));
   }
   // The client initializes NeoForge's render-type registry before loading full models.
   // In this headless check, use the same game adapters for elements and item transforms.
   var elements = BlockModel.GSON.fromJson(model.get("elements"), BlockElement[].class);
   require(elements != null && elements.length > 0, "Minecraft model parser returned no elements for " + tier);
   int local = 0;
   for (var element : elements) for (var face : element.faces().values()) {
    boolean glow = tier != Tier.VAZIO && (face.texture().equals("#accent") || face.texture().equals("#glow")
        || face.texture().equals("#eye"));
    require(element.lightEmission() == (glow ? 15 : 0), "Unexpected emissivity for " + face.texture() + " on " + tier);
    if (glow) local++;
   }
   require(tier == Tier.VAZIO ? local == 0 : local > 0, "Missing localized light");
   brightFaces += local;
   parsed++;
  }
  System.out.println("PASS: " + parsed + " chest models and parent references parsed by Minecraft");
  System.out.println("PASS: " + brightFaces + " gem and rune faces emit packed light, every neutral face does not");
  var supports = BlockModel.GSON.fromJson(readModel(folder.resolve("stack_feet.json")).get("elements"), BlockElement[].class);
  require(supports.length == 4, "The stacked chest must have four support extensions");
  for (var support : supports) {
   require(support.from().y() == -1f && support.to().y() == 0f && support.faces().size() == 4,
       "Stacked supports must reach only the lower lid and have no overlapping caps");
  }
  System.out.println("PASS: four 1-unit support extensions parsed by Minecraft");
  checkStaticEmissivity(folder);
  checkHands(folder.resolveSibling("item"));
 }

 private static void checkStaticEmissivity(Path folder) throws Exception {
  for (String name : List.of("conector_arcano", "central_arcana", "central_arcana_instalada")) {
   var model = readModel(folder.resolve(name + ".json"));
   var elements = BlockModel.GSON.fromJson(model.get("elements"), BlockElement[].class);
   var luminousMaterials = name.equals("conector_arcano")
       ? Set.of("#light", "#amethyst", "#amethyst_edge")
       : Set.of("#light", "#square");
   int brightFaces = 0;
   for (var element : elements) for (var face : element.faces().values()) {
    boolean glow = luminousMaterials.contains(face.texture());
    require(element.lightEmission() == (glow ? 15 : 0), "Incorrect light emission for " + name + "/" + face.texture());
    require(element.faceData().ambientOcclusion() != glow, "Incorrect ambient occlusion for " + name + "/" + face.texture());
    if (glow) {
     require(!element.shade(), "Emissive face has directional shading in " + name);
     brightFaces++;
    }
   }
   require(brightFaces > 0, "Missing emissive faces in " + name);
  }
  System.out.println("PASS: connector and terminal details are fullbright without ambient occlusion");
 }

 private static void checkPackMetadata(Path file) throws Exception {
  try (var reader = Files.newBufferedReader(file);
       var versionJson = VerifyVisualModels.class.getResourceAsStream("/version.json")) {
   require(versionJson != null, "Missing Minecraft version.json");
   var versions = JsonParser.parseReader(new InputStreamReader(versionJson, StandardCharsets.UTF_8))
       .getAsJsonObject().getAsJsonObject("pack_version");
   var json = JsonParser.parseReader(reader).getAsJsonObject().get("pack");
   for (var type : PackType.values()) {
    String prefix = type == PackType.CLIENT_RESOURCES ? "resource_" : "data_";
    var version = PackFormat.of(versions.get(prefix + "major").getAsInt(), versions.get(prefix + "minor").getAsInt());
    var formats = PackFormat.packCodec(type).codec().parse(JsonOps.INSTANCE, json).getOrThrow();
    require(formats.isValueInRange(version), "Pack format excludes " + type + " " + version);
   }
  }
  System.out.println("PASS: shared pack.mcmeta is valid for client resources and server data");
 }

 private static JsonObject readModel(Path file) throws Exception {
  try (var reader = Files.newBufferedReader(file)) {
   return JsonParser.parseReader(reader).getAsJsonObject();
  }
 }

 private static ItemTransforms parseTransforms(JsonObject model) {
  return BlockModel.GSON.fromJson(model.get("display"), ItemTransforms.class);
 }

 private static void checkHands(Path items) throws Exception {
  ItemTransforms vanilla;
  String template = "/assets/minecraft/models/item/template_chest.json";
  try (var model = VerifyVisualModels.class.getResourceAsStream(template)) {
   require(model != null, "Missing vanilla chest model: " + template);
   vanilla = parseTransforms(JsonParser.parseReader(new InputStreamReader(model, StandardCharsets.UTF_8)).getAsJsonObject());
  }
  int corners = 0;
  for (Tier tier : Tier.values()) {
   var arcane = parseTransforms(readModel(items.resolve("bau_" + tier.id + ".json")));
   for (var view : List.of(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                          ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, ItemDisplayContext.THIRD_PERSON_LEFT_HAND)) {
    boolean left = view == ItemDisplayContext.FIRST_PERSON_LEFT_HAND || view == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
    var reference = new PoseStack();
    var actual = new PoseStack();
    vanilla.getTransform(view).apply(left, reference.last());
    arcane.getTransform(view).apply(left, actual.last());
    // Coordinates relative to the item pivot. Vanilla's clasp is on +Z,
    // ours on -Z. Compare the casing, excluding projecting decorations.
    for (int x : new int[]{-7, 7}) for (int z : new int[]{-7, 7}) for (int y : new int[]{-8, 6}) {
     var v = new Vector4f(0.5f + x / 16f, 0.5f + y / 16f, 0.5f + z / 16f, 1);
     var a = new Vector4f(0.5f - x / 16f, 0.5f + (y == 6 ? 7f : -8f) / 16f, 0.5f - z / 16f, 1);
     v.mul(reference.last().pose());
     a.mul(actual.last().pose());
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
