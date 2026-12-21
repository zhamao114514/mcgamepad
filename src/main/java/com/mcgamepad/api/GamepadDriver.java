package com.mcgamepad.api;

import java.util.List;

/**
 * 手柄后端驱动。SDL3 与 GLFW 都实现本接口，由 DriverManager 按优先级选择。
 */
public interface GamepadDriver extends AutoCloseable {
    String id();

    /** 数值越大越优先。SDL3=100，GLFW=10。 */
    int priority();

    /** 初始化驱动。返回 false 或抛异常表示不可用，由上层尝试下一个驱动。 */
    boolean start();

    /** 轮询设备并刷新设备列表（支持热插拔）。 */
    void poll();

    List<GamepadDevice> devices();

    void stop();

    @Override
    default void close() {
        stop();
    }
}
