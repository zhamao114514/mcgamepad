package com.mcgamepad.client;

import com.mcgamepad.api.ButtonBinding;
import com.mcgamepad.api.InputState;
import com.mcgamepad.config.GamepadConfig;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * 把手柄按键映射为 Minecraft 键盘按键。
 *
 * <p>只在游戏进行中（mode=GAMEPAD 且没有打开界面）生效。通过原版 KeyboardHandler.keyPress
 * 合成按键的按下/松开事件，因此原版与 Mod 的键盘快捷键都能识别；合成事件不会被当作
 * 玩家键鼠活动来切换输入模式。</p>
 */
public final class KeyboardMappingController {
    private static final Logger LOGGER = LoggerFactory.getLogger("mcgamepad-keymap");

    private final Set<Integer> heldKeys = new LinkedHashSet<>();

    public void tick(Minecraft mc, GamepadConfig config, InputState current) {
        if (mc == null || config == null) {
            return;
        }

        Set<Integer> desiredKeys = new LinkedHashSet<>();
        for (Map.Entry<String, String> entry : config.keyboardMappingsView().entrySet()) {
            ButtonBinding source;
            try {
                source = ButtonBinding.parseOrNull(entry.getKey());
            } catch (IllegalArgumentException e) {
                continue;
            }
            if (source == null || !source.isActive(current, config.deadzone)) {
                continue;
            }
            int keyCode = resolveKeyCode(entry.getValue());
            if (keyCode >= 0) {
                desiredKeys.add(keyCode);
            }
        }

        for (int keyCode : new ArrayList<>(heldKeys)) {
            if (!desiredKeys.contains(keyCode)) {
                sendKey(mc, keyCode, GLFW.GLFW_RELEASE);
                heldKeys.remove(keyCode);
            }
        }

        for (int keyCode : desiredKeys) {
            if (heldKeys.contains(keyCode)) {
                continue;
            }
            sendKey(mc, keyCode, GLFW.GLFW_PRESS);
            heldKeys.add(keyCode);
            if (mc.screen != null) {
                // 映射键打开了界面（例如 E 打开背包）：剩余按键等下次再处理，避免注入到新界面。
                break;
            }
        }
    }

    public void releaseAll(Minecraft mc) {
        if (heldKeys.isEmpty() || mc == null) {
            heldKeys.clear();
            return;
        }
        for (int keyCode : new ArrayList<>(heldKeys)) {
            sendKey(mc, keyCode, GLFW.GLFW_RELEASE);
        }
        heldKeys.clear();
    }

    private static int resolveKeyCode(String keyName) {
        try {
            InputConstants.Key key = InputConstants.getKey(keyName);
            if (key == null || key.getType() != InputConstants.Type.KEYSYM
                    || key == InputConstants.UNKNOWN || key.getValue() == InputConstants.UNKNOWN.getValue()) {
                return -1;
            }
            return key.getValue();
        } catch (RuntimeException e) {
            return -1;
        }
    }

    private static void sendKey(Minecraft mc, int keyCode, int action) {
        long window = mc.getWindow().getWindow();
        int scanCode = GLFW.glfwGetKeyScancode(keyCode);
        ClientRuntime.beginSyntheticKeyboard();
        try {
            mc.keyboardHandler.keyPress(window, keyCode, scanCode, action, 0);
        } catch (Throwable t) {
            LOGGER.warn("Failed to inject keyboard key {} action {}: {}", keyCode, action, t.toString());
        } finally {
            ClientRuntime.endSyntheticKeyboard();
        }
    }
}
