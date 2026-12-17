package com.mcgamepad.driver.glfw;

import com.mcgamepad.api.Axis;
import com.mcgamepad.api.Button;
import com.mcgamepad.api.InputComponent;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWGamepadState;

/**
 * GLFW 回退输入组件。使用 GLFW 自带的 gamepad mapping 数据库，
 * 因此同样支持 Xbox 布局以及大多数常见手柄。
 *
 * <p>注意：这里绝不调用 glfwTerminate()，Minecraft 自己管理 GLFW 生命周期。</p>
 */
final class GlfwInputComponent implements InputComponent {
    private final int joystickId;
    private final GLFWGamepadState state;
    private boolean connected = true;
    private boolean freed;

    GlfwInputComponent(int joystickId) {
        this.joystickId = joystickId;
        this.state = GLFWGamepadState.create();
    }

    @Override
    public void poll() {
        if (freed) {
            connected = false;
            return;
        }
        connected = GLFW.glfwGetGamepadState(joystickId, state);
    }

    @Override
    public float getAxis(Axis axis) {
        if (!connected || freed) {
            return 0.0F;
        }
        float value = state.axes(axisIndex(axis));
        if (axis == Axis.LEFT_TRIGGER || axis == Axis.RIGHT_TRIGGER) {
            value = (value + 1.0F) * 0.5F;
            return clamp(value, 0.0F, 1.0F);
        }
        return clamp(value, -1.0F, 1.0F);
    }

    @Override
    public boolean isButtonDown(Button button) {
        return connected && !freed && state.buttons(buttonIndex(button)) != 0;
    }

    @Override
    public boolean isConnected() {
        return connected && !freed;
    }

    void close() {
        if (!freed) {
            freed = true;
            connected = false;
            state.free();
        }
    }

    private static int buttonIndex(Button button) {
        return switch (button) {
            case SOUTH -> GLFW.GLFW_GAMEPAD_BUTTON_A;
            case EAST -> GLFW.GLFW_GAMEPAD_BUTTON_B;
            case WEST -> GLFW.GLFW_GAMEPAD_BUTTON_X;
            case NORTH -> GLFW.GLFW_GAMEPAD_BUTTON_Y;
            case BACK -> GLFW.GLFW_GAMEPAD_BUTTON_BACK;
            case GUIDE -> GLFW.GLFW_GAMEPAD_BUTTON_GUIDE;
            case START -> GLFW.GLFW_GAMEPAD_BUTTON_START;
            case LEFT_STICK -> GLFW.GLFW_GAMEPAD_BUTTON_LEFT_THUMB;
            case RIGHT_STICK -> GLFW.GLFW_GAMEPAD_BUTTON_RIGHT_THUMB;
            case LEFT_BUMPER -> GLFW.GLFW_GAMEPAD_BUTTON_LEFT_BUMPER;
            case RIGHT_BUMPER -> GLFW.GLFW_GAMEPAD_BUTTON_RIGHT_BUMPER;
            case DPAD_UP -> GLFW.GLFW_GAMEPAD_BUTTON_DPAD_UP;
            case DPAD_DOWN -> GLFW.GLFW_GAMEPAD_BUTTON_DPAD_DOWN;
            case DPAD_LEFT -> GLFW.GLFW_GAMEPAD_BUTTON_DPAD_LEFT;
            case DPAD_RIGHT -> GLFW.GLFW_GAMEPAD_BUTTON_DPAD_RIGHT;
        };
    }

    private static int axisIndex(Axis axis) {
        return switch (axis) {
            case LEFT_X -> GLFW.GLFW_GAMEPAD_AXIS_LEFT_X;
            case LEFT_Y -> GLFW.GLFW_GAMEPAD_AXIS_LEFT_Y;
            case RIGHT_X -> GLFW.GLFW_GAMEPAD_AXIS_RIGHT_X;
            case RIGHT_Y -> GLFW.GLFW_GAMEPAD_AXIS_RIGHT_Y;
            case LEFT_TRIGGER -> GLFW.GLFW_GAMEPAD_AXIS_LEFT_TRIGGER;
            case RIGHT_TRIGGER -> GLFW.GLFW_GAMEPAD_AXIS_RIGHT_TRIGGER;
        };
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
