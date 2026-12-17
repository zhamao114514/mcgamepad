package com.mcgamepad.driver.sdl3;

import com.mcgamepad.api.GamepadDevice;
import com.mcgamepad.api.GyroComponent;
import com.mcgamepad.api.RumbleComponent;
import com.mcgamepad.api.TouchpadComponent;

/**
 * SDL3 设备：输入/震动/陀螺仪/触摸板组件在此组合。
 */
final class Sdl3Device extends GamepadDevice {
    private final Sdl3InputComponent input;
    private final Sdl3RumbleComponent rumble;
    private final GyroComponent gyro;
    private final TouchpadComponent touchpad;

    Sdl3Device(long id, String name) {
        super(id, name, new Sdl3InputComponent(id), new Sdl3RumbleComponent(id));
        this.input = (Sdl3InputComponent) super.input();
        this.rumble = (Sdl3RumbleComponent) super.rumble();
        this.gyro = new Sdl3GyroComponent(id);
        this.touchpad = new Sdl3TouchpadComponent(id);
    }

    @Override
    public RumbleComponent rumble() {
        return rumble;
    }

    @Override
    public GyroComponent gyro() {
        return gyro;
    }

    @Override
    public TouchpadComponent touchpad() {
        return touchpad;
    }

    @Override
    public String driverId() {
        return Sdl3Driver.ID;
    }

    @Override
    public void close() {
        rumble.stop();
    }
}
