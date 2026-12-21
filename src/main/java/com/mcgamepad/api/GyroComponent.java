package com.mcgamepad.api;

/**
 * 可选高级能力：陀螺仪。并非所有手柄都支持，也不要求 GLFW 回退支持。
 */
public interface GyroComponent {
    GyroComponent NONE = new GyroComponent() {
        @Override
        public boolean isSupported() {
            return false;
        }

        @Override
        public boolean isEnabled() {
            return false;
        }

        @Override
        public boolean setEnabled(boolean enabled) {
            return false;
        }

        @Override
        public boolean readGyro(float[] out) {
            return false;
        }
    };

    boolean isSupported();

    boolean isEnabled();

    boolean setEnabled(boolean enabled);

    /**
     * 读取角速度（rad/s 或设备原始单位，取决于驱动）到 out[0..2]。
     * @return 成功读取返回 true
     */
    boolean readGyro(float[] out);
}
