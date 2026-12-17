package com.mcgamepad.driver.sdl3;

import com.mcgamepad.api.GyroComponent;

/**
 * SDL3 陀螺仪组件（可选能力）。设备打开时 native 桥会尝试启用。
 */
final class Sdl3GyroComponent implements GyroComponent {
    private final long deviceId;
    private final boolean supported;
    private boolean enabled;

    Sdl3GyroComponent(long deviceId) {
        this.deviceId = deviceId;
        this.supported = safeHasGyro(deviceId);
        this.enabled = supported;
    }

    private static boolean safeHasGyro(long deviceId) {
        try {
            return Sdl3Native.nativeHasGyro(deviceId);
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public boolean isSupported() {
        return supported;
    }

    @Override
    public boolean isEnabled() {
        enabled = enabled && supported;
        return enabled;
    }

    @Override
    public boolean setEnabled(boolean enabled) {
        if (!supported) {
            this.enabled = false;
            return false;
        }
        boolean ok = Sdl3Native.nativeSetGyroEnabled(deviceId, enabled);
        if (ok) {
            this.enabled = enabled;
        }
        return ok;
    }

    @Override
    public boolean readGyro(float[] out) {
        return supported && enabled && out != null && out.length >= 3 && Sdl3Native.nativeReadGyro(deviceId, out);
    }
}
