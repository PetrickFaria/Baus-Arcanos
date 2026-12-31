package br.com.petrick.bausarcanos;

import java.util.List;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
public enum Tier implements StringRepresentable {
 // Existing ordinals travel in the menu packets. Append new tiers here and order them separately for display.
 VAZIO("vazio",1), BASE("base",3), FERRO("ferro",5), OURO("ouro",7), ESMERALDA("esmeralda",9), DIAMANTE("diamante",11), NETHERITA("netherita",15), ENDER("ender",9), COBRE("cobre",4);
 static final List<Tier> PROGRESSION=List.of(VAZIO,BASE,COBRE,FERRO,OURO,ESMERALDA,DIAMANTE,NETHERITA,ENDER);
 private static final Tier[] MENU_TIERS=values();
 public final String id; public final int rows;
 Tier(String id,int rows){this.id=id;this.rows=rows;}
 public String getSerializedName(){return id;}
 public int capacity(){return rows*9;}
 static Tier fromMenuId(int id){return MENU_TIERS[Math.clamp(id,0,MENU_TIERS.length-1)];}
 public ItemStack gem(){return this==VAZIO?ItemStack.EMPTY:new ItemStack(ArcaneMod.GEMS.get(this).get());}
 public static Tier fromGem(ItemStack s){if(s.isEmpty())return VAZIO;for(Tier t:values())if(t!=VAZIO&&s.is(ArcaneMod.GEMS.get(t).get()))return t;return null;}
}
