package com.mcgamepad.api;

/**
 * 一个已打开的手柄设备，聚合独立的组件。新增能力只需增加组件接口并在设备上暴露，
 * 不需要改动现有输入/震动实现。
 */
public abstract class GamepadDevice implements AutoCloseable {
    private final long id;
    private final String name;
    private final InputComponent input;
    private final RumbleComponent rumble;

    protected GamepadDevice(long id, String name, InputComponent input, RumbleComponent rumble) {
        this.id = id;
        this.name = name == null || name.isBlank() ? "Gamepad " + id : name;
        this.input = input;
        this.rumble = rumble;
    }

    public long id() {
        return id;
    }

    public String name() {
        return name;
    }

    public InputComponent input() {
        return input;
    }

    public RumbleComponent rumble() {
        return rumble;
    }

    public GyroComponent gyro() {
        return GyroComponent.NONE;
    }

    public TouchpadComponent touchpad() {
        return TouchpadComponent.NONE;
    }

    /** 轮询并刷新本设备的状态。 */
    public void poll() {
        input.poll();
    }

    public abstract String driverId();

    @Override
    public void close() {
        rumble.stop();
    }
}
