package com.mcgamepad.api;

/**
 * 震动能力凝聚组件。独立于输入组件，可单独替换（例如不支持震动的 GLFW 回退实现）。
 */
public interface RumbleComponent {
    boolean isSupported();

    /** low/high 范围 0..1，durationMs 为持续毫秒数；0 表示停止。 */
    boolean rumble(float lowFrequency, float highFrequency, int durationMs);

    /** 可选：左右握把扳机震动。 */
    default boolean rumbleTriggers(float left, float right, int durationMs) {
        return false;
    }

    default void stop() {
        rumble(0.0F, 0.0F, 0);
    }
}
