package com.mcgamepad.driver.sdl3;

import com.mcgamepad.api.RumbleComponent;

/**
 * SDL3 震动组件，支持握柄双马达与扳机震动。
 */
final class Sdl3RumbleComponent implements RumbleComponent {
    private final long deviceId;

    Sdl3RumbleComponent(long deviceId) {
        this.deviceId = deviceId;
    }

    @Override
    public boolean isSupported() {
        return true;
    }

    @Override
    public boolean rumble(float lowFrequency, float highFrequency, int durationMs) {
        return Sdl3Native.nativeRumble(deviceId, clamp01(lowFrequency), clamp01(highFrequency), Math.max(0, durationMs));
    }

    @Override
    public boolean rumbleTriggers(float left, float right, int durationMs) {
        return Sdl3Native.nativeRumbleTriggers(deviceId, clamp01(left), clamp01(right), Math.max(0, durationMs));
    }

    private static float clamp01(float value) {
        if (!Float.isFinite(value)) {
            return 0.0F;
        }
        return Math.max(0.0F, Math.min(1.0F, value));
    }
}
