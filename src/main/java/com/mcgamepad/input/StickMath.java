package com.mcgamepad.input;

/**
 * 模拟摇杆的死区与曲线工具。输出范围 [-1, 1]。
 */
public final class StickMath {
    private StickMath() {
    }

    /**
     * 径向死区：同时处理两轴，返回缩放系数。当摇杆位于死区内时返回 0。
     */
    public static float deadzoneScale(float x, float y, float deadzone) {
        float length = (float) Math.sqrt(x * x + y * y);
        if (length <= deadzone || length <= 1.0E-5F) {
            return 0.0F;
        }
        float clampedLength = Math.min(1.0F, length);
        return ((clampedLength - deadzone) / (1.0F - deadzone)) / length;
    }

    /**
     * 单轴死区，用于界面方向判定。返回归一化后的值。
     */
    public static float applyDeadzone(float value, float deadzone) {
        float abs = Math.abs(value);
        if (abs <= deadzone) {
            return 0.0F;
        }
        float scaled = (abs - deadzone) / (1.0F - deadzone);
        return Math.copySign(scaled, value);
    }

    public static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
