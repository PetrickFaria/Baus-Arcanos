package br.com.petrick.bausarcanos;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.ForgeRegistries;
import org.lwjgl.glfw.GLFW;

final class ArcaneTerminalScreen extends AbstractContainerScreen<ArcaneTerminalMenu> {
    private static final int GRID_X = ArcaneTerminalMenu.GRID_X;
    private static final int GRID_Y = ArcaneTerminalMenu.GRID_Y;
    private static final int TRACK_X = 186;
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
    private Button clear;
    private float scale;
    private int sort = ArcaneTerminalMenu.ID_ASC;
    private int searchDelay;
    private long requestedRow;
    private boolean dragging;
    private String lastSearch = "";
    private int[] localMatches = new int[0];

    ArcaneTerminalScreen(ArcaneTerminalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 205;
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
        search = new EditBox(font, leftPos + 16, topPos + 22, 99, 15, searchLabel);
        search.setMaxLength(ArcaneTerminalMenu.QUERY_LIMIT);
        search.setValue(text);
        search.setResponder(ignored -> searchDelay = 3);
        addRenderableWidget(search);
        byId = addRenderableWidget(new SortButton(119, 31, true));
        byCount = addRenderableWidget(new SortButton(154, 44, false));
        clear = addRenderableWidget(new Button(leftPos + 110, topPos + ArcaneTerminalMenu.CRAFT_Y - 1,
            16, 16, Component.literal("X"), pressed ->
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ArcaneTerminalMenu.CLEAR_BUTTON)));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        search.tick();
        if (searchDelay > 0 && --searchDelay == 0) request(0);
    }

    private void request(long row) {
        searchDelay = 0;
        requestedRow = row;
        String text = search.getValue();
        String normalized = text.strip().toLowerCase(Locale.ROOT);
        if (!normalized.equals(lastSearch)) {
            lastSearch = normalized;
            localMatches = normalized.isEmpty() ? new int[0] : ForgeRegistries.ITEMS.getValues().stream()
                .filter(item -> item.getDescription().getString().toLowerCase(Locale.ROOT).contains(normalized))
                .limit(TerminalPackets.LOCALIZED_LIMIT).mapToInt(Item::getId).toArray();
        }
        TerminalPackets.request(new TerminalPackets.ViewRequest(menu.containerId, text, sort, row, localMatches));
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
    public void render(PoseStack pose, int screenX, int screenY, float partial) {
        renderBackground(pose);
        int mouseX = (int) (screenX / scale);
        int mouseY = (int) (screenY / scale);
        PoseStack view = RenderSystem.getModelViewStack();
        view.pushPose();
        view.scale(scale, scale, 1);
        RenderSystem.applyModelViewMatrix();
        try {
            super.render(pose, mouseX, mouseY, partial);
            if (search.getValue().isEmpty() && !search.isFocused()) {
                font.draw(pose, Component.translatable("screen.bausarcanos.terminal.search"),
                    leftPos + 20, topPos + 26, 0xffa0a0a0);
            }
            int selected = virtualIndex(mouseX, mouseY);
            if (selected >= 0 && selected < entries().size() && menu.getCarried().isEmpty()) {
                renderTooltip(pose, entries().get(selected).icon(), mouseX, mouseY);
            } else if (byId.isHoveredOrFocused() || byCount.isHoveredOrFocused()) {
                boolean id = byId.isHoveredOrFocused();
                renderTooltip(pose, Component.translatable(id ? "screen.bausarcanos.terminal.sort_id"
                    : "screen.bausarcanos.terminal.sort_count"), mouseX, mouseY);
            } else if (clear.isHoveredOrFocused()) {
                renderTooltip(pose, Component.translatable("screen.bausarcanos.terminal.clear"), mouseX, mouseY);
            } else {
                renderTooltip(pose, mouseX, mouseY);
            }
        } finally {
            view.popPose();
            RenderSystem.applyModelViewMatrix();
        }
    }

    @Override
    protected void renderLabels(PoseStack pose, int mouseX, int mouseY) {
        font.draw(pose, title, 16, 9, INK);
        if (page != null) {
            Component status = Component.translatable("screen.bausarcanos.terminal.sources", page.sources());
            font.draw(pose, status, 198 - font.width(status), 9, INK);
        }
        font.draw(pose, Component.translatable("screen.bausarcanos.terminal.crafting"), 16, 140, INK);
        font.draw(pose, playerInventoryTitle, 16, ArcaneTerminalMenu.INVENTORY_Y - 12, INK);
        if (page != null && page.maxRow() > 0) {
            String scroll = (page.row() + 1) + "/" + (page.maxRow() + 1);
            font.draw(pose, scroll, 198 - font.width(scroll), 140, INK);
        }
    }

    @Override
    protected void renderBg(PoseStack pose, float partial, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        fill(pose, x, y, x + imageWidth, y + imageHeight, 0xff333333);
        fill(pose, x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, SHADOW);
        fill(pose, x + 1, y + 1, x + imageWidth - 2, y + imageHeight - 2, HIGHLIGHT);
        fill(pose, x + 3, y + 3, x + imageWidth - 3, y + imageHeight - 3, PANEL);

        int hovered = virtualIndex(mouseX, mouseY);
        for (int index = 0; index < ArcaneTerminalMenu.VISIBLE; index++) {
            int cellX = x + GRID_X + index % 9 * 18;
            int cellY = y + GRID_Y + index / 9 * 18;
            slot(pose, cellX, cellY);
            if (index == hovered) fill(pose, cellX, cellY, cellX + 16, cellY + 16, 0x60ffffff);
        }
        for (var slot : menu.slots) {
            slot(pose, x + slot.x, y + slot.y);
        }
        int arrowY = y + ArcaneTerminalMenu.RESULT_Y + 8;
        fill(pose, x + 110, arrowY - 1, x + 125, arrowY + 2, SLOT);
        for (int i = 0; i < 5; i++) {
            fill(pose, x + 125 + i, arrowY - 4 + i, x + 126 + i, arrowY + 5 - i, SLOT);
        }

        List<TerminalPackets.ItemView> shown = entries();
        for (int i = 0; i < shown.size(); i++) {
            TerminalPackets.ItemView item = shown.get(i);
            int cellX = x + GRID_X + i % 9 * 18;
            int cellY = y + GRID_Y + i / 9 * 18;
            itemRenderer.renderAndDecorateItem(item.icon(), cellX, cellY);
            itemRenderer.renderGuiItemDecorations(font, item.icon(), cellX, cellY);
            if (item.count() > 1) {
                String count = Integer.toString(item.count());
                pose.pushPose();
                pose.translate(cellX + 15, cellY + 10, 300);
                pose.scale(.82f, .82f, 1);
                font.drawShadow(pose, count, -font.width(count), 0, 0xffffffff);
                pose.popPose();
            }
        }
        scrollbar(pose);
    }

    private static void slot(PoseStack pose, int x, int y) {
        fill(pose, x - 1, y - 1, x + 17, y + 17, HIGHLIGHT);
        fill(pose, x - 1, y - 1, x + 16, y + 16, SHADOW);
        fill(pose, x, y, x + 16, y + 16, SLOT);
    }

    private int thumbHeight() {
        return page == null || page.maxRow() == 0 ? TRACK_H-2
            : (int) Math.max(12, (TRACK_H-2) * ArcaneTerminalMenu.ROWS
                / (page.maxRow() + ArcaneTerminalMenu.ROWS));
    }

    private void scrollbar(PoseStack pose) {
        int x = leftPos + TRACK_X;
        int y = topPos + GRID_Y;
        int thumb = thumbHeight();
        int off = page == null || page.maxRow() == 0 ? 0
            : (int) Math.round((TRACK_H-2-thumb) * (double) page.row() / page.maxRow());
        fill(pose, x, y, x + TRACK_W, y + TRACK_H, SHADOW);
        fill(pose, x + 1, y + 1, x + TRACK_W - 1, y + TRACK_H - 1, SLOT);
        int top = y + 1 + off;
        fill(pose, x + 1, top, x + TRACK_W - 1, top + thumb, HIGHLIGHT);
        fill(pose, x + 2, top + 1, x + TRACK_W - 1, top + thumb, SHADOW);
        fill(pose, x + 2, top + 1, x + TRACK_W - 2, top + thumb - 1, PANEL);
        if (page != null && page.maxRow() > 0) {
            for (int i = -2; i <= 2; i += 2) {
                int ridge = top + thumb / 2 + i;
                fill(pose, x + 3, ridge, x + TRACK_W - 3, ridge + 1, SLOT);
            }
        }
    }

    private int virtualIndex(double mouseX, double mouseY) {
        int col = (int) Math.floor((mouseX - leftPos - GRID_X + 1) / 18);
        int row = (int) Math.floor((mouseY - topPos - GRID_Y + 1) / 18);
        return col >= 0 && col < 9 && row >= 0 && row < ArcaneTerminalMenu.ROWS ? row * 9 + col : -1;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        x /= scale;
        y /= scale;
        if (button == 0 && page != null && page.maxRow() > 0 && isHovering(TRACK_X, GRID_Y, TRACK_W, TRACK_H, x, y)) {
            dragging = true;
            dragTo(y);
            return true;
        }
        int virtual = virtualIndex(x, y);
        if (virtual >= 0 && (button == 0 || button == 1)) {
            if (page != null) TerminalPackets.transfer(new TerminalPackets.Transfer(
                menu.containerId, page.revision(), virtual, button, hasShiftDown()));
            search.setFocus(false);
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double delta) {
        x /= scale;
        y /= scale;
        if (page != null && page.maxRow() > 0 && isHovering(GRID_X-1, GRID_Y, 184, TRACK_H, x, y) && delta != 0) {
            long newRow = Math.max(0, Math.min(page.maxRow(), requestedRow + (delta < 0 ? 1 : -1)));
            if (newRow != requestedRow) request(newRow);
            return true;
        }
        return super.mouseScrolled(x, y, delta);
    }

    private void dragTo(double y) {
        double fraction = (y-topPos-GRID_Y-thumbHeight()/2.0) / Math.max(1, TRACK_H-thumbHeight());
        long destination = Math.round(Math.max(0, Math.min(1, fraction)) * page.maxRow());
        if (destination != requestedRow) request(destination);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        x /= scale;
        y /= scale;
        if (dragging) {
            dragTo(y);
            return true;
        }
        return super.mouseDragged(x, y, button, dx / scale, dy / scale);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (dragging) {
            dragging = false;
            return true;
        }
        return super.mouseReleased(x / scale, y / scale, button);
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (search.isFocused() && key != GLFW.GLFW_KEY_ESCAPE && key != GLFW.GLFW_KEY_TAB) {
            search.keyPressed(key, scanCode, modifiers);
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    private final class SortButton extends Button {
        private final boolean id;

        SortButton(int x, int width, boolean id) {
            super(leftPos + x, topPos + 22, width, 15, Component.empty(), button -> sortBy(id));
            this.id = id;
        }

        @Override
        public void renderButton(PoseStack pose, int mouseX, int mouseY, float partial) {
            boolean selected = id ? sort <= ArcaneTerminalMenu.ID_DESC : sort >= ArcaneTerminalMenu.COUNT_DESC;
            boolean descending = id ? sort == ArcaneTerminalMenu.ID_DESC : sort != ArcaneTerminalMenu.COUNT_ASC;
            String label = id ? "ID" : Component.translatable("screen.bausarcanos.terminal.short_count").getString();
            setMessage(Component.literal(label + " " + (descending ? "↓" : "↑")));
            super.renderButton(pose, mouseX, mouseY, partial);
            if (selected) fill(pose, x + 3, y + height - 3, x + width - 3, y + height - 2, HIGHLIGHT);
        }
    }
}
