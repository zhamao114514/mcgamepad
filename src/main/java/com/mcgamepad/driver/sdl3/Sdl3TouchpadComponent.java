package com.mcgamepad.driver.sdl3;

import com.mcgamepad.api.TouchpadComponent;

/**
 * SDL3 触摸板组件（PS4/PS5 等手柄可选）。
 */
final class Sdl3TouchpadComponent implements TouchpadComponent {
    private final long deviceId;
    private final int count;

    Sdl3TouchpadComponent(long deviceId) {
        this.deviceId = deviceId;
        this.count = Sdl3Native.nativeGetTouchpadCount(deviceId);
    }

    @Override
    public int getTouchpadCount() {
        return count;
    }

    @Override
    public int getFingerCount(int touchpad) {
        if (touchpad < 0 || touchpad >= count) {
            return 0;
        }
        return Sdl3Native.nativeGetTouchpadFingerCount(deviceId, touchpad);
    }

    @Override
    public Sample readFinger(int touchpad, int finger) {
        if (touchpad < 0 || touchpad >= count) {
            return Sample.NONE;
        }
        float[] values = new float[4];
        if (!Sdl3Native.nativeReadTouchpad(deviceId, touchpad, finger, values)) {
            return Sample.NONE;
        }
        return new Sample(values[0] > 0.5F, values[1], values[2], values[3]);
    }
}
