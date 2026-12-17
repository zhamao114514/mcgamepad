package com.mcgamepad.client;

import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.glfw.GLFW;

/**
 * Forge 事件入口：客户端 tick、键鼠活动检测、界面渲染高亮。
 */
public final class ClientForgeEvents {
    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            ClientRuntime.onClientTick();
        }
    }

    @SubscribeEvent
    public void onKey(InputEvent.Key event) {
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
}
