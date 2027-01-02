package br.com.petrick.bausarcanos;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;

final class SlotCountText {
    static final int COMPACT_THRESHOLD = 100;
    private static final float COMPACT_SCALE = 7f / 8f;
    private static final int SLOT_EDGE = 17;

    private SlotCountText() {}

    static void draw(GuiGraphics graphics, Font font, String count, int x, int y) {
        var text = Language.getInstance().getVisualOrder(FormattedText.of(count));
        // Measure the rendered glyphs and their vanilla shadow, including custom fonts.
        var bounds = font.prepareText(text, 0f, 0f, -1, true, false, 0).bounds();
        if (bounds == null) return;

        float scale = Math.min(COMPACT_SCALE, Math.min(
            (float) SLOT_EDGE / bounds.width(), (float) SLOT_EDGE / bounds.height()));
        var pose = graphics.pose();
        pose.pushMatrix();
        try {
            pose.translate(x + SLOT_EDGE - bounds.right() * scale, y + SLOT_EDGE - bounds.bottom() * scale);
            pose.scale(scale, scale);
            graphics.drawString(font, text, 0, 0, -1, true);
        } finally {
            pose.popMatrix();
        }
    }
}
