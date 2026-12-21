package com.mcgamepad.driver.sdl3;

import com.mcgamepad.api.Axis;
import com.mcgamepad.api.Button;
import com.mcgamepad.api.InputComponent;

/**
 * SDL3 输入组件：缓存 nativeGetState 返回的标准化按钮/轴。
 */
final class Sdl3InputComponent implements InputComponent {
    private static final int BUTTON_COUNT = Button.values().length;
    private static final int AXIS_COUNT = Axis.values().length;

    private final long deviceId;
    private final byte[] rawButtons = new byte[BUTTON_COUNT];
    private final boolean[] buttons = new boolean[BUTTON_COUNT];
    private final float[] axes = new float[AXIS_COUNT];
    private boolean connected = true;

    Sdl3InputComponent(long deviceId) {
        this.deviceId = deviceId;
    }

    @Override
    public void poll() {
        boolean ok = Sdl3Native.nativeGetState(deviceId, rawButtons, axes);
        connected = ok;
        if (!ok) {
            for (int i = 0; i < buttons.length; i++) {
                buttons[i] = false;
            }
            for (int i = 0; i < axes.length; i++) {
                axes[i] = 0.0F;
            }
            return;
        }
        for (int i = 0; i < buttons.length; i++) {
            buttons[i] = rawButtons[i] != 0;
        }
    }

    @Override
    public float getAxis(Axis axis) {
        return axes[axis.ordinal()];
    }

    @Override
    public boolean isButtonDown(Button button) {
        return buttons[button.ordinal()];
    }

    @Override
    public boolean isConnected() {
        return connected;
    }
}
