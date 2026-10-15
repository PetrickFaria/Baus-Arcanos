package br.com.petrick.bausarcanos;

/** Pixel positions only: channels and inventory mappings are handled elsewhere. */
public final class GuiVisuals {
 private GuiVisuals(){}
 public record Eye(float x,float y,float scale){}
 public static Eye eye(int state,int index){
  if(state<1||state>5||index<0||index>=state)throw new IllegalArgumentException("eye state/index");
  if(state==1)return new Eye(4,4,1.125f); // 18 px, same approved center (13,13).
  // Eight-pixel icons, enlarged around the existing centers (5.5/21.5/13.5).
  // Diagonal separation also keeps the center eye clear of all four corners.
  return switch(index){case 0->new Eye(1.5f,1.5f,.5f);case 1->new Eye(17.5f,1.5f,.5f);
   case 2->new Eye(1.5f,17.5f,.5f);case 3->new Eye(17.5f,17.5f,.5f);default->new Eye(9.5f,9.5f,.5f);};
 }
 public static int thumbHeight(int height,int visible,int total){return Math.min(height,18);}
 public static int thumbOffset(int height,int thumb,int scroll,int max){return max<=0?0:(height-thumb)*Math.max(0,Math.min(max,scroll))/max;}
}
