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
 private SimpleContainer create(){SimpleContainer c=new SimpleContainer(81);c.addListener(x->setDirty());return c;}
 public static EnderStorage load(CompoundTag tag){EnderStorage d=new EnderStorage();CompoundTag all=tag.getCompound("Channels");for(String key:all.getAllKeys()){SimpleContainer c=d.create();net.minecraft.core.NonNullList<net.minecraft.world.item.ItemStack> items=net.minecraft.core.NonNullList.withSize(81,net.minecraft.world.item.ItemStack.EMPTY);net.minecraft.world.ContainerHelper.loadAllItems(all.getCompound(key),items);for(int i=0;i<81;i++)c.setItem(i,items.get(i));d.inventories.put(key,c);}return d;}
 public CompoundTag save(CompoundTag tag){CompoundTag all=new CompoundTag();inventories.forEach((key,c)->{var items=net.minecraft.core.NonNullList.withSize(81,net.minecraft.world.item.ItemStack.EMPTY);for(int i=0;i<81;i++)items.set(i,c.getItem(i));CompoundTag t=new CompoundTag();net.minecraft.world.ContainerHelper.saveAllItems(t,items);all.put(key,t);});tag.put("Channels",all);return tag;}
}
