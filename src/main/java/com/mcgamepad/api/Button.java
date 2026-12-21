package com.mcgamepad.api;

/**
 * 与品牌无关的标准化手柄按钮。
 *
 * <p>顺序故意与 SDL_GamepadButton 的前 15 项保持一致，便于 SDL3 驱动直接按索引读取。
 * 对于 Xbox 布局：SOUTH=A、EAST=B、WEST=X、NORTH=Y。</p>
 */
public enum Button {
    SOUTH,
    EAST,
    WEST,
    NORTH,
    BACK,
    GUIDE,
    START,
    LEFT_STICK,
    RIGHT_STICK,
    LEFT_BUMPER,
    RIGHT_BUMPER,
    DPAD_UP,
    DPAD_DOWN,
    DPAD_LEFT,
    DPAD_RIGHT
}
