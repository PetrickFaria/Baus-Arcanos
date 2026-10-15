package br.com.petrick.bausarcanos;

/** Pixel positions only: channels and inventory mappings are handled elsewhere. */
public final class GuiVisuals {
 private GuiVisuals(){}
 public record Eye(float x,float y,float scale){}
 public static Eye eye(int state,int index){
  if(state<1||state>5||index<0||index>=state)throw new IllegalArgumentException("eye state/index");
  if(state==1)return new Eye(5,5,1f); // Preserve the approved single eye exactly.
  // Seven-pixel icons; corner boxes [2,9]/[18,25], center [10,17].
  // Diagonal separation also keeps the center eye clear of all four corners.
  return switch(index){case 0->new Eye(2,2,.4375f);case 1->new Eye(18,2,.4375f);
   case 2->new Eye(2,18,.4375f);case 3->new Eye(18,18,.4375f);default->new Eye(10,10,.4375f);};
 }
 public static int thumbHeight(int height,int visible,int total){return Math.min(height,18);}
 public static int thumbOffset(int height,int thumb,int scroll,int max){return max<=0?0:(height-thumb)*Math.max(0,Math.min(max,scroll))/max;}
}
