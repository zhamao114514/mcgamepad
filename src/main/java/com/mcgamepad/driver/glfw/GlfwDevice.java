package com.mcgamepad.driver.glfw;

import com.mcgamepad.api.GamepadDevice;
import org.lwjgl.glfw.GLFW;

/**
 * GLFW 回退设备。
 */
final class GlfwDevice extends GamepadDevice {
    private final GlfwInputComponent input;
    private final GlfwRumbleComponent rumble;

    GlfwDevice(int joystickId, String name) {
        super(joystickId, name, new GlfwInputComponent(joystickId), new GlfwRumbleComponent());
        this.input = (GlfwInputComponent) super.input();
        this.rumble = (GlfwRumbleComponent) super.rumble();
    }

    @Override
    public String driverId() {
        return GlfwDriver.ID;
    }

    @Override
    public void close() {
        input.close();
        rumble.stop();
    }

    static String nameOf(int joystickId) {
        String name = GLFW.glfwGetGamepadName(joystickId);
        if (name == null || name.isBlank()) {
            name = GLFW.glfwGetJoystickName(joystickId);
        }
        return name == null || name.isBlank() ? "Gamepad " + joystickId : name;
    }
}
