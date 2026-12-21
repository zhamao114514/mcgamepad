package com.mcgamepad.api;

import java.util.Collection;

/**
 * 某一时刻合并后的手柄状态快照（多设备时按钮按 OR 合并，轴取绝对值最大者）。
 */
public final class InputState {
    private static final Button[] BUTTONS = Button.values();
    private static final Axis[] AXES = Axis.values();

    private final boolean[] buttons;
    private final float[] axes;
    private final boolean connected;

    private InputState(boolean[] buttons, float[] axes, boolean connected) {
        this.buttons = buttons;
        this.axes = axes;
        this.connected = connected;
    }

    public static InputState empty() {
        return new InputState(new boolean[BUTTONS.length], new float[AXES.length], false);
    }

    public static InputState fromDevices(Collection<? extends GamepadDevice> devices) {
        boolean[] buttons = new boolean[BUTTONS.length];
        float[] axes = new float[AXES.length];
        boolean connected = false;

        for (GamepadDevice device : devices) {
            InputComponent input = device.input();
            if (!input.isConnected()) {
                continue;
            }
            connected = true;
            for (int i = 0; i < BUTTONS.length; i++) {
                buttons[i] |= input.isButtonDown(BUTTONS[i]);
            }
            for (int i = 0; i < AXES.length; i++) {
                float value = input.getAxis(AXES[i]);
                if (Math.abs(value) > Math.abs(axes[i])) {
                    axes[i] = value;
                }
            }
        }
        return new InputState(buttons, axes, connected);
    }

    public boolean connected() {
        return connected;
    }

    public boolean button(Button button) {
        return buttons[button.ordinal()];
    }

    public float axis(Axis axis) {
        return axes[axis.ordinal()];
    }

    /** 是否存在超过阈值的原始输入（用于自动切换到手柄模式）。 */
    public boolean hasActivity(float deadzone) {
        if (!connected) {
            return false;
        }
        for (boolean pressed : buttons) {
            if (pressed) {
                return true;
            }
        }
        for (Axis axis : AXES) {
            float value = axes[axis.ordinal()];
            float threshold = (axis == Axis.LEFT_TRIGGER || axis == Axis.RIGHT_TRIGGER) ? deadzone : deadzone;
            if (Math.abs(value) > threshold) {
                return true;
            }
        }
        return false;
    }

    public boolean isActive(ButtonBinding binding, float deadzone) {
        return binding != null && binding.isActive(this, deadzone);
    }
}
