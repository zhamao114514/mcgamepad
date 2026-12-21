/*
 * mcgamepad SDL3 JNI bridge.
 *
 * 该文件只负责把 SDL3 Gamepad API 暴露给 Java 驱动，不包含任何 Minecraft 逻辑。
 * 编译需要 JNI 头文件以及 SDL3 开发包（SDL3/SDL.h、libSDL3）。
 */
#include <jni.h>
#include <SDL3/SDL.h>
#include <stdlib.h>
#include <string.h>

#define MCG_MAX_GAMEPADS 16
#define MCG_BUTTON_COUNT 15
#define MCG_AXIS_COUNT 6

typedef struct McgEntry {
    SDL_JoystickID id;
    SDL_Gamepad *pad;
    int gyro_enabled;
} McgEntry;

static McgEntry g_entries[MCG_MAX_GAMEPADS];
static int g_entry_count = 0;
static int g_initialized = 0;

static McgEntry *mcg_find(SDL_JoystickID id) {
    for (int i = 0; i < g_entry_count; i++) {
        if (g_entries[i].id == id) {
            return &g_entries[i];
        }
    }
    return NULL;
}

static void mcg_close_entry(McgEntry *entry) {
    if (entry->pad) {
        SDL_RumbleGamepad(entry->pad, 0, 0, 0);
        SDL_CloseGamepad(entry->pad);
    }
    entry->id = 0;
    entry->pad = NULL;
    entry->gyro_enabled = 0;
}

static void mcg_close_all(void) {
    for (int i = 0; i < g_entry_count; i++) {
        mcg_close_entry(&g_entries[i]);
    }
    g_entry_count = 0;
}

static int mcg_id_in_list(const SDL_JoystickID *ids, int count, SDL_JoystickID id) {
    for (int i = 0; i < count; i++) {
        if (ids[i] == id) {
            return 1;
        }
    }
    return 0;
}

static SDL_Gamepad *mcg_get_pad(SDL_JoystickID id) {
    McgEntry *entry = mcg_find(id);
    return entry ? entry->pad : NULL;
}

/*
 * 枚举设备、处理热插拔并刷新 SDL 内部状态，返回当前已打开的手柄数量。
 */
JNIEXPORT jint JNICALL
Java_com_mcgamepad_driver_sdl3_Sdl3Native_nativeUpdate(JNIEnv *env, jclass cls) {
    (void)env;
    (void)cls;
    if (!g_initialized) {
        return 0;
    }

    SDL_PumpEvents();
    SDL_UpdateGamepads();

    int id_count = 0;
    SDL_JoystickID *ids = SDL_GetGamepads(&id_count);
    if (!ids) {
        id_count = 0;
    }

    /* 移除已断开的设备（把最后一个元素挪进空位，保持数组紧凑）。 */
    for (int i = 0; i < g_entry_count; ) {
        if (!mcg_id_in_list(ids, id_count, g_entries[i].id)) {
            mcg_close_entry(&g_entries[i]);
            g_entries[i] = g_entries[g_entry_count - 1];
            g_entries[g_entry_count - 1].pad = NULL;
            g_entry_count--;
        } else {
            i++;
        }
    }

    /* 打开新设备。 */
    for (int i = 0; i < id_count && g_entry_count < MCG_MAX_GAMEPADS; i++) {
        if (mcg_find(ids[i])) {
            continue;
        }
        SDL_Gamepad *pad = SDL_OpenGamepad(ids[i]);
        if (!pad) {
            continue;
        }
        McgEntry *entry = &g_entries[g_entry_count++];
        entry->id = ids[i];
        entry->pad = pad;
        entry->gyro_enabled = 0;
        if (SDL_GamepadHasSensor(pad, SDL_SENSOR_GYRO)) {
            if (SDL_SetGamepadSensorEnabled(pad, SDL_SENSOR_GYRO, true)) {
                entry->gyro_enabled = 1;
            }
        }
    }

    SDL_free(ids);
    if (id_count > 0) {
        SDL_UpdateGamepads();
    }
    return g_entry_count;
}

JNIEXPORT jlong JNICALL
Java_com_mcgamepad_driver_sdl3_Sdl3Native_nativeGetDeviceId(JNIEnv *env, jclass cls, jint index) {
    (void)env;
    (void)cls;
    if (index < 0 || index >= g_entry_count) {
        return -1;
    }
    return (jlong)g_entries[index].id;
}

JNIEXPORT jstring JNICALL
Java_com_mcgamepad_driver_sdl3_Sdl3Native_nativeGetDeviceName(JNIEnv *env, jclass cls, jint index) {
    (void)cls;
    if (index < 0 || index >= g_entry_count) {
        return (*env)->NewStringUTF(env, "Gamepad");
    }
    const char *name = SDL_GetGamepadName(g_entries[index].pad);
    if (!name || !name[0]) {
        name = SDL_GetJoystickNameForID(g_entries[index].id);
    }
    return (*env)->NewStringUTF(env, (name && name[0]) ? name : "Gamepad");
}

JNIEXPORT jboolean JNICALL
Java_com_mcgamepad_driver_sdl3_Sdl3Native_nativeGetState(JNIEnv *env, jclass cls,
                                                        jlong id, jbyteArray buttons, jfloatArray axes) {
    (void)cls;
    SDL_Gamepad *pad = mcg_get_pad((SDL_JoystickID)id);
    if (!pad) {
        return JNI_FALSE;
    }
    if (!buttons || !axes ||
        (*env)->GetArrayLength(env, buttons) < MCG_BUTTON_COUNT ||
        (*env)->GetArrayLength(env, axes) < MCG_AXIS_COUNT) {
        return JNI_FALSE;
    }

    jbyte button_values[MCG_BUTTON_COUNT];
    jfloat axis_values[MCG_AXIS_COUNT];

    for (int i = 0; i < MCG_BUTTON_COUNT; i++) {
        button_values[i] = SDL_GetGamepadButton(pad, (SDL_GamepadButton)i) ? 1 : 0;
    }
    for (int i = 0; i < MCG_AXIS_COUNT; i++) {
        Sint16 raw = SDL_GetGamepadAxis(pad, (SDL_GamepadAxis)i);
        float value = (float)raw / 32767.0f;
        if (i == 4 || i == 5) {
            /* 扳机：SDL3 已返回 0..32767，这里再兜底裁剪到 0..1 */
            if (value < 0.0f) value = 0.0f;
            if (value > 1.0f) value = 1.0f;
        } else {
            if (value < -1.0f) value = -1.0f;
            if (value > 1.0f) value = 1.0f;
        }
        axis_values[i] = value;
    }

    (*env)->SetByteArrayRegion(env, buttons, 0, MCG_BUTTON_COUNT, button_values);
    (*env)->SetFloatArrayRegion(env, axes, 0, MCG_AXIS_COUNT, axis_values);
    return JNI_TRUE;
}

JNIEXPORT jboolean JNICALL
Java_com_mcgamepad_driver_sdl3_Sdl3Native_nativeRumble(JNIEnv *env, jclass cls,
                                                     jlong id, jfloat low, jfloat high, jint duration_ms) {
    (void)env;
    (void)cls;
    SDL_Gamepad *pad = mcg_get_pad((SDL_JoystickID)id);
    if (!pad) {
        return JNI_FALSE;
    }
    if (low < 0.0f) low = 0.0f;
    if (low > 1.0f) low = 1.0f;
    if (high < 0.0f) high = 0.0f;
    if (high > 1.0f) high = 1.0f;
    if (duration_ms < 0) duration_ms = 0;
    Uint16 low_u = (Uint16)(low * 65535.0f);
    Uint16 high_u = (Uint16)(high * 65535.0f);
    return SDL_RumbleGamepad(pad, low_u, high_u, (Uint32)duration_ms) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_mcgamepad_driver_sdl3_Sdl3Native_nativeRumbleTriggers(JNIEnv *env, jclass cls,
                                                             jlong id, jfloat left, jfloat right, jint duration_ms) {
    (void)env;
    (void)cls;
    SDL_Gamepad *pad = mcg_get_pad((SDL_JoystickID)id);
    if (!pad) {
        return JNI_FALSE;
    }
    if (left < 0.0f) left = 0.0f;
    if (left > 1.0f) left = 1.0f;
    if (right < 0.0f) right = 0.0f;
    if (right > 1.0f) right = 1.0f;
    if (duration_ms < 0) duration_ms = 0;
    Uint16 left_u = (Uint16)(left * 65535.0f);
    Uint16 right_u = (Uint16)(right * 65535.0f);
    return SDL_RumbleGamepadTriggers(pad, left_u, right_u, (Uint32)duration_ms) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_mcgamepad_driver_sdl3_Sdl3Native_nativeHasRumble(JNIEnv *env, jclass cls, jlong id) {
    (void)env;
    (void)cls;
    SDL_Gamepad *pad = mcg_get_pad((SDL_JoystickID)id);
    if (!pad) {
        return JNI_FALSE;
    }
    SDL_PropertiesID props = SDL_GetGamepadProperties(pad);
    if (!props) {
        return JNI_FALSE;
    }
    return SDL_GetBooleanProperty(props, SDL_PROP_GAMEPAD_CAP_RUMBLE_BOOLEAN, false) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_mcgamepad_driver_sdl3_Sdl3Native_nativeHasGyro(JNIEnv *env, jclass cls, jlong id) {
    (void)env;
    (void)cls;
    SDL_Gamepad *pad = mcg_get_pad((SDL_JoystickID)id);
    return (pad && SDL_GamepadHasSensor(pad, SDL_SENSOR_GYRO)) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_mcgamepad_driver_sdl3_Sdl3Native_nativeSetGyroEnabled(JNIEnv *env, jclass cls,
                                                             jlong id, jboolean enabled) {
    (void)env;
    (void)cls;
    McgEntry *entry = mcg_find((SDL_JoystickID)id);
    if (!entry || !entry->pad) {
        return JNI_FALSE;
    }
    int want = enabled ? 1 : 0;
    if (!SDL_GamepadHasSensor(entry->pad, SDL_SENSOR_GYRO)) {
        return JNI_FALSE;
    }
    if (SDL_SetGamepadSensorEnabled(entry->pad, SDL_SENSOR_GYRO, want != 0)) {
        entry->gyro_enabled = want;
        return JNI_TRUE;
    }
    return JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_mcgamepad_driver_sdl3_Sdl3Native_nativeReadGyro(JNIEnv *env, jclass cls,
                                                       jlong id, jfloatArray out) {
    (void)cls;
    McgEntry *entry = mcg_find((SDL_JoystickID)id);
    if (!entry || !entry->pad || !out || (*env)->GetArrayLength(env, out) < 3) {
        return JNI_FALSE;
    }
    float data[3] = {0.0f, 0.0f, 0.0f};
    if (!SDL_GetGamepadSensorData(entry->pad, SDL_SENSOR_GYRO, data, 3)) {
        return JNI_FALSE;
    }
    (*env)->SetFloatArrayRegion(env, out, 0, 3, data);
    return JNI_TRUE;
}

JNIEXPORT jint JNICALL
Java_com_mcgamepad_driver_sdl3_Sdl3Native_nativeGetTouchpadCount(JNIEnv *env, jclass cls, jlong id) {
    (void)env;
    (void)cls;
    SDL_Gamepad *pad = mcg_get_pad((SDL_JoystickID)id);
    if (!pad) {
        return 0;
    }
    int count = SDL_GetNumGamepadTouchpads(pad);
    return count > 0 ? count : 0;
}

JNIEXPORT jint JNICALL
Java_com_mcgamepad_driver_sdl3_Sdl3Native_nativeGetTouchpadFingerCount(JNIEnv *env, jclass cls,
                                                                      jlong id, jint touchpad) {
    (void)env;
    (void)cls;
    SDL_Gamepad *pad = mcg_get_pad((SDL_JoystickID)id);
    if (!pad || touchpad < 0) {
        return 0;
    }
    int count = SDL_GetNumGamepadTouchpadFingers(pad, touchpad);
    return count > 0 ? count : 0;
}

JNIEXPORT jboolean JNICALL
Java_com_mcgamepad_driver_sdl3_Sdl3Native_nativeReadTouchpad(JNIEnv *env, jclass cls,
                                                           jlong id, jint touchpad, jint finger, jfloatArray out) {
    (void)cls;
    SDL_Gamepad *pad = mcg_get_pad((SDL_JoystickID)id);
    if (!pad || !out || (*env)->GetArrayLength(env, out) < 4) {
        return JNI_FALSE;
    }
    bool down = false;
    float x = 0.0f, y = 0.0f, pressure = 0.0f;
    if (!SDL_GetGamepadTouchpadFinger(pad, touchpad, finger, &down, &x, &y, &pressure)) {
        return JNI_FALSE;
    }
    jfloat values[4] = {down ? 1.0f : 0.0f, x, y, pressure};
    (*env)->SetFloatArrayRegion(env, out, 0, 4, values);
    return JNI_TRUE;
}

JNIEXPORT jboolean JNICALL
Java_com_mcgamepad_driver_sdl3_Sdl3Native_nativeInit(JNIEnv *env, jclass cls) {
    (void)env;
    (void)cls;
    if (g_initialized) {
        return JNI_TRUE;
    }
#ifdef _WIN32
    /*
     * RawInput 手柄后端的震动依赖与 XInput / Windows.Gaming.Input 成功关联，
     * 部分 Xbox 布局手柄无法关联时会完全没有震动。改用 XInput / DirectInput / HIDAPI 后端。
     * 设置 MCGAMEPAD_SDL_RAWINPUT=1 可临时恢复 RawInput 对比诊断。
     */
    const char *rawinput_override = getenv("MCGAMEPAD_SDL_RAWINPUT");
    if (!rawinput_override || strcmp(rawinput_override, "1") != 0) {
        SDL_SetHint(SDL_HINT_JOYSTICK_RAWINPUT, "0");
    }
#endif
    if (!SDL_InitSubSystem(SDL_INIT_GAMEPAD)) {
        return JNI_FALSE;
    }
    g_initialized = 1;
    return JNI_TRUE;
}

JNIEXPORT void JNICALL
Java_com_mcgamepad_driver_sdl3_Sdl3Native_nativeShutdown(JNIEnv *env, jclass cls) {
    (void)env;
    (void)cls;
    if (!g_initialized) {
        return;
    }
    mcg_close_all();
    SDL_QuitSubSystem(SDL_INIT_GAMEPAD);
    g_initialized = 0;
}

JNIEXPORT jstring JNICALL
Java_com_mcgamepad_driver_sdl3_Sdl3Native_nativeGetError(JNIEnv *env, jclass cls) {
    (void)cls;
    const char *err = SDL_GetError();
    return (*env)->NewStringUTF(env, err ? err : "");
}
