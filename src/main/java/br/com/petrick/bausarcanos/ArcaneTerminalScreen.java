package br.com.petrick.bausarcanos;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;
import org.lwjgl.glfw.GLFW;

final class ArcaneTerminalScreen extends AbstractContainerScreen<ArcaneTerminalMenu> implements RecipeUpdateListener {
    private static final int GRID_X = ArcaneTerminalMenu.GRID_X;
    private static final int GRID_Y = ArcaneTerminalMenu.GRID_Y;
    private static final int TRACK_X = 186;
    private static final int TRACK_W = 12;
    private static final int TRACK_H = ArcaneTerminalMenu.ROWS * 18;
    private static final int PANEL = 0xff221a2a;
    private static final int LINE = 0xffb08650;
    private static final int TEXT = 0xfff2e2b9;
    private static final int SUBTLE = 0xffb7c1a6;

    private TerminalPackets.Page page;
    private EditBox search;
    private SortButton byId;
    private SortButton byCount;
    private PanelButton clear;
    private PanelButton bookButton;
    private final RecipeBookComponent book = new RecipeBookComponent();
    private final ItemStack bookIcon = new ItemStack(Items.KNOWLEDGE_BOOK);
    private boolean narrow;
    private boolean bookWasOpen;
    private float scale;
    private int logicalWidth;
    private int logicalHeight;
    private int sort = ArcaneTerminalMenu.ID_ASC;
    private int searchDelay;
    private long requestedRow;
    private boolean dragging;
    private String lastSearch = "";
    private int[] localMatches = new int[0];

    ArcaneTerminalScreen(ArcaneTerminalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 211;
        imageHeight = ArcaneTerminalMenu.HEIGHT;
    }

    static void receive(TerminalPackets.Page packet) {
        if (Minecraft.getInstance().screen instanceof ArcaneTerminalScreen screen
            && screen.menu.containerId == packet.container()) {
            screen.page = packet;
            screen.requestedRow = packet.row();
        }
    }

    static void receiveStock(TerminalPackets.BookStock stock) {
        if (Minecraft.getInstance().screen instanceof ArcaneTerminalScreen screen
            && screen.menu.containerId == stock.container()) {
            screen.menu.receiveStock(stock.counts());
            screen.book.slotClicked(screen.menu.getSlot(ArcaneTerminalMenu.CRAFT_START));
        }
    }

    @Override
    protected void init() {
        String text = search == null ? "" : search.getValue();
        super.init();
        scale = Math.min(1, Math.max(1, height - 8) / (float) imageHeight);
        logicalWidth = Math.round(width / scale);
        logicalHeight = Math.round(height / scale);
        narrow = logicalWidth < 391;
        book.init(logicalWidth, logicalHeight, minecraft, narrow, menu);
        search = new EditBox(font, 0, 0, 99, 15,
            Component.translatable("screen.bausarcanos.terminal.search"));
        search.setMaxLength(ArcaneTerminalMenu.QUERY_LIMIT);
        search.setValue(text);
        search.setResponder(ignored -> searchDelay = 3);
        addRenderableWidget(search);
        byId = addRenderableWidget(new SortButton(119, 31, true));
        byCount = addRenderableWidget(new SortButton(154, 44, false));
        clear = addRenderableWidget(new PanelButton(108, ArcaneTerminalMenu.CRAFT_Y, false));
        bookButton = addRenderableWidget(new PanelButton(23, ArcaneTerminalMenu.RESULT_Y, true));
        layout();
        updateBookWatch();
    }

    private void layout() {
        leftPos = book.updateScreenPosition(logicalWidth, imageWidth);
        topPos = (logicalHeight - imageHeight) / 2;
        search.x = leftPos + 16;
        search.y = topPos + 22;
        byId.x = leftPos + 119;
        byId.y = topPos + 22;
        byCount.x = leftPos + 154;
        byCount.y = topPos + 22;
        clear.reposition();
        bookButton.reposition();
    }

    private void updateBookWatch() {
        if (bookWasOpen == book.isVisible()) return;
        bookWasOpen = book.isVisible();
        TerminalPackets.watchBook(menu.containerId, bookWasOpen);
        layout();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        book.tick();
        updateBookWatch();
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
            if (book.isVisible() && narrow) {
                book.render(pose, mouseX, mouseY, partial);
            } else {
                super.render(pose, mouseX, mouseY, partial);
                book.render(pose, mouseX, mouseY, partial);
                book.renderGhostRecipe(pose, leftPos, topPos, false, partial);
                if (search.getValue().isEmpty() && !search.isFocused()) {
                    font.draw(pose, Component.translatable("screen.bausarcanos.terminal.search"),
                        leftPos + 20, topPos + 26, SUBTLE);
                }
                int selected = virtualIndex(mouseX, mouseY);
                if (selected >= 0 && selected < entries().size() && menu.getCarried().isEmpty()) {
                    renderTooltip(pose, entries().get(selected).icon(), mouseX, mouseY);
                } else if (byId.isHoveredOrFocused() || byCount.isHoveredOrFocused()) {
                    boolean id = byId.isHoveredOrFocused();
                    renderTooltip(pose, Component.translatable(id ? "screen.bausarcanos.terminal.sort_id"
                        : "screen.bausarcanos.terminal.sort_count"), mouseX, mouseY);
                } else if (clear.isHoveredOrFocused() || bookButton.isHoveredOrFocused()) {
                    renderTooltip(pose, (clear.isHoveredOrFocused() ? clear : bookButton).getMessage(), mouseX, mouseY);
                } else {
                    renderTooltip(pose, mouseX, mouseY);
                }
            }
            book.renderTooltip(pose, leftPos, topPos, mouseX, mouseY);
        } finally {
            view.popPose();
            RenderSystem.applyModelViewMatrix();
        }
    }

    @Override
    protected void renderLabels(PoseStack pose, int mouseX, int mouseY) {
        font.draw(pose, title, 16, 9, TEXT);
        if (page != null) {
            Component status = Component.translatable("screen.bausarcanos.terminal.sources", page.sources());
            font.draw(pose, status, 198 - font.width(status), 9, SUBTLE);
        }
        font.draw(pose, Component.translatable("screen.bausarcanos.terminal.crafting"), 16, 140, TEXT);
        font.draw(pose, playerInventoryTitle, 16, 210, TEXT);
        if (page != null && page.maxRow() > 0) {
            String scroll = (page.row() + 1) + "/" + (page.maxRow() + 1);
            font.draw(pose, scroll, 198 - font.width(scroll), 140, SUBTLE);
        }
    }

    @Override
    protected void renderBg(PoseStack pose, float partial, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        fill(pose, x-1, y-1, x+imageWidth+1, y+imageHeight+1, 0xff100f0b);
        fill(pose, x, y, x+imageWidth, y+imageHeight, LINE);
        fill(pose, x+1, y+1, x+imageWidth-1, y+imageHeight-1, PANEL);
        fill(pose, x+4, y+4, x+imageWidth-4, y+19, 0xff372945);
        fill(pose, x+4, y+19, x+imageWidth-4, y+20, LINE);
        fill(pose, x+12, y+GRID_DIVIDER_Y, x+199, y+GRID_DIVIDER_Y+1, LINE);

        for (int index = 0; index < ArcaneTerminalMenu.VISIBLE; index++) {
            int cellX = x + GRID_X + index % 9 * 18;
            int cellY = y + GRID_Y + index / 9 * 18;
            slot(pose, cellX, cellY, true);
            if (index == virtualIndex(mouseX, mouseY)) {
                fill(pose, cellX, cellY, cellX+16, cellY+16, 0xff625076);
            }
        }
        fill(pose, x+12, y+206, x+199, y+207, LINE);
        for (var slot : menu.slots) {
            slot(pose, x+slot.x, y+slot.y, slot.index < ArcaneTerminalMenu.PLAYER_START);
        }
        int arrowY = y+ArcaneTerminalMenu.RESULT_Y+8;
        fill(pose, x+112, arrowY-1, x+134, arrowY+2, LINE);
        for (int i = 0; i < 5; i++) {
            fill(pose, x+134+i, arrowY-4+i, x+135+i, arrowY+5-i, TEXT);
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

    private static final int GRID_DIVIDER_Y = GRID_Y + TRACK_H + 3;

    private static void slot(PoseStack pose, int x, int y, boolean network) {
        fill(pose, x-1, y-1, x+17, y+17, network ? 0xff6a654c : 0xff626152);
        fill(pose, x, y, x+16, y+16, network ? 0xff38304a : 0xff393038);
        fill(pose, x, y, x+16, y+1, 0xff1b211b);
        fill(pose, x, y, x+1, y+16, 0xff1b211b);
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
        fill(pose, x, y, x+TRACK_W, y+TRACK_H, 0xff161a16);
        fill(pose, x+1, y+1+off, x+TRACK_W-1, y+1+off+thumb,
            page == null || page.maxRow() == 0 ? 0xff555a4a : 0xffa28950);
        for (int i = 3; i < thumb - 2; i += 4) {
            fill(pose, x+3, y+1+off+i, x+TRACK_W-3, y+2+off+i, 0xff414a38);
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
        if (book.mouseClicked(x, y, button)) {
            updateBookWatch();
            return true;
        }
        if (book.isVisible() && narrow) return true;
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
        if (book.isVisible() && narrow) return false;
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
        if (book.keyPressed(key, scanCode, modifiers)) {
            updateBookWatch();
            return true;
        }
        if (search.isFocused() && key != GLFW.GLFW_KEY_ESCAPE && key != GLFW.GLFW_KEY_TAB) {
            search.keyPressed(key, scanCode, modifiers);
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char letter, int modifiers) {
        return book.charTyped(letter, modifiers) || super.charTyped(letter, modifiers);
    }

    @Override
    public boolean keyReleased(int key, int scanCode, int modifiers) {
        return book.keyReleased(key, scanCode, modifiers) || super.keyReleased(key, scanCode, modifiers);
    }

    @Override
    protected boolean hasClickedOutside(double x, double y, int left, int top, int mouseButton) {
        return super.hasClickedOutside(x, y, left, top, mouseButton)
            && book.hasClickedOutside(x, y, left, top, imageWidth, imageHeight, mouseButton);
    }

    @Override
    protected void slotClicked(Slot slot, int index, int button, ClickType type) {
        super.slotClicked(slot, index, button, type);
        book.slotClicked(slot);
    }

    @Override public RecipeBookComponent getRecipeBookComponent() { return book; }
    @Override public void recipesUpdated() { book.recipesUpdated(); }
    @Override public void removed() { book.removed(); super.removed(); }

    private final class PanelButton extends Button {
        private final int offsetX;
        private final int offsetY;
        private final boolean recipeBook;

        PanelButton(int x, int y, boolean recipeBook) {
            super(leftPos+x, topPos+y, 16, 16, Component.translatable(recipeBook
                ? "screen.bausarcanos.terminal.recipe_book" : "screen.bausarcanos.terminal.clear"), pressed -> {
                if (recipeBook) {
                    search.setFocus(false);
                    book.toggleVisibility();
                    updateBookWatch();
                } else {
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ArcaneTerminalMenu.CLEAR_BUTTON);
                    book.slotClicked(menu.getSlot(ArcaneTerminalMenu.CRAFT_START));
                }
            });
            offsetX = x;
            offsetY = y;
            this.recipeBook = recipeBook;
        }

        void reposition() {
            x = leftPos + offsetX;
            y = topPos + offsetY;
        }

        @Override
        public void renderButton(PoseStack pose, int mouseX, int mouseY, float partial) {
            fill(pose, x, y, x+width, y+height, LINE);
            fill(pose, x+1, y+1, x+width-1, y+height-1, isHoveredOrFocused() ? 0xff645074 : 0xff382d44);
            if (recipeBook) itemRenderer.renderAndDecorateItem(bookIcon, x, y);
            else drawCenteredString(pose, font, "X", x+8, y+4, TEXT);
        }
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
            fill(pose, x, y, x+width, y+height, selected ? LINE : 0xff6c725e);
            fill(pose, x+1, y+1, x+width-1, y+height-1, isHoveredOrFocused() ? 0xff52644d : 0xff333e31);
            drawCenteredString(pose, font, getMessage(), x+width/2, y+4, selected ? TEXT : SUBTLE);
        }
    }
}
