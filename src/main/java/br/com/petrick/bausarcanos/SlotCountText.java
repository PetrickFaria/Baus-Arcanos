package br.com.petrick.bausarcanos;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;

final class SlotCountText {
    static final int COMPACT_THRESHOLD = 100;
    static final int DISPLAY_LIMIT = ArcaneTerminalMenu.SLOT_DISPLAY_LIMIT;
    private static final float PREVIOUS_COMPACT_SCALE = 7f / 8f;
    private static final float COMPACT_SCALE_MULTIPLIER = 1.05f * 1.10f;
    private static final int SLOT_EDGE = 17;
    private static final int VANILLA_TEXT_Y = 9;

    private SlotCountText() {}

    static void draw(GuiGraphics graphics, Font font, String count, int x, int y) {
        var text = Language.getInstance().getVisualOrder(FormattedText.of(count));
        var bounds = font.prepareText(text, 0f, 0f, -1, true, false, 0).bounds();
        if (bounds == null) return;

        int textWidth = font.width(text);
        // The previous renderer could use less than 7/8 once the glyph bounds were fitted.
        float previousScale = Math.min(PREVIOUS_COMPACT_SCALE, Math.min(
            (float) SLOT_EDGE / bounds.width(), (float) SLOT_EDGE / bounds.height()));
        float maxScale = Math.min(1f, (SLOT_EDGE + 1f) / textWidth);
        float scale = Math.min(previousScale * COMPACT_SCALE_MULTIPLIER, maxScale);
        // Use the same right edge and text row as GuiGraphics.renderItemCount.
        // Scaling from that lower-right corner keeps the margin independent of digit count.
        float textY = y + VANILLA_TEXT_Y + (SLOT_EDGE - VANILLA_TEXT_Y) * (1f - scale);
        graphics.enableScissor(x - 1, y - 1, x + SLOT_EDGE, y + SLOT_EDGE);
        var pose = graphics.pose();
        pose.pushMatrix();
        try {
            pose.translate(x + SLOT_EDGE - textWidth * scale, textY);
            pose.scale(scale, scale);
            graphics.drawString(font, text, 0, 0, -1, true);
        } finally {
            pose.popMatrix();
            graphics.disableScissor();
        }
    }

    static List<Component> withTotal(List<Component> tooltip, long actualCount) {
        if (actualCount <= DISPLAY_LIMIT) return tooltip;
        var lines = new ArrayList<>(tooltip);
        lines.add(Component.translatable("tooltip.bausarcanos.stack_total", Long.toString(actualCount))
            .withStyle(ChatFormatting.GRAY));
        return lines;
    }
}
