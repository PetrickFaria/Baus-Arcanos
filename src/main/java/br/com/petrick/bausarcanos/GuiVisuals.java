package br.com.petrick.bausarcanos;

/** Pixel positions only: channels and inventory mappings are handled elsewhere. */
public final class GuiVisuals {
 private GuiVisuals(){}
 public record Eye(float x,float y,float scale){}
 public static Eye eye(int state,int index){return eye(state,index,27f);}
 public static Eye eye(int state,int index,float buttonSize){
  if(state<1||state>5||index<0||index>=state||buttonSize<9)throw new IllegalArgumentException("eye state/index/button size");
  float margin=2f,usable=buttonSize-2*margin,gap=1f;
  if(state==1)return new Eye(margin,margin,usable/16f);
  if(state==5){
   // Use the vanilla sprite's transparent margins to keep all five eyes large.
   // Visible pixels are checked for overlap at GUI scales 1..4.
   margin=1.5f;float size=(float)Math.floor((buttonSize-2*margin)/2.4f),far=buttonSize-margin-size;
   return switch(index){case 0->new Eye(margin,margin,size/16f);case 1->new Eye(far,margin,size/16f);
    case 2->new Eye(margin,far,size/16f);case 3->new Eye(far,far,size/16f);
    default->new Eye((buttonSize-size)/2f,(buttonSize-size)/2f,size/16f);};
  }
  float size=(usable-gap)/2f,far=margin+size+gap;
  if(state==2)return new Eye(index==0?margin:far,(buttonSize-size)/2f,size/16f);
  if(state==3&&index==2)return new Eye((buttonSize-size)/2f,far,size/16f);
  return new Eye(index%2==0?margin:far,index<2?margin:far,size/16f);
 }
 public static float titleX(int panelWidth,int textWidth){return (panelWidth-textWidth)/2f;}
 public static int thumbHeight(int height,int visible,int total){return Math.min(height,18);}
 public static int thumbOffset(int height,int thumb,int scroll,int max){return max<=0?0:(height-thumb)*Math.max(0,Math.min(max,scroll))/max;}
}
