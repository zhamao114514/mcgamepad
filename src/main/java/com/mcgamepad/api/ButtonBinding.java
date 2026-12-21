package com.mcgamepad.api;

import java.util.Locale;

/**
 * 逻辑动作到具体按钮/轴阈值的绑定。解析文本如 "a"、"rt"、"dpad_up"。
 */
public final class ButtonBinding {
    private final Button button;
    private final Axis axis;
    private final float threshold;

    private ButtonBinding(Button button, Axis axis, float threshold) {
        this.button = button;
        this.axis = axis;
        this.threshold = threshold;
    }

    public static ButtonBinding of(Button button) {
        return new ButtonBinding(button, null, 0.0F);
    }

    public static ButtonBinding ofAxis(Axis axis, float threshold) {
        return new ButtonBinding(null, axis, threshold);
    }

    public boolean isActive(InputState state, float deadzone) {
        if (button != null) {
            return state.button(button);
        }
        float value = state.axis(axis);
        if (axis == Axis.LEFT_TRIGGER || axis == Axis.RIGHT_TRIGGER) {
            return value >= Math.max(threshold, deadzone);
        }
        return Math.abs(value) >= Math.max(threshold, deadzone);
    }

    public static ButtonBinding parse(String token) {
        if (token == null) {
            throw new IllegalArgumentException("empty binding");
        }
        String s = token.trim().toLowerCase(Locale.ROOT).replace("-", "_");
        return switch (s) {
            case "a", "south", "cross" -> of(Button.SOUTH);
            case "b", "east", "circle" -> of(Button.EAST);
            case "x", "west", "square" -> of(Button.WEST);
            case "y", "north", "triangle" -> of(Button.NORTH);
            case "back", "view", "select" -> of(Button.BACK);
            case "guide", "home", "xbox" -> of(Button.GUIDE);
            case "start", "menu", "options" -> of(Button.START);
            case "ls", "l3", "left_stick" -> of(Button.LEFT_STICK);
            case "rs", "r3", "right_stick" -> of(Button.RIGHT_STICK);
            case "lb", "l1", "left_bumper", "left_shoulder" -> of(Button.LEFT_BUMPER);
            case "rb", "r1", "right_bumper", "right_shoulder" -> of(Button.RIGHT_BUMPER);
            case "dpad_up", "up", "d_up" -> of(Button.DPAD_UP);
            case "dpad_down", "down", "d_down" -> of(Button.DPAD_DOWN);
            case "dpad_left", "left", "d_left" -> of(Button.DPAD_LEFT);
            case "dpad_right", "right", "d_right" -> of(Button.DPAD_RIGHT);
            case "lt", "l2", "left_trigger" -> ofAxis(Axis.LEFT_TRIGGER, 0.5F);
            case "rt", "r2", "right_trigger" -> ofAxis(Axis.RIGHT_TRIGGER, 0.5F);
            default -> throw new IllegalArgumentException("未知手柄绑定: " + token);
        };
    }

    /**
     * 解析绑定文本；空字符串、none、unbound 返回 null，表示不绑定任何按键。
     */
    public static ButtonBinding parseOrNull(String token) {
        if (token == null) {
            return null;
        }
        String value = token.trim();
        if (value.isEmpty() || value.equalsIgnoreCase("none") || value.equalsIgnoreCase("unbound")) {
            return null;
        }
        return parse(value);
    }

    public String token() {
        if (button != null) {
            return switch (button) {
                case SOUTH -> "a";
                case EAST -> "b";
                case WEST -> "x";
                case NORTH -> "y";
                case BACK -> "back";
                case GUIDE -> "guide";
                case START -> "start";
                case LEFT_STICK -> "l3";
                case RIGHT_STICK -> "r3";
                case LEFT_BUMPER -> "lb";
                case RIGHT_BUMPER -> "rb";
                case DPAD_UP -> "dpad_up";
                case DPAD_DOWN -> "dpad_down";
                case DPAD_LEFT -> "dpad_left";
                case DPAD_RIGHT -> "dpad_right";
            };
        }
        return axis == Axis.LEFT_TRIGGER ? "lt" : "rt";
    }
}
