package br.com.petrick.bausarcanos;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.level.saveddata.SavedData;
public class EnderStorage extends SavedData {
 private final Map<String,SimpleContainer> inventories=new HashMap<>();
 public static EnderStorage get(MinecraftServer server){return server.overworld().getDataStorage().computeIfAbsent(EnderStorage::load,EnderStorage::new,"bausarcanos_ender");}
 public SimpleContainer inventory(UUID owner,int channel){
  if(channel<1||channel>5)throw new IllegalArgumentException("channel");
  return inventories.computeIfAbsent(owner+":"+channel,k->create());
 }
 private SimpleContainer create(){SimpleContainer c=new ArcaneInventory(81);c.addListener(x->setDirty());return c;}
 public static EnderStorage load(CompoundTag tag) {
  EnderStorage data = new EnderStorage();
  CompoundTag channels = tag.getCompound("Channels");
  for (String key : channels.getAllKeys()) {
   SimpleContainer inventory = data.create();
   ArcaneInventory.load(inventory, channels.getCompound(key));
   data.inventories.put(key, inventory);
  }
  return data;
 }
 public CompoundTag save(CompoundTag tag) {
  CompoundTag channels = new CompoundTag();
  inventories.forEach((key, inventory) -> {
   CompoundTag contents = new CompoundTag();
   ArcaneInventory.save(inventory, contents);
   channels.put(key, contents);
  });
  tag.put("Channels", channels);
  return tag;
 }
}
