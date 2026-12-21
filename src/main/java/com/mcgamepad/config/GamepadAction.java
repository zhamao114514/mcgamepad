package com.mcgamepad.config;

/**
 * 可在配置中重新绑定的游戏内动作。界面导航动作固定为 A/B/X/方向键，不在此列。
 */
public enum GamepadAction {
    JUMP("a", "hud.mcgamepad.action.jump"),
    SNEAK("b", "hud.mcgamepad.action.sneak"),
    ATTACK("rt", "hud.mcgamepad.action.attack"),
    USE("lt", "hud.mcgamepad.action.use"),
    INVENTORY("x", "hud.mcgamepad.action.inventory"),
    DROP("y", "hud.mcgamepad.action.drop"),
    SPRINT("l3", "hud.mcgamepad.action.sprint"),
    PAUSE("start", "hud.mcgamepad.action.pause"),
    CHAT("back", "hud.mcgamepad.action.chat"),
    HOTBAR_PREV("lb", "hud.mcgamepad.action.hotbar_prev"),
    HOTBAR_NEXT("rb", "hud.mcgamepad.action.hotbar_next"),
    AIM_ASSIST("r3", "hud.mcgamepad.action.aim_assist");

    private final String defaultToken;
    private final String labelKey;

    GamepadAction(String defaultToken, String labelKey) {
        this.defaultToken = defaultToken;
        this.labelKey = labelKey;
    }

    public String defaultToken() {
        return defaultToken;
    }

    public String labelKey() {
        return labelKey;
    }
}
