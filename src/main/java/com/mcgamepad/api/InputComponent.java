package com.mcgamepad.api;

/**
 * 输入能力组件：只负责按钮与轴。驱动可独立实现该组件，和震动等其它组件解耦。
 */
public interface InputComponent {
    /** 读取轴值。摇杆 -1..1，扳机 0..1。 */
    float getAxis(Axis axis);

    /** 按钮是否按下。 */
    boolean isButtonDown(Button button);

    /** 刷新底层设备状态；由驱动在轮询时调用。没有缓存状态的驱动可以不实现。 */
    default void poll() {
    }

    default boolean isConnected() {
        return true;
    }
}
