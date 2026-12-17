package com.mcgamepad.driver.glfw;

import com.mcgamepad.api.RumbleComponent;

/**
 * GLFW 没有标准震动 API，因此回退驱动提供的是空实现；能力检测会报告不支持。
 */
final class GlfwRumbleComponent implements RumbleComponent {
    @Override
    public boolean isSupported() {
        return false;
    }

    @Override
    public boolean rumble(float lowFrequency, float highFrequency, int durationMs) {
        return false;
    }
}
