package com.mcgamepad.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.glfw.GLFW;

/**
 * Forge 事件入口：客户端 tick、键鼠活动检测、界面渲染高亮与暂停菜单按钮。
 */
public final class ClientForgeEvents {
    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            ClientRuntime.onClientTick();
            KeyMapping key = ClientBootstrap.openSettingsKey();
            if (key != null) {
                while (key.consumeClick()) {
                    Minecraft mc = Minecraft.getInstance();
                    if (mc.screen == null && ClientRuntime.config() != null) {
                        mc.setScreen(new GamepadSettingsScreen(null, GamepadSettingsScreen.Page.PARAMS));
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public void onKey(InputEvent.Key event) {
        if (event.getAction() == GLFW.GLFW_PRESS && event.getKey() == GLFW.GLFW_KEY_PAGE_DOWN) {
            ClientRuntime.toggleHints();
        }
        if (event.getAction() != GLFW.GLFW_RELEASE) {
            ClientRuntime.onKeyboardActivity();
        }
    }

    @SubscribeEvent
    public void onMouseButton(InputEvent.MouseButton event) {
        if (event.getAction() != GLFW.GLFW_RELEASE) {
            ClientRuntime.onKeyboardActivity();
        }
    }

    @SubscribeEvent
    public void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        ClientRuntime.onKeyboardActivity();
    }

    @SubscribeEvent
    public void onScreenRender(ScreenEvent.Render.Post event) {
        GamepadHudOverlay.renderScreen(event.getScreen(), event.getGuiGraphics());
    }

    @SubscribeEvent
    public void onScreenKey(ScreenEvent.KeyPressed.Post event) {
        ClientRuntime.onKeyboardActivity();
    }

    @SubscribeEvent
    public void onScreenMouseClick(ScreenEvent.MouseButtonPressed.Post event) {
        ClientRuntime.onKeyboardActivity();
    }

    @SubscribeEvent
    public void onScreenMouseScroll(ScreenEvent.MouseScrolled.Post event) {
        ClientRuntime.onKeyboardActivity();
    }

    @SubscribeEvent
    public void onScreenInit(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();
        if (!(screen instanceof PauseScreen)) {
            return;
        }

        int buttonWidth = Math.min(120, Math.max(80, screen.width - 16));
        int buttonHeight = 20;
        int[][] candidates = {
                {screen.width - buttonWidth - 8, screen.height - buttonHeight - 9},
                {8, screen.height - buttonHeight - 9},
                {screen.width - buttonWidth - 8, 8},
                {8, 8}
        };

        for (int[] candidate : candidates) {
            int x = candidate[0];
            int y = candidate[1];
            if (x < 0 || y < 0 || x + buttonWidth > screen.width || y + buttonHeight > screen.height) {
                continue;
            }
            if (intersectsExisting(screen, x, y, buttonWidth, buttonHeight, 4)) {
                continue;
            }
            Button button = Button.builder(
                            Component.translatable("screen.mcgamepad.open"),
                            pressed -> Minecraft.getInstance().setScreen(
                                    new GamepadSettingsScreen(screen, GamepadSettingsScreen.Page.PARAMS)))
                    .bounds(x, y, buttonWidth, buttonHeight)
                    .build();
            event.addListener(button);
            return;
        }
    }

    private static boolean intersectsExisting(Screen screen, int x, int y, int width, int height, int margin) {
        for (var child : screen.children()) {
            if (!(child instanceof AbstractWidget widget) || !widget.visible) {
                continue;
            }
            if (widget.getWidth() <= 0 || widget.getHeight() <= 0) {
                continue;
            }
            boolean overlapX = x - margin < widget.getX() + widget.getWidth()
                    && x + width + margin > widget.getX();
            boolean overlapY = y - margin < widget.getY() + widget.getHeight()
                    && y + height + margin > widget.getY();
            if (overlapX && overlapY) {
                return true;
            }
        }
        return false;
    }
}
