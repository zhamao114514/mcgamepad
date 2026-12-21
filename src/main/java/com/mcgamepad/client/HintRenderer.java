package com.mcgamepad.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * 手柄提示条渲染：直接使用文字显示键名，不再绘制图片。
 */
public final class HintRenderer {
    private HintRenderer() {
    }

    public record Hint(String token, String label) {
    }

    public static void draw(GuiGraphics graphics, Font font, List<Hint> hints,
                            int startX, int startY, int maxX) {
        int x = startX;
        int y = startY;
        for (Hint hint : hints) {
            String text = displayText(hint);
            int textWidth = font.width(text);
            if (x > startX && x + textWidth + 6 > maxX) {
                x = startX;
                y += 15;
            }
            graphics.fill(x - 2, y - 2, x + textWidth + 4, y + 12, 0x99000000);
            graphics.drawString(font, text, x, y + 1, 0xFFFFFFFF, true);
            x += textWidth + 8;
        }
    }

    private static String displayText(Hint hint) {
        if (hint.token() == null) {
            return hint.label();
        }
        String keyName = Component.translatable("screen.mcgamepad.key." + hint.token()).getString();
        return "[" + keyName + "] " + hint.label();
    }
}
