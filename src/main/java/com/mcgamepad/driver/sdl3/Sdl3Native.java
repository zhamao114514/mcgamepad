package com.mcgamepad.driver.sdl3;

/**
 * 与 native/sdl3_bridge.c 对应的 JNI 方法。所有方法都由 Sdl3Driver 在客户端主线程调用。
 */
final class Sdl3Native {
    private Sdl3Native() {
    }

    static native boolean nativeInit();

    static native void nativeShutdown();

    static native int nativeUpdate();

    static native long nativeGetDeviceId(int index);

    static native String nativeGetDeviceName(int index);

    static native boolean nativeGetState(long id, byte[] buttons, float[] axes);

    static native boolean nativeRumble(long id, float low, float high, int durationMs);

    static native boolean nativeRumbleTriggers(long id, float left, float right, int durationMs);

    static native boolean nativeHasRumble(long id);

    static native boolean nativeHasGyro(long id);

    static native boolean nativeSetGyroEnabled(long id, boolean enabled);

    static native boolean nativeReadGyro(long id, float[] out);

    static native int nativeGetTouchpadCount(long id);

    static native int nativeGetTouchpadFingerCount(long id, int touchpad);

    static native boolean nativeReadTouchpad(long id, int touchpad, int finger, float[] out);

    static native String nativeGetError();
}
