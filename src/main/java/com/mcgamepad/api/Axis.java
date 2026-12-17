package com.mcgamepad.api;

/**
 * 与品牌无关的标准化手柄轴。摇杆范围 [-1, 1]，扳机范围 [0, 1]。
 *
 * <p>顺序与 SDL_GamepadAxis 前 6 项一致。</p>
 */
public enum Axis {
    LEFT_X,
    LEFT_Y,
    RIGHT_X,
    RIGHT_Y,
    LEFT_TRIGGER,
    RIGHT_TRIGGER
}
