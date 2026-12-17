package com.mcgamepad.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mcgamepad.api.ButtonBinding;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * 客户端配置 config/mcgamepad.json。通过游戏内设置界面修改会即时生效并自动保存；
 * 手动编辑文件后需要重启客户端。
 */
public final class GamepadConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("mcgamepad-config");

    /** auto / sdl3 / glfw。auto 下 SDL3 优先、失败回退 GLFW。 */
    public String driver = "auto";

    /** 摇杆死区。 */
    public float deadzone = 0.18F;

    /** 视角速度：满偏时每秒转动角度。 */
    public float lookSensitivity = 160.0F;

    public boolean invertLookY = false;

    /** 界面导航死区与按键重复间隔。 */
    public float uiDeadzone = 0.4F;
    public int uiInitialRepeatDelayMs = 380;
    public int uiRepeatDelayMs = 110;

    private final EnumMap<GamepadAction, ButtonBinding> bindings = new EnumMap<>(GamepadAction.class);
    private Path path;

    private GamepadConfig() {
    }

    public static Path defaultPath(Path configDir) {
        return configDir.resolve("mcgamepad.json");
    }

    public ButtonBinding getBinding(GamepadAction action) {
        return bindings.get(action);
    }

    public Map<GamepadAction, ButtonBinding> bindingsView() {
        return Map.copyOf(bindings);
    }

    public void setBinding(GamepadAction action, ButtonBinding binding) {
        if (action != null && binding != null) {
            bindings.put(action, binding);
        }
    }

    /**
     * 恢复默认参数与默认键位（保留驱动选择，避免设置界面把用户手动选的驱动重置）。
     */
    public void resetDefaults() {
        deadzone = 0.18F;
        lookSensitivity = 160.0F;
        invertLookY = false;
        uiDeadzone = 0.4F;
        uiInitialRepeatDelayMs = 380;
        uiRepeatDelayMs = 110;
        resetBindings();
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
                    config.uiDeadzone = floatOr(root, "uiDeadzone", config.uiDeadzone);
                    config.uiInitialRepeatDelayMs = intOr(root, "uiInitialRepeatDelayMs", config.uiInitialRepeatDelayMs);
                    config.uiRepeatDelayMs = intOr(root, "uiRepeatDelayMs", config.uiRepeatDelayMs);

                    JsonElement bindingsElement = root.get("bindings");
                    if (bindingsElement != null && bindingsElement.isJsonObject()) {
                        JsonObject bindingsObject = bindingsElement.getAsJsonObject();
                        for (GamepadAction action : GamepadAction.values()) {
                            String key = action.name().toLowerCase(Locale.ROOT);
                            JsonElement token = bindingsObject.get(key);
                            if (token != null && token.isJsonPrimitive()) {
                                try {
                                    config.bindings.put(action, ButtonBinding.parse(token.getAsString()));
                                } catch (IllegalArgumentException e) {
                                    LOGGER.warn("Invalid binding for {}: {}; using default {}", key, token, action.defaultToken());
                                }
                            }
                        }
                    }
                }
            } catch (Exception e) {
                LOGGER.warn("Failed to load {}, falling back to defaults: {}", file, e.toString());
                config.resetBindings();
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
            root.addProperty("uiDeadzone", uiDeadzone);
            root.addProperty("uiInitialRepeatDelayMs", uiInitialRepeatDelayMs);
            root.addProperty("uiRepeatDelayMs", uiRepeatDelayMs);

            JsonObject bindingsObject = new JsonObject();
            for (Map.Entry<GamepadAction, ButtonBinding> entry : bindings.entrySet()) {
                bindingsObject.addProperty(entry.getKey().name().toLowerCase(Locale.ROOT), entry.getValue().token());
            }
            root.add("bindings", bindingsObject);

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
        lookSensitivity = clamp(lookSensitivity, 10.0F, 720.0F, 160.0F);
        uiInitialRepeatDelayMs = Math.max(80, Math.min(2000, uiInitialRepeatDelayMs));
        uiRepeatDelayMs = Math.max(30, Math.min(1000, uiRepeatDelayMs));
        if (uiRepeatDelayMs > uiInitialRepeatDelayMs) {
            uiRepeatDelayMs = uiInitialRepeatDelayMs;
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
        return element != null && element.isJsonPrimitive() ? element.getAsInt() : fallback;
    }
}
