package br.com.petrick.bausarcanos;

import static br.com.petrick.bausarcanos.ArcaneMenu.FRAME_WIDTH;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import org.jspecify.annotations.Nullable;

public class ArcaneScreen extends AbstractContainerScreen<ArcaneMenu> {
    private static final Identifier TEXTURE = Identifier.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final int TRACK_X = ArcaneMenu.PANEL_WIDTH + 2;
    private static final int TRACK_WIDTH = 12;
    private static final int PANEL = 0xffc6c6c6;
    private static final int OUTLINE = 0xff373737;
    private static final int HIGHLIGHT = 0xffffffff;
    private static final int SHADE = 0xff555555;

    private boolean dragging;
    private int requestedRows;

    public ArcaneScreen(ArcaneMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = menu.width();
        imageHeight = menu.height();
    }

    @Override
    protected void init() {
        requestedRows = 0;
        updateViewport();
        super.init();
    }

    @Override
    public void containerTick() {
        super.containerTick();
        updateViewport();
    }

    private void updateViewport() {
        int rows = menu.fitRows(height);
        if (rows != requestedRows) {
            requestedRows = rows;
            menu.setViewport(rows);
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 200 + rows);
        }
        updateGeometry();
    }

    private void updateGeometry() {
        imageWidth = menu.width();
        imageHeight = menu.height();
        leftPos = (width - imageWidth) / 2;
        topPos = (height - imageHeight) / 2;
        titleLabelX = Math.round(GuiVisuals.titleX(imageWidth, font.width(heading())));
        inventoryLabelX = menu.getSlot(ArcaneMenu.PLAYER).x;
        inventoryLabelY = menu.inventoryY() - 11;
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, heading(), titleLabelX, titleLabelY, 0xff404040, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xff404040, false);
    }

    private Component heading() {
        return Component.translatable("block.bausarcanos.bau_" + menu.tier().id);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        updateGeometry();
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        drawPanel(graphics);
        for (int i = 0; i < menu.visibleRows() * 9; i++) drawSocket(graphics, menu.getSlot(i));
        drawSocket(graphics, menu.getSlot(ArcaneMenu.GEM));
        for (int i = 0; i < 36; i++) drawSocket(graphics, menu.getSlot(ArcaneMenu.PLAYER + i));
        if (menu.showsScrollbar()) drawScrollbar(graphics);
        if (menu.tier() == Tier.ENDER) drawChannel(graphics);
    }

    @Override
    protected void renderSlotContents(GuiGraphics graphics, ItemStack stack, Slot slot, @Nullable String countText) {
        int actualCount = stack.getCount();
        if (actualCount < SlotCountText.COMPACT_THRESHOLD) {
            super.renderSlotContents(graphics, stack, slot, countText);
            return;
        }
        // The empty label suppresses only the vanilla number. Keep the real stack for decorations.
        super.renderSlotContents(graphics, stack, slot, "");
        var countFont = IClientItemExtensions.of(stack).getFont(stack, IClientItemExtensions.FontContext.ITEM_COUNT);
        String label = Integer.toString(Math.min(actualCount, SlotCountText.DISPLAY_LIMIT));
        if (countText != null) label = countText.replace(Integer.toString(actualCount), label);
        SlotCountText.draw(graphics, countFont != null ? countFont : font, label, slot.x, slot.y);
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        return SlotCountText.withTotal(super.getTooltipFromContainerItem(stack), stack.getCount());
    }

    private void drawPanel(GuiGraphics graphics) {
        int left = leftPos;
        int top = topPos;
        int right = left + imageWidth;
        int bottom = top + imageHeight;
        int offset = menu.inventoryOffset();
        int lowerLeft = left + offset;
        int lowerRight = right - offset;
        int step = top + menu.panelStepY();

        graphics.fill(left, top, right, step, PANEL);
        graphics.fill(lowerLeft, step, lowerRight, bottom, PANEL);
        if (offset > 0) {
            drawSideEdges(graphics, left, top, right, step - FRAME_WIDTH);
            drawStepEdges(graphics, left, right, lowerLeft, lowerRight, step);
            drawSideEdges(graphics, lowerLeft, step, lowerRight, bottom);
        } else {
            drawSideEdges(graphics, left, top, right, bottom);
        }
        graphics.fill(left + 1, top + 1, right - 1, top + FRAME_WIDTH, HIGHLIGHT);
        graphics.fill(left, top, right, top + 1, OUTLINE);
        drawBottomEdge(graphics, lowerLeft, lowerRight, bottom);
    }

    private static void drawStepEdges(GuiGraphics graphics, int left, int right, int lowerLeft, int lowerRight, int step) {
        int bevelTop = step - FRAME_WIDTH;
        int ledge = step - 1;
        // Meet the lower vertical bevel at the same depth on both ledges.
        graphics.fill(left, bevelTop, left + 1, ledge, OUTLINE);
        graphics.fill(left + 1, bevelTop, lowerLeft + FRAME_WIDTH, ledge, HIGHLIGHT);
        graphics.fill(lowerRight - FRAME_WIDTH, bevelTop, right - 1, ledge, SHADE);
        graphics.fill(right - 1, bevelTop, right, ledge, OUTLINE);
        // Carry each bevel color through its turn to the lower vertical edge.
        graphics.fill(left, ledge, lowerLeft + 1, step, OUTLINE);
        graphics.fill(lowerLeft + 1, ledge, lowerLeft + FRAME_WIDTH, step, HIGHLIGHT);
        graphics.fill(lowerRight - FRAME_WIDTH, ledge, lowerRight - 1, step, SHADE);
        graphics.fill(lowerRight - 1, ledge, right, step, OUTLINE);
    }

    private static void drawSideEdges(GuiGraphics graphics, int left, int top, int right, int bottom) {
        graphics.fill(left, top, left + 1, bottom, OUTLINE);
        graphics.fill(left + 1, top, left + FRAME_WIDTH, bottom, HIGHLIGHT);
        graphics.fill(right - FRAME_WIDTH, top, right - 1, bottom, SHADE);
        graphics.fill(right - 1, top, right, bottom, OUTLINE);
    }

    private static void drawBottomEdge(GuiGraphics graphics, int left, int right, int bottom) {
        graphics.fill(left + 1, bottom - FRAME_WIDTH, right - 1, bottom - 1, SHADE);
        graphics.fill(left, bottom - 1, right, bottom, OUTLINE);
    }

    private void drawSocket(GuiGraphics graphics, Slot slot) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, leftPos + slot.x - 1, topPos + slot.y - 1,
            7, 17, ArcaneMenu.SLOT_PITCH, ArcaneMenu.SLOT_PITCH, 256, 256);
    }

    private void drawScrollbar(GuiGraphics graphics) {
        int x = leftPos + TRACK_X;
        int y = topPos + ArcaneMenu.STORAGE_Y;
        int height = menu.storageHeight();
        int hiddenRows = menu.hiddenRows();
        int thumb = thumbHeight();
        int top = y + GuiVisuals.thumbOffset(height, thumb, menu.scroll(), hiddenRows);

        graphics.fill(x, y, x + TRACK_WIDTH, y + height, OUTLINE);
        graphics.fill(x + 1, y + 1, x + 11, y + height - 1, 0xff8b8b8b);
        graphics.fill(x + 1, y + 1, x + 2, y + height - 1, SHADE);
        graphics.fill(x + 10, y + 1, x + 11, y + height - 1, 0xffb9b9b9);
        graphics.fill(x, top, x + TRACK_WIDTH, top + thumb, OUTLINE);
        graphics.fill(x + 1, top + 1, x + 11, top + thumb - 1, hiddenRows > 0 ? 0xffbcbcbc : 0xff9a9a9a);
        graphics.fill(x + 1, top + 1, x + 10, top + 2, HIGHLIGHT);
        graphics.fill(x + 1, top + 2, x + 2, top + thumb - 2, 0xffe4e4e4);
        graphics.fill(x + 10, top + 2, x + 11, top + thumb - 1, SHADE);
        graphics.fill(x + 2, top + thumb - 2, x + 11, top + thumb - 1, SHADE);
        for (int line = top + 4; line < top + thumb - 3; line += 3) {
            graphics.fill(x + 3, line, x + 9, line + 1, 0xff666666);
            graphics.fill(x + 3, line + 1, x + 9, line + 2, 0xffdedede);
        }
    }

    private int thumbHeight() {
        return GuiVisuals.thumbHeight(menu.storageHeight(), menu.visibleRows(), menu.tier().rows);
    }

    private void drawChannel(GuiGraphics graphics) {
        int x = leftPos + menu.channelX();
        int y = topPos + menu.channelY();
        int size = ArcaneMenu.CHANNEL_SIZE;
        graphics.fill(x, y, x + size, y + size, SHADE);
        graphics.fill(x + 1, y + 1, x + size - 1, y + size - 1, 0xffaaaaaa);
        graphics.fill(x + 2, y + 2, x + size - 2, y + size - 2, PANEL);
        for (int i = 0; i < menu.channel(); i++) {
            GuiVisuals.Eye eye = GuiVisuals.eye(menu.channel(), i);
            graphics.pose().pushMatrix();
            graphics.pose().translate(x + 0.5f + eye.x(), y + 0.5f + eye.y()).scale(eye.scale());
            graphics.renderItem(new ItemStack(Items.ENDER_EYE), 0, 0);
            graphics.pose().popMatrix();
        }
    }

    private void requestScroll(int row) {
        row = Math.clamp(row, 0, menu.hiddenRows());
        menu.setData(2, row);
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 100 + row);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double delta) {
        if (menu.showsScrollbar() && menu.hiddenRows() > 0 && delta != 0) {
            requestScroll(menu.scroll() + (delta < 0 ? 1 : -1));
            return true;
        }
        return super.mouseScrolled(x, y, horizontal, delta);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double x = event.x() - leftPos;
        double y = event.y() - topPos;
        if (event.button() == 0) {
            if (menu.tier() == Tier.ENDER && x >= menu.channelX() && x < menu.channelX() + ArcaneMenu.CHANNEL_SIZE
                && y >= menu.channelY() && y < menu.channelY() + ArcaneMenu.CHANNEL_SIZE) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 1);
                return true;
            }
            if (menu.showsScrollbar() && menu.hiddenRows() > 0 && x >= TRACK_X && x < TRACK_X + TRACK_WIDTH
                && y >= ArcaneMenu.STORAGE_Y && y < ArcaneMenu.STORAGE_Y + menu.storageHeight()) {
                dragging = true;
                dragTo(y);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void dragTo(double y) {
        int thumb = thumbHeight();
        double fraction = (y - ArcaneMenu.STORAGE_Y - thumb / 2.0) / Math.max(1, menu.storageHeight() - thumb);
        requestScroll((int) Math.round(fraction * menu.hiddenRows()));
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging) {
            dragTo(event.y() - topPos);
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = false;
        return super.mouseReleased(event);
    }
}
