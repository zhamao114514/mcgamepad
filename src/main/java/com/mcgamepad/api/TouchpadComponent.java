package com.mcgamepad.api;

/**
 * 可选高级能力：触摸板（SDL3 支持 PS4/PS5 等手柄的触摸板）。
 */
public interface TouchpadComponent {
    record Sample(boolean touching, float x, float y, float pressure) {
        public static final Sample NONE = new Sample(false, 0.0F, 0.0F, 0.0F);
    }

    TouchpadComponent NONE = new TouchpadComponent() {
        @Override
        public int getTouchpadCount() {
            return 0;
        }

        @Override
        public int getFingerCount(int touchpad) {
            return 0;
        }

        @Override
        public Sample readFinger(int touchpad, int finger) {
            return Sample.NONE;
        }
    };

    int getTouchpadCount();

    int getFingerCount(int touchpad);

    Sample readFinger(int touchpad, int finger);
}
