package com.mcgamepad.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mcgamepad.api.ButtonBinding;
import com.mojang.blaze3d.platform.InputConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 客户端配置 config/mcgamepad.json。通过游戏内设置界面修改会即时生效并自动保存；
 * 手动编辑文件后需要重启客户端。
 *
 * <p>bindings 中缺少某个动作或写成空字符串，表示该动作不绑定任何手柄按键。
 * keyboardMappings 的键是手柄按键 token，值是 Minecraft 键盘键名称（如 key.keyboard.f5）。</p>
 */
public final class GamepadConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("mcgamepad-config");

    /** auto / sdl3 / glfw。auto 下 SDL3 优先、失败回退 GLFW。 */
    public String driver = "auto";

    /** 摇杆死区。 */
    public float deadzone = 0.18F;

    /** 视角速度：满偏时每秒转动角度。 */
    public float lookSensitivity = 720.0F;

    public boolean invertLookY = false;

    /** 辅助瞄准总开关，由游戏内默认 R3 的“辅助瞄准”动作切换并保存。 */
    public boolean aimAssistEnabled = false;

    /** 辅助瞄准强度倍率：0.0 关闭减速，1.0 为当前默认强度，3.0 为最高；保存为 0.0–3.0。 */
    public float aimAssistStrength = 1.0F;

    /** 辅助瞄准可作用的目标类别；三者独立开关。 */
    public boolean aimAssistHostile = true;
    public boolean aimAssistPlayers = true;
    public boolean aimAssistNeutral = true;

    /** 是否显示屏幕上的手柄按键提示（默认开启，可用 Page Down 切换）。 */
    public boolean showHints = true;

    /** 整体震动强度倍率：0.0 关闭，1.0 默认，2.0 为两倍；时长不变。 */
    public float rumbleStrength = 1.0F;

    /** 界面导航死区与按键重复间隔。 */
    public float uiDeadzone = 0.4F;
    public int uiInitialRepeatDelayMs = 380;
    public int uiRepeatDelayMs = 110;

    /** 只保存已绑定的动作；缺少条目表示未绑定。 */
    private final EnumMap<GamepadAction, ButtonBinding> bindings = new EnumMap<>(GamepadAction.class);

    /** 手柄来源 token -> Minecraft 键盘键名称。 */
    private final Map<String, String> keyboardMappings = new LinkedHashMap<>();

    private Path path;

    private GamepadConfig() {
    }

    public static Path defaultPath(Path configDir) {
        return configDir.resolve("mcgamepad.json");
    }

    /** 未绑定时返回 null。 */
    public ButtonBinding getBinding(GamepadAction action) {
        return bindings.get(action);
    }

    public Map<GamepadAction, ButtonBinding> bindingsView() {
        return Map.copyOf(bindings);
    }

    /** binding 为 null 时清除该动作的绑定。 */
    public void setBinding(GamepadAction action, ButtonBinding binding) {
        if (action == null) {
            return;
        }
        if (binding == null) {
            bindings.remove(action);
            if (action == GamepadAction.AIM_ASSIST) {
                aimAssistEnabled = false;
            }
        } else {
            bindings.put(action, binding);
        }
    }

    public Map<String, String> keyboardMappingsView() {
        return Map.copyOf(keyboardMappings);
    }

    public String getKeyboardMapping(String sourceToken) {
        return keyboardMappings.get(sourceToken);
    }

    /**
     * 将某个手柄按键映射到键盘键；sourceToken 必须是合法的按键 token，
     * keyName 必须是 Minecraft 的键盘键名称（InputConstants 格式）。
     */
    public void setKeyboardMapping(String sourceToken, String keyName) {
        ButtonBinding source = parseSourceOrNull(sourceToken);
        if (source == null) {
            LOGGER.warn("Invalid keyboard mapping source: {}", sourceToken);
            return;
        }
        if (keyName == null || keyName.isBlank()) {
            keyboardMappings.remove(source.token());
            return;
        }
        if (!isValidKeyboardKeyName(keyName)) {
            LOGGER.warn("Invalid keyboard key name: {}", keyName);
            return;
        }
        keyboardMappings.put(source.token(), keyName);
    }

    public void clearKeyboardMapping(String sourceToken) {
        ButtonBinding source = parseSourceOrNull(sourceToken);
        if (source != null) {
            keyboardMappings.remove(source.token());
        }
    }

    public void clearKeyboardMappings() {
        keyboardMappings.clear();
    }

    /**
     * 恢复默认参数、默认动作绑定并清空键盘映射（保留驱动选择，避免设置界面把用户手动选的驱动重置）。
     */
    public void resetDefaults() {
        deadzone = 0.18F;
        lookSensitivity = 720.0F;
        invertLookY = false;
        aimAssistEnabled = false;
        aimAssistStrength = 1.0F;
        aimAssistHostile = true;
        aimAssistPlayers = true;
        aimAssistNeutral = true;
        showHints = true;
        rumbleStrength = 1.0F;
        uiDeadzone = 0.4F;
        uiInitialRepeatDelayMs = 380;
        uiRepeatDelayMs = 110;
        resetBindings();
        keyboardMappings.clear();
    }

    private static ButtonBinding parseSourceOrNull(String token) {
        if (token == null) {
            return null;
        }
        try {
            return ButtonBinding.parseOrNull(token);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static boolean isValidKeyboardKeyName(String keyName) {
        if (keyName == null || keyName.isBlank()) {
            return false;
        }
        try {
            InputConstants.Key key = InputConstants.getKey(keyName);
            return key != null
                    && key.getType() == InputConstants.Type.KEYSYM
                    && key != InputConstants.UNKNOWN
                    && key.getValue() != InputConstants.UNKNOWN.getValue();
        } catch (RuntimeException e) {
            return false;
        }
    }

    public static GamepadConfig load(Path file) {
        GamepadConfig config = new GamepadConfig();
        config.resetBindings();

        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file)) {
                JsonElement parsed = JsonParser.parseReader(reader);
                if (parsed.isJsonObject()) {
                    JsonObject root = parsed.getAsJsonObject();
                    config.driver = stringOr(root, "driver", config.driver);
                    config.deadzone = floatOr(root, "deadzone", config.deadzone);
                    config.lookSensitivity = floatOr(root, "lookSensitivity", config.lookSensitivity);
                    config.invertLookY = boolOr(root, "invertLookY", config.invertLookY);
                    config.aimAssistEnabled = boolOr(root, "aimAssistEnabled", config.aimAssistEnabled);
                    config.aimAssistStrength = floatOr(root, "aimAssistStrength", config.aimAssistStrength);
                    config.aimAssistHostile = boolOr(root, "aimAssistHostile", config.aimAssistHostile);
                    config.aimAssistPlayers = boolOr(root, "aimAssistPlayers", config.aimAssistPlayers);
                    config.aimAssistNeutral = boolOr(root, "aimAssistNeutral", config.aimAssistNeutral);
                    config.showHints = boolOr(root, "showHints", config.showHints);
                    config.rumbleStrength = floatOr(root, "rumbleStrength", config.rumbleStrength);
                    config.uiDeadzone = floatOr(root, "uiDeadzone", config.uiDeadzone);
                    config.uiInitialRepeatDelayMs = intOr(root, "uiInitialRepeatDelayMs", config.uiInitialRepeatDelayMs);
                    config.uiRepeatDelayMs = intOr(root, "uiRepeatDelayMs", config.uiRepeatDelayMs);

                    JsonElement bindingsElement = root.get("bindings");
                    if (bindingsElement != null && bindingsElement.isJsonObject()) {
                        JsonObject bindingsObject = bindingsElement.getAsJsonObject();
                        for (GamepadAction action : GamepadAction.values()) {
                            String key = action.name().toLowerCase(Locale.ROOT);
                            if (!bindingsObject.has(key)) {
                                continue;
                            }
                            JsonElement token = bindingsObject.get(key);
                            if (token == null || token.isJsonNull()) {
                                config.bindings.remove(action);
                                continue;
                            }
                            if (!token.isJsonPrimitive()) {
                                LOGGER.warn("Invalid binding for {}: {}; using default {}", key, token, action.defaultToken());
                                continue;
                            }
                            try {
                                ButtonBinding binding = ButtonBinding.parseOrNull(token.getAsString());
                                if (binding == null) {
                                    config.bindings.remove(action);
                                } else {
                                    config.bindings.put(action, binding);
                                }
                            } catch (IllegalArgumentException e) {
                                LOGGER.warn("Invalid binding for {}: {}; using default {}", key, token, action.defaultToken());
                            }
                        }
                    }

                    JsonElement mappingsElement = root.get("keyboardMappings");
                    if (mappingsElement != null && mappingsElement.isJsonObject()) {
                        JsonObject mappingsObject = mappingsElement.getAsJsonObject();
                        for (Map.Entry<String, JsonElement> entry : mappingsObject.entrySet()) {
                            String sourceToken = entry.getKey();
                            JsonElement value = entry.getValue();
                            ButtonBinding source = parseSourceOrNull(sourceToken);
                            if (source == null) {
                                LOGGER.warn("Invalid keyboard mapping source: {}", sourceToken);
                                continue;
                            }
                            if (value == null || value.isJsonNull()) {
                                continue;
                            }
                            if (!value.isJsonPrimitive()) {
                                LOGGER.warn("Invalid keyboard mapping for {}: {}", sourceToken, value);
                                continue;
                            }
                            String keyName = value.getAsString();
                            if (keyName.isBlank()) {
                                continue;
                            }
                            if (!isValidKeyboardKeyName(keyName)) {
                                LOGGER.warn("Invalid keyboard mapping key for {}: {}", sourceToken, keyName);
                                continue;
                            }
                            config.keyboardMappings.put(source.token(), keyName);
                        }
                    }
                }
            } catch (Exception e) {
                LOGGER.warn("Failed to load {}, falling back to defaults: {}", file, e.toString());
                config.resetBindings();
                config.keyboardMappings.clear();
            }
        }

        config.sanitize();
        config.save(file);
        return config;
    }

    public void save(Path file) {
        this.path = file;
        try {
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
            JsonObject root = new JsonObject();
            root.addProperty("driver", driver);
            root.addProperty("deadzone", deadzone);
            root.addProperty("lookSensitivity", lookSensitivity);
            root.addProperty("invertLookY", invertLookY);
            root.addProperty("aimAssistEnabled", aimAssistEnabled);
            root.addProperty("aimAssistStrength", aimAssistStrength);
            root.addProperty("aimAssistHostile", aimAssistHostile);
            root.addProperty("aimAssistPlayers", aimAssistPlayers);
            root.addProperty("aimAssistNeutral", aimAssistNeutral);
            root.addProperty("showHints", showHints);
            root.addProperty("rumbleStrength", rumbleStrength);
            root.addProperty("uiDeadzone", uiDeadzone);
            root.addProperty("uiInitialRepeatDelayMs", uiInitialRepeatDelayMs);
            root.addProperty("uiRepeatDelayMs", uiRepeatDelayMs);

            JsonObject bindingsObject = new JsonObject();
            for (GamepadAction action : GamepadAction.values()) {
                String key = action.name().toLowerCase(Locale.ROOT);
                ButtonBinding binding = bindings.get(action);
                bindingsObject.addProperty(key, binding == null ? "" : binding.token());
            }
            root.add("bindings", bindingsObject);

            JsonObject mappingsObject = new JsonObject();
            for (Map.Entry<String, String> entry : keyboardMappings.entrySet()) {
                mappingsObject.addProperty(entry.getKey(), entry.getValue());
            }
            root.add("keyboardMappings", mappingsObject);

            Gson gson = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
            try (Writer writer = Files.newBufferedWriter(file)) {
                gson.toJson(root, writer);
            }
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Failed to save {}: {}", file, e.toString());
        }
    }

    public void save() {
        if (path == null) {
            LOGGER.warn("Config path is not initialized; changes are kept in memory only");
            return;
        }
        save(path);
    }

    /** 辅助瞄准是否至少启用了一个目标类别。 */
    public boolean anyAimAssistEnabled() {
        return aimAssistHostile || aimAssistPlayers || aimAssistNeutral;
    }

    private void resetBindings() {
        bindings.clear();
        for (GamepadAction action : GamepadAction.values()) {
            bindings.put(action, ButtonBinding.parse(action.defaultToken()));
        }
    }

    private void sanitize() {
        String normalized = driver == null ? "auto" : driver.trim().toLowerCase(Locale.ROOT);
        if (!normalized.equals("auto") && !normalized.equals("sdl3") && !normalized.equals("glfw")) {
            LOGGER.warn("Unknown driver '{}', using auto", driver);
            normalized = "auto";
        }
        driver = normalized;
        deadzone = clamp(deadzone, 0.05F, 0.8F, 0.18F);
        uiDeadzone = clamp(uiDeadzone, 0.05F, 0.95F, 0.4F);
        lookSensitivity = clamp(lookSensitivity, 10.0F, 1440.0F, 720.0F);
        rumbleStrength = clamp(rumbleStrength, 0.0F, 2.0F, 1.0F);
        aimAssistStrength = clamp(aimAssistStrength, 0.0F, 3.0F, 1.0F);
        uiInitialRepeatDelayMs = Math.max(80, Math.min(2000, uiInitialRepeatDelayMs));
        uiRepeatDelayMs = Math.max(30, Math.min(1000, uiRepeatDelayMs));
        if (uiRepeatDelayMs > uiInitialRepeatDelayMs) {
            uiRepeatDelayMs = uiInitialRepeatDelayMs;
        }
        if (bindings.get(GamepadAction.AIM_ASSIST) == null) {
            aimAssistEnabled = false;
        }
    }

    private static float clamp(float value, float min, float max, float fallback) {
        if (!Float.isFinite(value)) {
            return fallback;
        }
        return Math.max(min, Math.min(max, value));
    }

    private static String stringOr(JsonObject object, String key, String fallback) {
        JsonElement element = object.get(key);
        return element != null && element.isJsonPrimitive() ? element.getAsString() : fallback;
    }

    private static float floatOr(JsonObject object, String key, float fallback) {
        JsonElement element = object.get(key);
        return element != null && element.isJsonPrimitive() ? element.getAsFloat() : fallback;
    }

    private static boolean boolOr(JsonObject object, String key, boolean fallback) {
        JsonElement element = object.get(key);
        return element != null && element.isJsonPrimitive() ? element.getAsBoolean() : fallback;
    }

    private static int intOr(JsonObject object, String key, int fallback) {
        JsonElement element = object.get(key);
        int value = element != null && element.isJsonPrimitive() ? element.getAsInt() : fallback;
        return value;
    }
}
