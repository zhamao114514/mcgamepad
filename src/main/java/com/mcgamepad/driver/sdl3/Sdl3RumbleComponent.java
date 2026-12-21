package com.mcgamepad.driver.sdl3;

import com.mcgamepad.api.RumbleComponent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * SDL3 震动组件，支持握柄双马达与扳机震动。
 */
final class Sdl3RumbleComponent implements RumbleComponent {
    private static final Logger LOGGER = LoggerFactory.getLogger("mcgamepad-rumble");

    private final long deviceId;
    private final boolean supported;
    private boolean failureLogged;

    Sdl3RumbleComponent(long deviceId) {
        this.deviceId = deviceId;
        boolean hasRumble = false;
        try {
            hasRumble = Sdl3Native.nativeHasRumble(deviceId);
        } catch (Throwable t) {
            LOGGER.warn("Failed to query rumble capability: {}", t.toString());
        }
        this.supported = hasRumble;
    }

    @Override
    public boolean isSupported() {
        return supported;
    }

    @Override
    public boolean rumble(float lowFrequency, float highFrequency, int durationMs) {
        if (!supported) {
            return false;
        }
        boolean ok = Sdl3Native.nativeRumble(deviceId, clamp01(lowFrequency), clamp01(highFrequency), Math.max(0, durationMs));
        if (!ok && !failureLogged) {
            failureLogged = true;
            String error = "";
            try {
                error = Sdl3Native.nativeGetError();
            } catch (Throwable ignored) {
            }
            LOGGER.warn("SDL3 rumble failed for device {}: {}", deviceId, error);
        }
        return ok;
    }

    @Override
    public boolean rumbleTriggers(float left, float right, int durationMs) {
        if (!supported) {
            return false;
        }
        return Sdl3Native.nativeRumbleTriggers(deviceId, clamp01(left), clamp01(right), Math.max(0, durationMs));
    }

    private static float clamp01(float value) {
        if (!Float.isFinite(value)) {
            return 0.0F;
        }
        return Math.max(0.0F, Math.min(1.0F, value));
    }
}
