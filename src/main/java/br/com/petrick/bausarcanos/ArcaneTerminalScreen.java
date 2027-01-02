package br.com.petrick.bausarcanos;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import com.mojang.blaze3d.platform.InputConstants;

final class ArcaneTerminalScreen extends AbstractContainerScreen<ArcaneTerminalMenu> {
    private static final int GRID_X = ArcaneTerminalMenu.GRID_X;
    private static final int GRID_Y = ArcaneTerminalMenu.GRID_Y;
    private static final int TRACK_X = GRID_X + ArcaneTerminalMenu.COLUMNS * 18 + 6;
    private static final int TRACK_W = 12;
    private static final int TRACK_H = ArcaneTerminalMenu.ROWS * 18;
    private static final int PANEL = 0xffc6c6c6;
    private static final int SHADOW = 0xff555555;
    private static final int HIGHLIGHT = 0xffffffff;
    private static final int INK = 0xff404040;
    private static final int SLOT = 0xff8b8b8b;

    private TerminalPackets.Page page;
    private EditBox search;
    private SortButton byId;
    private SortButton byCount;
    private float scale;
    private int sort = ArcaneTerminalMenu.ID_ASC;
    private int searchDelay;
    private long requestedRow;
    private boolean dragging;
    private String lastSearch = "";
    private int[] localMatches = new int[0];

    ArcaneTerminalScreen(ArcaneTerminalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = ArcaneTerminalMenu.WIDTH;
        imageHeight = ArcaneTerminalMenu.HEIGHT;
    }

    static void receive(TerminalPackets.Page packet) {
        if (Minecraft.getInstance().screen instanceof ArcaneTerminalScreen screen
            && screen.menu.containerId == packet.container()) {
            screen.page = packet;
            screen.requestedRow = packet.row();
        }
    }

    @Override
    protected void init() {
        String text = search == null ? "" : search.getValue();
        super.init();
        scale = Math.min(1, Math.min(Math.max(1, height - 8) / (float) imageHeight,
            Math.max(1, width - 8) / (float) imageWidth));
        leftPos = (Math.round(width / scale) - imageWidth) / 2;
        topPos = (Math.round(height / scale) - imageHeight) / 2;


        Component searchLabel = Component.translatable("screen.bausarcanos.terminal.search");
        search = new EditBox(font, leftPos + GRID_X, topPos + 22, 99, 15, searchLabel);
        search.setMaxLength(ArcaneTerminalMenu.QUERY_LIMIT);
        search.setValue(text);
        search.setResponder(ignored -> searchDelay = 3);
        addRenderableWidget(search);
        byId = addRenderableWidget(new SortButton(GRID_X + 103, true));
        byCount = addRenderableWidget(new SortButton(GRID_X + 144, false));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (searchDelay > 0 && --searchDelay == 0) request(0);
    }

    private void request(long row) {
        searchDelay = 0;
        requestedRow = row;
        String text = search.getValue();
        String normalized = text.strip().toLowerCase(Locale.ROOT);
        if (!normalized.equals(lastSearch)) {
            lastSearch = normalized;
            localMatches = normalized.isEmpty() ? new int[0] : BuiltInRegistries.ITEM.stream()
                .filter(item -> item.getDefaultInstance().getHoverName().getString().toLowerCase(Locale.ROOT).contains(normalized))
                .limit(TerminalPackets.LOCALIZED_LIMIT).mapToInt(Item::getId).toArray();
        }
        ClientPacketDistributor.sendToServer(new TerminalPackets.ViewRequest(menu.containerId, text, sort, row, localMatches));
    }

    private void sortBy(boolean id) {
        sort = id
            ? (sort == ArcaneTerminalMenu.ID_ASC ? ArcaneTerminalMenu.ID_DESC : ArcaneTerminalMenu.ID_ASC)
            : (sort == ArcaneTerminalMenu.COUNT_DESC ? ArcaneTerminalMenu.COUNT_ASC : ArcaneTerminalMenu.COUNT_DESC);
        request(0);
    }

    private List<TerminalPackets.ItemView> entries() {
        return page == null ? List.of() : page.entries();
    }

    @Override
    public void render(GuiGraphics graphics, int screenX, int screenY, float partialTick) {
        int mouseX = (int) (screenX / scale);
        int mouseY = (int) (screenY / scale);
        graphics.pose().pushMatrix();
        graphics.pose().scale(scale);
        try {
            super.render(graphics, mouseX, mouseY, partialTick);
            if (search.getValue().isEmpty() && !search.isFocused()) {
                graphics.drawString(font, Component.translatable("screen.bausarcanos.terminal.search"),
                    leftPos + GRID_X + 4, topPos + 26, 0xffa0a0a0, false);
            }
        } finally {
            graphics.pose().popMatrix();
        }
        int selected = virtualIndex(mouseX, mouseY);
        if (selected >= 0 && selected < entries().size() && menu.getCarried().isEmpty()) {
            graphics.setTooltipForNextFrame(font, entries().get(selected).icon(), screenX, screenY);
        } else if (byId.isHoveredOrFocused() || byCount.isHoveredOrFocused()) {
            boolean id = byId.isHoveredOrFocused();
            graphics.setTooltipForNextFrame(font, Component.translatable(id ? "screen.bausarcanos.terminal.sort_id"
                : "screen.bausarcanos.terminal.sort_count"), screenX, screenY);
        } else {
            renderTooltip(graphics, screenX, screenY);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics pose, int mouseX, int mouseY) {
        pose.drawString(font, title, GRID_X, 9, INK, false);
        if (page != null) {
            Component status = Component.translatable("screen.bausarcanos.terminal.sources", page.sources());
            pose.drawString(font, status, TRACK_X + TRACK_W - font.width(status), 9, INK, false);
        }
        pose.drawString(font, Component.translatable("screen.bausarcanos.terminal.crafting"),
            ArcaneTerminalMenu.CRAFT_X, ArcaneTerminalMenu.CRAFT_Y - 12, INK, false);
        pose.drawString(font, playerInventoryTitle, ArcaneTerminalMenu.INVENTORY_X, ArcaneTerminalMenu.INVENTORY_Y - 12, INK, false);
        if (page != null && page.maxRow() > 0) {
            String scroll = (page.row() + 1) + "/" + (page.maxRow() + 1);
            pose.drawString(font, scroll, TRACK_X + TRACK_W - font.width(scroll), GRID_Y + TRACK_H + 5, INK, false);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int screenX, int screenY) {
        graphics.pose().pushMatrix();
        graphics.pose().scale(scale);
        try {
            drawPanel(graphics, (int) (screenX / scale), (int) (screenY / scale));
        } finally {
            graphics.pose().popMatrix();
        }
    }

    private void drawPanel(GuiGraphics pose, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        pose.fill(x, y, x + imageWidth, y + imageHeight, 0xff333333);
        pose.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, SHADOW);
        pose.fill(x + 1, y + 1, x + imageWidth - 2, y + imageHeight - 2, HIGHLIGHT);
        pose.fill(x + 3, y + 3, x + imageWidth - 3, y + imageHeight - 3, PANEL);

        int hovered = virtualIndex(mouseX, mouseY);
        for (int index = 0; index < ArcaneTerminalMenu.VISIBLE; index++) {
            int cellX = x + GRID_X + index % 9 * 18;
            int cellY = y + GRID_Y + index / 9 * 18;
            slot(pose, cellX, cellY);
            if (index == hovered) pose.fill(cellX, cellY, cellX + 16, cellY + 16, 0x60ffffff);
        }
        for (var slot : menu.slots) {
            slot(pose, x + slot.x, y + slot.y);
        }
        int arrowY = y + ArcaneTerminalMenu.RESULT_Y + 8;
        int arrowHead = x + ArcaneTerminalMenu.RESULT_X - 15;
        pose.fill(arrowHead - 19, arrowY - 1, arrowHead, arrowY + 2, SLOT);
        for (int i = 0; i < 5; i++) {
            pose.fill(arrowHead + i, arrowY - 4 + i, arrowHead + 1 + i, arrowY + 5 - i, SLOT);
        }

        List<TerminalPackets.ItemView> shown = entries();
        for (int i = 0; i < shown.size(); i++) {
            TerminalPackets.ItemView item = shown.get(i);
            int cellX = x + GRID_X + i % 9 * 18;
            int cellY = y + GRID_Y + i / 9 * 18;
            pose.renderItem(item.icon(), cellX, cellY);
            String count = item.count() > 1 ? Integer.toString(item.count()) : null;
            pose.renderItemDecorations(font, item.icon(), cellX, cellY, count);
        }
        scrollbar(pose);
    }

    private static void slot(GuiGraphics pose, int x, int y) {
        pose.fill(x - 1, y - 1, x + 17, y + 17, HIGHLIGHT);
        pose.fill(x - 1, y - 1, x + 16, y + 16, SHADOW);
        pose.fill(x, y, x + 16, y + 16, SLOT);
    }

    private int thumbHeight() {
        return page == null || page.maxRow() == 0 ? TRACK_H-2
            : (int) Math.max(12, (TRACK_H-2) * ArcaneTerminalMenu.ROWS
                / (page.maxRow() + ArcaneTerminalMenu.ROWS));
    }

    private void scrollbar(GuiGraphics pose) {
        int x = leftPos + TRACK_X;
        int y = topPos + GRID_Y;
        int thumb = thumbHeight();
        int off = page == null || page.maxRow() == 0 ? 0
            : (int) Math.round((TRACK_H-2-thumb) * (double) page.row() / page.maxRow());
        pose.fill(x, y, x + TRACK_W, y + TRACK_H, SHADOW);
        pose.fill(x + 1, y + 1, x + TRACK_W - 1, y + TRACK_H - 1, SLOT);
        int top = y + 1 + off;
        pose.fill(x + 1, top, x + TRACK_W - 1, top + thumb, HIGHLIGHT);
        pose.fill(x + 2, top + 1, x + TRACK_W - 1, top + thumb, SHADOW);
        pose.fill(x + 2, top + 1, x + TRACK_W - 2, top + thumb - 1, PANEL);
        if (page != null && page.maxRow() > 0) {
            for (int i = -2; i <= 2; i += 2) {
                int ridge = top + thumb / 2 + i;
                pose.fill(x + 3, ridge, x + TRACK_W - 3, ridge + 1, SLOT);
            }
        }
    }

    private int virtualIndex(double mouseX, double mouseY) {
        int col = (int) Math.floor((mouseX - leftPos - GRID_X + 1) / 18);
        int row = (int) Math.floor((mouseY - topPos - GRID_Y + 1) / 18);
        return col >= 0 && col < 9 && row >= 0 && row < ArcaneTerminalMenu.ROWS ? row * 9 + col : -1;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double x = event.x() / scale;
        double y = event.y() / scale;
        int button = event.button();
        if (button == 0 && page != null && page.maxRow() > 0 && isHovering(TRACK_X, GRID_Y, TRACK_W, TRACK_H, x, y)) {
            dragging = true;
            dragTo(y);
            return true;
        }
        int virtual = virtualIndex(x, y);
        if (virtual >= 0 && (button == 0 || button == 1)) {
            if (page != null) ClientPacketDistributor.sendToServer(new TerminalPackets.Transfer(
                menu.containerId, page.revision(), virtual, button, event.hasShiftDown()));
            search.setFocused(false);
            return true;
        }
        return super.mouseClicked(scaled(event), doubleClick);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double delta) {
        x /= scale;
        y /= scale;
        if (page != null && page.maxRow() > 0 && isHovering(GRID_X - 1, GRID_Y, TRACK_X + TRACK_W - GRID_X + 1, TRACK_H, x, y) && delta != 0) {
            long newRow = Math.max(0, Math.min(page.maxRow(), requestedRow + (delta < 0 ? 1 : -1)));
            if (newRow != requestedRow) request(newRow);
            return true;
        }
        return super.mouseScrolled(x, y, horizontal, delta);
    }

    private void dragTo(double y) {
        double fraction = (y-topPos-GRID_Y-thumbHeight()/2.0) / Math.max(1, TRACK_H-thumbHeight());
        long destination = Math.round(Math.max(0, Math.min(1, fraction)) * page.maxRow());
        if (destination != requestedRow) request(destination);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        double y = event.y() / scale;
        if (dragging) {
            dragTo(y);
            return true;
        }
        return super.mouseDragged(scaled(event), dx / scale, dy / scale);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging) {
            dragging = false;
            return true;
        }
        return super.mouseReleased(scaled(event));
    }

    private MouseButtonEvent scaled(MouseButtonEvent event) {
        return new MouseButtonEvent(event.x() / scale, event.y() / scale, event.buttonInfo());
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (search.isFocused() && key != InputConstants.KEY_ESCAPE && key != InputConstants.KEY_TAB) {
            search.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }

    private final class SortButton extends Button {
        private final boolean id;

        SortButton(int x, boolean id) {
            super(leftPos + x, topPos + 22, 38, 15, Component.empty(), button -> sortBy(id), DEFAULT_NARRATION);
            this.id = id;
        }

        @Override
        protected void renderContents(GuiGraphics pose, int mouseX, int mouseY, float partialTick) {
            boolean selected = id ? sort <= ArcaneTerminalMenu.ID_DESC : sort >= ArcaneTerminalMenu.COUNT_DESC;
            boolean descending = id ? sort == ArcaneTerminalMenu.ID_DESC : sort != ArcaneTerminalMenu.COUNT_ASC;
            String label = id ? "ID" : Component.translatable("screen.bausarcanos.terminal.short_count").getString();
            setMessage(Component.literal(label + " " + (descending ? "↓" : "↑")));
            int x = getX();
            int y = getY();
            int right = x + width;
            int bottom = y + height;
            pose.fill(x, y, right, bottom, 0xff222222);
            pose.fill(x + 1, y + 1, right - 1, bottom - 1, SHADOW);
            pose.fill(x + 1, y + 1, right - 2, bottom - 2, 0xffdddddd);
            int face = isHoveredOrFocused() ? 0xffdddddd : selected ? 0xffadadad : PANEL;
            pose.fill(x + 2, y + 2, right - 2, bottom - 2, face);
            int labelX = x + (width - font.width(getMessage())) / 2;
            pose.drawString(font, getMessage(), labelX, y + (height - font.lineHeight) / 2, INK, false);
        }
    }
}
