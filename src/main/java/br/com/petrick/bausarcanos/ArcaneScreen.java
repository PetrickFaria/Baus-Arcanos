package br.com.petrick.bausarcanos;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.*;
import net.minecraft.util.Mth;
public class ArcaneScreen extends AbstractContainerScreen<ArcaneMenu> {
 private static final ResourceLocation TEX=new ResourceLocation("textures/gui/container/generic_54.png");
 private boolean dragging=false;private int requestedRows=9;
 public ArcaneScreen(ArcaneMenu m,Inventory inv,Component title){super(m,inv,title);imageWidth=194;imageHeight=m.height();}
 protected void init(){super.init();requestedRows=fitRows();menu.setData(3,requestedRows);minecraft.gameMode.handleInventoryButtonClick(menu.containerId,200+requestedRows);geometry();}
 private void geometry(){menu.layout();imageHeight=menu.height();leftPos=(width-imageWidth)/2;topPos=(height-imageHeight)/2;inventoryLabelY=menu.inventoryY()-11;}
 private int fitRows(){return Mth.clamp((height-156-(menu.tier()==Tier.ENDER?32:0))/18,1,9);}
 public void containerTick(){super.containerTick();int fit=fitRows();if(fit!=requestedRows){requestedRows=fit;menu.setData(3,fit);minecraft.gameMode.handleInventoryButtonClick(menu.containerId,200+fit);}geometry();}
 public void render(PoseStack pose,int x,int y,float partial){renderBackground(pose);geometry();super.render(pose,x,y,partial);renderTooltip(pose,x,y);}
 protected void renderLabels(PoseStack p,int x,int y){Component heading=Component.translatable("block.bausarcanos.bau_"+menu.tier().id);font.draw(p,heading,GuiVisuals.titleX(imageWidth,font.width(heading)),6,4210752);font.draw(p,playerInventoryTitle,8,inventoryLabelY,4210752);}
 protected void renderBg(PoseStack p,float f,int mx,int my){
  RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getPositionTexShader);RenderSystem.setShaderColor(1,1,1,1);RenderSystem.setShaderTexture(0,TEX);
  blit(p,leftPos,topPos,0,0,176,17);
  // The vanilla recess starts one texel below its border. Align the artwork
  // to the existing slot positions, keeping the panel's outer edge in place.
  int gridBorder=topPos+ArcaneMenu.STORAGE_Y-1;
  fill(p,leftPos,topPos+17,leftPos+176,gridBorder,0xffc6c6c6);
  fill(p,leftPos,topPos+17,leftPos+1,gridBorder,0xff373737);
  fill(p,leftPos+1,topPos+17,leftPos+3,gridBorder,0xffffffff);
  fill(p,leftPos+173,topPos+17,leftPos+175,gridBorder,0xff555555);
  fill(p,leftPos+175,topPos+17,leftPos+176,gridBorder,0xff373737);
  RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getPositionTexShader);RenderSystem.setShaderTexture(0,TEX);
  for(int r=0;r<menu.visibleRows();r++)blit(p,leftPos,gridBorder+r*18,0,17,176,18);
  int inventoryPanel=topPos+menu.inventoryY()-15;
  blit(p,leftPos,inventoryPanel,0,125,176,92);
  blit(p,leftPos,inventoryPanel+92,0,216,176,1);
  blit(p,leftPos,inventoryPanel+93,0,217,176,4);
  panelExtension(p);RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getPositionTexShader);RenderSystem.setShaderColor(1,1,1,1);RenderSystem.setShaderTexture(0,TEX);
  // Gem socket uses the same recessed slot as a vanilla chest.
  blit(p,leftPos+79,topPos+21,7,17,18,18);
  int max=menu.tier().rows-menu.visibleRows();if(max>0){
   int x=leftPos+178,y=topPos+48,h=menu.visibleRows()*18;
   int thumb=GuiVisuals.thumbHeight(h,menu.visibleRows(),menu.tier().rows);
   int off=GuiVisuals.thumbOffset(h,thumb,menu.scroll(),max);
   // Recessed gray track, same hit box and position as before.
   fill(p,x,y,x+12,y+h,0xff373737);
   fill(p,x+1,y+1,x+11,y+h-1,0xff8b8b8b);
   fill(p,x+1,y+1,x+2,y+h-1,0xff555555);
   fill(p,x+10,y+1,x+11,y+h-1,0xffb9b9b9);
   int top=y+off;
   fill(p,x,top,x+12,top+thumb,0xff373737);
   fill(p,x+1,top+1,x+11,top+thumb-1,0xffbcbcbc);
   fill(p,x+1,top+1,x+10,top+2,0xffffffff);
   fill(p,x+1,top+2,x+2,top+thumb-2,0xffe4e4e4);
   fill(p,x+10,top+2,x+11,top+thumb-1,0xff555555);
   fill(p,x+2,top+thumb-2,x+11,top+thumb-1,0xff555555);
   // Mechanical horizontal grip ridges, contained inside the moving piece.
   for(int line=top+4;line<top+thumb-3;line+=3){fill(p,x+3,line,x+9,line+1,0xff666666);fill(p,x+3,line+1,x+9,line+2,0xffdedede);}
  }
  if(menu.tier()==Tier.ENDER){int x=leftPos+75,y=topPos+menu.inventoryY()+82;fill(p,leftPos,y-1,leftPos+176,y+31,0xffc6c6c6);fill(p,x,y,x+27,y+27,0xff555555);fill(p,x+1,y+1,x+26,y+26,0xffaaaaaa);fill(p,x+2,y+2,x+25,y+25,0xffc6c6c6);
   // Show exactly 1..5 eyes, rather than only a stack-count numeral.
   for(int i=0;i<menu.channel();i++){PoseStack icon=RenderSystem.getModelViewStack();icon.pushPose();GuiVisuals.Eye eye=GuiVisuals.eye(menu.channel(),i);icon.translate(x+eye.x(),y+eye.y(),0);icon.scale(eye.scale(),eye.scale(),1);RenderSystem.applyModelViewMatrix();itemRenderer.renderAndDecorateItem(new ItemStack(Items.ENDER_EYE),0,0);icon.popPose();RenderSystem.applyModelViewMatrix();}
  }
 }
 private void panelExtension(PoseStack p){
  // Existing panel ends at x=176; replace its right edge and enclose the approved
  // scrollbar at x=178..190. Slots, hit boxes and the player inventory do not move.
  int x=leftPos+173,right=leftPos+imageWidth,bottom=topPos+imageHeight;
  fill(p,x,topPos,right,bottom,0xffc6c6c6);
  fill(p,x,topPos,right,topPos+1,0xff373737);
  fill(p,x,topPos+1,right-1,topPos+3,0xffffffff);
  fill(p,right-3,topPos+3,right-1,bottom-1,0xff555555);
  fill(p,right-1,topPos,right,bottom,0xff373737);
  fill(p,x,bottom-3,right-1,bottom-1,0xff555555);
  fill(p,x,bottom-1,right,bottom,0xff373737);
 }
 private void requestScroll(int row){int max=menu.tier().rows-menu.visibleRows();row=Mth.clamp(row,0,Math.max(0,max));menu.setData(2,row);minecraft.gameMode.handleInventoryButtonClick(menu.containerId,100+row);}
 public boolean mouseScrolled(double x,double y,double delta){if(menu.tier().rows>menu.visibleRows()){requestScroll(menu.scroll()+(delta<0?1:-1));return true;}return super.mouseScrolled(x,y,delta);}
 public boolean mouseClicked(double x,double y,int button){if(button==0){if(menu.tier()==Tier.ENDER&&x>=leftPos+75&&x<leftPos+102&&y>=topPos+menu.inventoryY()+82&&y<topPos+menu.inventoryY()+109){minecraft.gameMode.handleInventoryButtonClick(menu.containerId,1);return true;}if(menu.tier().rows>menu.visibleRows()&&x>=leftPos+178&&x<leftPos+191&&y>=topPos+48&&y<topPos+48+menu.visibleRows()*18){dragging=true;dragTo(y);return true;}}return super.mouseClicked(x,y,button);}
 private void dragTo(double y){int max=menu.tier().rows-menu.visibleRows();int h=menu.visibleRows()*18;int thumb=GuiVisuals.thumbHeight(h,menu.visibleRows(),menu.tier().rows);requestScroll((int)Math.round((y-topPos-48-thumb/2.0)/Math.max(1,h-thumb)*max));}
 public boolean mouseDragged(double x,double y,int b,double dx,double dy){if(dragging){dragTo(y);return true;}return super.mouseDragged(x,y,b,dx,dy);}
 public boolean mouseReleased(double x,double y,int b){dragging=false;return super.mouseReleased(x,y,b);}
}
