package br.com.petrick.bausarcanos;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.*;
public class ArcaneScreen extends AbstractContainerScreen<ArcaneMenu> {
 private static final Identifier TEX=Identifier.withDefaultNamespace("textures/gui/container/generic_54.png");
 private boolean dragging=false;private int requestedRows=9;
 public ArcaneScreen(ArcaneMenu m,Inventory inv,Component title){super(m,inv,title,194,m.height());}
 protected void init(){super.init();inventoryLabelY=menu.inventoryY()-11;requestedRows=fitRows();menu.setData(3,requestedRows);minecraft.gameMode.handleInventoryButtonClick(menu.containerId,200+requestedRows);geometry();}
 private void geometry() {
  menu.layout();
  int currentHeight = menu.height();
  int x = (width - imageWidth) / 2;
  int y = (height - currentHeight) / 2;
  if (imageHeight == currentHeight && leftPos == x && topPos == y) return;
  imageHeight = currentHeight;
  leftPos = x;
  topPos = y;
  inventoryLabelY = menu.inventoryY() - 11;
  updateSlotWidgets();
 }
 private int fitRows(){return Math.clamp((height-156-(menu.tier()==Tier.ENDER?32:0))/18,1,9);}
 public void containerTick(){super.containerTick();int fit=fitRows();if(fit!=requestedRows){requestedRows=fit;menu.setData(3,fit);minecraft.gameMode.handleInventoryButtonClick(menu.containerId,200+fit);}geometry();}
 @Override
 protected void extractLabels(GuiGraphicsExtractor graphics) {
  Component heading = Component.translatable("block.bausarcanos.bau_" + menu.tier().id);
  graphics.text(font, heading, Math.round(GuiVisuals.titleX(imageWidth, font.width(heading))), 6, 0xff404040, false);
  graphics.text(font, playerInventoryTitle, 8, inventoryLabelY, 0xff404040, false);
 }
 @Override
 public void extractBackground(GuiGraphicsExtractor p) {
  geometry();
  super.extractBackground(p);
  p.nextStratum();
  blitPanel(p,leftPos,topPos,0,0,176,17);
  // The vanilla recess starts one texel below its border. Align the artwork
  // to the existing slot positions, keeping the panel's outer edge in place.
  int gridBorder=topPos+ArcaneMenu.STORAGE_Y-1;
  p.fill(GuiPipeline.DEFAULT,leftPos,topPos+17,leftPos+176,gridBorder,0xffc6c6c6);
  p.fill(GuiPipeline.DEFAULT,leftPos,topPos+17,leftPos+1,gridBorder,0xff373737);
  p.fill(GuiPipeline.DEFAULT,leftPos+1,topPos+17,leftPos+3,gridBorder,0xffffffff);
  p.fill(GuiPipeline.DEFAULT,leftPos+173,topPos+17,leftPos+175,gridBorder,0xff555555);
  p.fill(GuiPipeline.DEFAULT,leftPos+175,topPos+17,leftPos+176,gridBorder,0xff373737);

  for(int r=0;r<menu.visibleRows();r++)blitPanel(p,leftPos,gridBorder+r*18,0,17,176,18);
  int inventoryPanel=topPos+menu.inventoryY()-15;
  blitPanel(p,leftPos,inventoryPanel,0,125,176,92);
  blitPanel(p,leftPos,inventoryPanel+92,0,216,176,1);
  blitPanel(p,leftPos,inventoryPanel+93,0,217,176,4);
  panelExtension(p);
  // Gem socket uses the same recessed slot as a vanilla chest.
  blitPanel(p,leftPos+79,topPos+21,7,17,18,18);
  int max=menu.tier().rows-menu.visibleRows();if(max>0){
   int x=leftPos+178,y=topPos+48,h=menu.visibleRows()*18;
   int thumb=GuiVisuals.thumbHeight(h,menu.visibleRows(),menu.tier().rows);
   int off=GuiVisuals.thumbOffset(h,thumb,menu.scroll(),max);
   // Recessed gray track, same hit box and position as before.
   p.fill(GuiPipeline.DEFAULT,x,y,x+12,y+h,0xff373737);
   p.fill(GuiPipeline.DEFAULT,x+1,y+1,x+11,y+h-1,0xff8b8b8b);
   p.fill(GuiPipeline.DEFAULT,x+1,y+1,x+2,y+h-1,0xff555555);
   p.fill(GuiPipeline.DEFAULT,x+10,y+1,x+11,y+h-1,0xffb9b9b9);
   int top=y+off;
   p.fill(GuiPipeline.DEFAULT,x,top,x+12,top+thumb,0xff373737);
   p.fill(GuiPipeline.DEFAULT,x+1,top+1,x+11,top+thumb-1,0xffbcbcbc);
   p.fill(GuiPipeline.DEFAULT,x+1,top+1,x+10,top+2,0xffffffff);
   p.fill(GuiPipeline.DEFAULT,x+1,top+2,x+2,top+thumb-2,0xffe4e4e4);
   p.fill(GuiPipeline.DEFAULT,x+10,top+2,x+11,top+thumb-1,0xff555555);
   p.fill(GuiPipeline.DEFAULT,x+2,top+thumb-2,x+11,top+thumb-1,0xff555555);
   // Mechanical horizontal grip ridges, contained inside the moving piece.
   for(int line=top+4;line<top+thumb-3;line+=3){p.fill(GuiPipeline.DEFAULT,x+3,line,x+9,line+1,0xff666666);p.fill(GuiPipeline.DEFAULT,x+3,line+1,x+9,line+2,0xffdedede);}
  }
  if(menu.tier()==Tier.ENDER){int x=leftPos+75,y=topPos+menu.inventoryY()+82;p.fill(GuiPipeline.DEFAULT,leftPos,y-1,leftPos+176,y+31,0xffc6c6c6);p.fill(GuiPipeline.DEFAULT,x,y,x+27,y+27,0xff555555);p.fill(GuiPipeline.DEFAULT,x+1,y+1,x+26,y+26,0xffaaaaaa);p.fill(GuiPipeline.DEFAULT,x+2,y+2,x+25,y+25,0xffc6c6c6);
   // Show exactly 1..5 eyes, rather than only a stack-count numeral.
   for (int i = 0; i < menu.channel(); i++) {
    GuiVisuals.Eye eye = GuiVisuals.eye(menu.channel(), i);
    p.pose().pushMatrix();
    p.pose().translate(x + eye.x(), y + eye.y()).scale(eye.scale());
    p.item(new ItemStack(Items.ENDER_EYE), 0, 0);
    p.pose().popMatrix();
   }
  }
 }
 private void panelExtension(GuiGraphicsExtractor p){
  // Existing panel ends at x=176; replace its right edge and enclose the approved
  // scrollbar at x=178..190. Slots, hit boxes and the player inventory do not move.
  int x=leftPos+173,right=leftPos+imageWidth,bottom=topPos+imageHeight;
  p.fill(GuiPipeline.DEFAULT,x,topPos,right,bottom,0xffc6c6c6);
  p.fill(GuiPipeline.DEFAULT,x,topPos,right,topPos+1,0xff373737);
  p.fill(GuiPipeline.DEFAULT,x,topPos+1,right-1,topPos+3,0xffffffff);
  p.fill(GuiPipeline.DEFAULT,right-3,topPos+3,right-1,bottom-1,0xff555555);
  p.fill(GuiPipeline.DEFAULT,right-1,topPos,right,bottom,0xff373737);
  p.fill(GuiPipeline.DEFAULT,x,bottom-3,right-1,bottom-1,0xff555555);
  p.fill(GuiPipeline.DEFAULT,x,bottom-1,right,bottom,0xff373737);
 }
 private static void blitPanel(GuiGraphicsExtractor p, int x, int y, int u, int v, int width, int height) {
  p.blit(GuiPipeline.TEXTURED, TEX, x, y, u, v, width, height, 256, 256);
 }
 private void requestScroll(int row){int max=menu.tier().rows-menu.visibleRows();row=Math.clamp(row,0,Math.max(0,max));menu.setData(2,row);minecraft.gameMode.handleInventoryButtonClick(menu.containerId,100+row);}
 public boolean mouseScrolled(double x,double y,double horizontal,double delta){if(menu.tier().rows>menu.visibleRows()){requestScroll(menu.scroll()+(delta<0?1:-1));return true;}return super.mouseScrolled(x,y,horizontal,delta);}
 public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick){double x=event.x(),y=event.y();int button=event.button();if(button==0){if(menu.tier()==Tier.ENDER&&x>=leftPos+75&&x<leftPos+102&&y>=topPos+menu.inventoryY()+82&&y<topPos+menu.inventoryY()+109){minecraft.gameMode.handleInventoryButtonClick(menu.containerId,1);return true;}if(menu.tier().rows>menu.visibleRows()&&x>=leftPos+178&&x<leftPos+191&&y>=topPos+48&&y<topPos+48+menu.visibleRows()*18){dragging=true;dragTo(y);return true;}}return super.mouseClicked(event,doubleClick);}
 private void dragTo(double y){int max=menu.tier().rows-menu.visibleRows();int h=menu.visibleRows()*18;int thumb=GuiVisuals.thumbHeight(h,menu.visibleRows(),menu.tier().rows);requestScroll((int)Math.round((y-topPos-48-thumb/2.0)/Math.max(1,h-thumb)*max));}
 public boolean mouseDragged(MouseButtonEvent event,double dx,double dy){if(dragging){dragTo(event.y());return true;}return super.mouseDragged(event,dx,dy);}
 public boolean mouseReleased(MouseButtonEvent event){dragging=false;return super.mouseReleased(event);}
}
