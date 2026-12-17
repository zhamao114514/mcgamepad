package com.mcgamepad.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * 手柄提示条渲染：每个提示由图标 + 本地化文字组成，只在手柄模式下显示。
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
            ResourceLocation texture = iconFor(hint.token());
            int iconWidth = texture == null ? 0 : 12;
            int textWidth = font.width(hint.label());
            int itemWidth = iconWidth + (iconWidth > 0 ? 2 : 0) + textWidth;

            if (x > startX && x + itemWidth + 5 > maxX) {
                x = startX;
                y += 15;
            }

            graphics.fill(x - 2, y - 2, x + itemWidth + 3, y + 12, 0x99000000);
            if (texture != null) {
                graphics.blit(texture, x, y, 0.0F, 0.0F, 12, 12, 32, 32);
            }
            graphics.drawString(font, hint.label(), x + iconWidth + (iconWidth > 0 ? 2 : 0), y + 2, 0xFFFFFFFF, true);
            x += itemWidth + 7;
        }
    }

    public static ResourceLocation iconFor(String token) {
        if (token == null) {
            return null;
        }
        String name = switch (token) {
            case "a", "south" -> "button_a";
            case "b", "east" -> "button_b";
            case "x", "west" -> "button_x";
            case "y", "north" -> "button_y";
            case "lb" -> "bumper_lb";
            case "rb" -> "bumper_rb";
            case "lt" -> "trigger_lt";
            case "rt" -> "trigger_rt";
            case "start" -> "button_start";
            case "back" -> "button_back";
            case "guide" -> "button_guide";
            case "l3", "ls" -> "stick_l3";
            case "r3", "rs" -> "stick_r3";
            case "dpad", "dpad_up", "dpad_down", "dpad_left", "dpad_right" -> "dpad";
            default -> null;
        };
        return name == null ? null : new ResourceLocation("mcgamepad", "textures/gui/gamepad/" + name + ".png");
    }
}
