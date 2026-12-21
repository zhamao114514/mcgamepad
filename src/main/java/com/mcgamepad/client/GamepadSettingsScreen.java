package com.mcgamepad.client;

import com.mcgamepad.api.Axis;
import com.mcgamepad.api.ButtonBinding;
import com.mcgamepad.api.InputState;
import com.mcgamepad.config.GamepadAction;
import com.mcgamepad.config.GamepadConfig;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;

/**
 * 游戏内手柄设置界面：参数页、动作按键页、手柄映射键盘页。
 * 修改会直接写入 ClientRuntime 正在使用的 GamepadConfig 并立即保存。
 */
public final class GamepadSettingsScreen extends Screen {
    public enum Page {
        PARAMS,
        BINDINGS,
        KEYBOARD,
        AIM
    }

    private static final com.mcgamepad.api.Button[] CAPTURE_ORDER = {
            com.mcgamepad.api.Button.SOUTH,
            com.mcgamepad.api.Button.EAST,
            com.mcgamepad.api.Button.WEST,
            com.mcgamepad.api.Button.NORTH,
            com.mcgamepad.api.Button.LEFT_BUMPER,
            com.mcgamepad.api.Button.RIGHT_BUMPER,
            com.mcgamepad.api.Button.LEFT_STICK,
            com.mcgamepad.api.Button.RIGHT_STICK,
            com.mcgamepad.api.Button.BACK,
            com.mcgamepad.api.Button.GUIDE,
            com.mcgamepad.api.Button.DPAD_UP,
            com.mcgamepad.api.Button.DPAD_DOWN,
            com.mcgamepad.api.Button.DPAD_LEFT,
            com.mcgamepad.api.Button.DPAD_RIGHT
    };

    private static final ButtonBinding[] KEYBOARD_SOURCES = buildKeyboardSources();

    private final Screen parent;
    private Page page;
    private GamepadAction captureAction;
    private String keyboardCaptureSource;
    private final Map<GamepadAction, Button> bindingButtons = new EnumMap<>(GamepadAction.class);
    private final Map<String, Button> keyboardMappingButtons = new HashMap<>();
    private final Map<String, Button> keyboardClearButtons = new HashMap<>();

    public GamepadSettingsScreen(Screen parent) {
        this(parent, Page.PARAMS);
    }

    public GamepadSettingsScreen(Screen parent, Page page) {
        super(Component.translatable("screen.mcgamepad.title"));
        this.parent = parent;
        this.page = page;
    }

    private static ButtonBinding[] buildKeyboardSources() {
        List<ButtonBinding> sources = new ArrayList<>();
        for (com.mcgamepad.api.Button button : com.mcgamepad.api.Button.values()) {
            sources.add(ButtonBinding.of(button));
        }
        sources.add(ButtonBinding.ofAxis(Axis.LEFT_TRIGGER, 0.5F));
        sources.add(ButtonBinding.ofAxis(Axis.RIGHT_TRIGGER, 0.5F));
        return sources.toArray(new ButtonBinding[0]);
    }

    public boolean isCapturing() {
        return captureAction != null || keyboardCaptureSource != null;
    }

    @Override
    protected void init() {
        this.captureAction = null;
        this.keyboardCaptureSource = null;
        this.bindingButtons.clear();
        this.keyboardMappingButtons.clear();
        this.keyboardClearButtons.clear();
        GamepadConfig config = ClientRuntime.config();
        if (config == null) {
            return;
        }
        if (page == Page.PARAMS) {
            initParams(config);
        } else if (page == Page.BINDINGS) {
            initBindings(config);
        } else if (page == Page.KEYBOARD) {
            initKeyboardMappings(config);
        } else {
            initAimAssist(config);
        }
    }

    private void initParams(GamepadConfig config) {
        int center = this.width / 2;
        int sliderWidth = Math.min(230, this.width - 24);
        int x = center - sliderWidth / 2;
        int y = 37;
        int spacing = 21;
        // 参数页现在有 7 行：5 个滑条、反转 Y、导航按钮行。
        // 窗口较矮时压缩行距，尽量避免与底部按钮重叠。
        int footerTop = this.height - 26;
        int maxSpacing = (footerTop - 10 - y - 20) / 6;
        if (maxSpacing < spacing) {
            spacing = Math.max(20, maxSpacing);
        }

        this.addRenderableWidget(new OptionSlider(
                x, y, sliderWidth, 20, 10.0D, 1440.0D, 5.0D, config.lookSensitivity,
                "screen.mcgamepad.setting.look_sensitivity", value -> String.valueOf(Math.round(value)),
                value -> {
                    config.lookSensitivity = (float) value;
                    config.save();
                }));
        y += spacing;

        this.addRenderableWidget(new OptionSlider(
                x, y, sliderWidth, 20, 0.05D, 0.80D, 0.01D, config.deadzone,
                "screen.mcgamepad.setting.deadzone", value -> String.valueOf(Math.round(value * 100.0D)),
                value -> {
                    config.deadzone = (float) value;
                    config.save();
                }));
        y += spacing;

        this.addRenderableWidget(new OptionSlider(
                x, y, sliderWidth, 20, 0.05D, 0.95D, 0.05D, config.uiDeadzone,
                "screen.mcgamepad.setting.ui_deadzone", value -> String.valueOf(Math.round(value * 100.0D)),
                value -> {
                    config.uiDeadzone = (float) value;
                    config.save();
                }));
        y += spacing;

        this.addRenderableWidget(new OptionSlider(
                x, y, sliderWidth, 20, 30.0D, 1000.0D, 5.0D, config.uiRepeatDelayMs,
                "screen.mcgamepad.setting.ui_repeat", value -> String.valueOf(Math.round(value)),
                value -> {
                    config.uiRepeatDelayMs = (int) Math.round(value);
                    config.save();
                }));
        y += spacing;

        this.addRenderableWidget(new OptionSlider(
                x, y, sliderWidth, 20, 0.0D, 2.0D, 0.05D, config.rumbleStrength,
                "screen.mcgamepad.setting.rumble_strength", value -> String.valueOf(Math.round(value * 100.0D)),
                value -> {
                    config.rumbleStrength = (float) value;
                    config.save();
                }));
        y += spacing;

        int toggleWidth = Math.min(180, this.width - 24);
        this.addRenderableWidget(Button.builder(invertMessage(config), button -> {
                    config.invertLookY = !config.invertLookY;
                    button.setMessage(invertMessage(config));
                    config.save();
                })
                .bounds(center - toggleWidth / 2, y, toggleWidth, 20)
                .build());
        y += spacing;

        int navCount = 4;
        int navGap = 4;
        int navWidth = Math.min(100, Math.max(46, (this.width - 24 - navGap * (navCount - 1)) / navCount));
        int navTotal = navWidth * navCount + navGap * (navCount - 1);
        int navX = center - navTotal / 2;
        this.addRenderableWidget(Button.builder(
                        Component.translatable("screen.mcgamepad.button.bindings"),
                        button -> this.switchPage(Page.BINDINGS))
                .bounds(navX, y, navWidth, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                        Component.translatable("screen.mcgamepad.button.keyboard_mappings"),
                        button -> this.switchPage(Page.KEYBOARD))
                .bounds(navX + navWidth + navGap, y, navWidth, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                        Component.translatable("screen.mcgamepad.button.aim_assist"),
                        button -> this.switchPage(Page.AIM))
                .bounds(navX + (navWidth + navGap) * 2, y, navWidth, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                        Component.translatable("screen.mcgamepad.button.test_rumble"),
                        button -> ClientRuntime.rumble(Minecraft.getInstance(), 0.6F, 0.4F, 400))
                .bounds(navX + (navWidth + navGap) * 3, y, navWidth, 20)
                .build());

        this.addFooter(
                "screen.mcgamepad.button.reset", this::resetDefaults,
                "screen.mcgamepad.button.done", this::onClose);
    }

    private void initBindings(GamepadConfig config) {
        int center = this.width / 2;
        int colWidth = Math.max(80, Math.min(150, (this.width - 14) / 2));
        int gap = 6;
        int total = colWidth * 2 + gap;
        int leftX = center - total / 2;
        int top = 42;
        int clearWidth = Math.min(42, Math.max(34, colWidth / 3));
        int actionWidth = colWidth - clearWidth - 3;
        int rowsPerColumn = (GamepadAction.values().length + 1) / 2;

        GamepadAction[] actions = GamepadAction.values();
        for (int i = 0; i < actions.length; i++) {
            GamepadAction action = actions[i];
            int column = i / rowsPerColumn;
            int row = i % rowsPerColumn;
            int bx = leftX + column * (colWidth + gap);
            int by = top + row * 22;
            Button button = Button.builder(bindingMessage(action, config), pressed -> this.beginCapture(action))
                    .bounds(bx, by, actionWidth, 20)
                    .build();
            this.bindingButtons.put(action, button);
            this.addRenderableWidget(button);
            this.addRenderableWidget(Button.builder(
                            Component.translatable("screen.mcgamepad.button.clear"),
                            pressed -> this.clearBinding(action))
                    .bounds(bx + actionWidth + 3, by, clearWidth, 20)
                    .build());
        }

        this.addFooter(
                "screen.mcgamepad.button.back", () -> this.switchPage(Page.PARAMS),
                "screen.mcgamepad.button.done", this::onClose);
    }

    private void initKeyboardMappings(GamepadConfig config) {
        int center = this.width / 2;
        int colWidth = Math.max(80, Math.min(150, (this.width - 14) / 2));
        int gap = 4;
        int total = colWidth * 2 + gap;
        int leftX = center - total / 2;
        int top = 38;
        int footerY = this.height - 26;
        int spacing = 19;
        if (this.height < 244) {
            spacing = Math.max(16, (footerY - top - 18) / 8);
        }
        int rowsPerColumn = (KEYBOARD_SOURCES.length + 1) / 2;
        int clearWidth = Math.min(42, Math.max(34, colWidth / 3));
        int mappingWidth = colWidth - clearWidth - 3;

        for (int i = 0; i < KEYBOARD_SOURCES.length; i++) {
            ButtonBinding source = KEYBOARD_SOURCES[i];
            String token = source.token();
            int column = i / rowsPerColumn;
            int row = i % rowsPerColumn;
            int bx = leftX + column * (colWidth + gap);
            int by = top + row * spacing;

            Button mapButton = Button.builder(keyboardMappingMessage(token, config),
                            pressed -> this.beginKeyboardCapture(token))
                    .bounds(bx, by, mappingWidth, 18)
                    .build();
            this.keyboardMappingButtons.put(token, mapButton);
            this.addRenderableWidget(mapButton);

            Button clearButton = Button.builder(
                            Component.translatable("screen.mcgamepad.button.clear"),
                            pressed -> this.clearKeyboardMapping(token))
                    .bounds(bx + mappingWidth + 3, by, clearWidth, 18)
                    .build();
            clearButton.active = config.getKeyboardMapping(token) != null;
            this.keyboardClearButtons.put(token, clearButton);
            this.addRenderableWidget(clearButton);
        }

        this.addFooter(
                "screen.mcgamepad.button.back", () -> this.switchPage(Page.PARAMS),
                "screen.mcgamepad.button.done", this::onClose);
    }

    private void initAimAssist(GamepadConfig config) {
        int center = this.width / 2;
        int controlWidth = Math.min(230, this.width - 24);
        int x = center - controlWidth / 2;
        int y = 48;

        this.addRenderableWidget(new OptionSlider(
                x, y, controlWidth, 20, 0.0D, 3.0D, 0.05D, config.aimAssistStrength,
                "screen.mcgamepad.setting.aim_strength", value -> String.valueOf(Math.round(value * 100.0D)),
                value -> {
                    config.aimAssistStrength = (float) value;
                    config.save();
                }));
        y += 28;

        this.addRenderableWidget(Button.builder(
                        aimMessage("screen.mcgamepad.setting.aim_hostile", config.aimAssistHostile),
                        button -> {
                            config.aimAssistHostile = !config.aimAssistHostile;
                            button.setMessage(aimMessage("screen.mcgamepad.setting.aim_hostile", config.aimAssistHostile));
                            config.save();
                        })
                .bounds(x, y, controlWidth, 20)
                .build());
        y += 24;
        this.addRenderableWidget(Button.builder(
                        aimMessage("screen.mcgamepad.setting.aim_players", config.aimAssistPlayers),
                        button -> {
                            config.aimAssistPlayers = !config.aimAssistPlayers;
                            button.setMessage(aimMessage("screen.mcgamepad.setting.aim_players", config.aimAssistPlayers));
                            config.save();
                        })
                .bounds(x, y, controlWidth, 20)
                .build());
        y += 24;
        this.addRenderableWidget(Button.builder(
                        aimMessage("screen.mcgamepad.setting.aim_neutral", config.aimAssistNeutral),
                        button -> {
                            config.aimAssistNeutral = !config.aimAssistNeutral;
                            button.setMessage(aimMessage("screen.mcgamepad.setting.aim_neutral", config.aimAssistNeutral));
                            config.save();
                        })
                .bounds(x, y, controlWidth, 20)
                .build());

        this.addFooter(
                "screen.mcgamepad.button.back", () -> this.switchPage(Page.PARAMS),
                "screen.mcgamepad.button.done", this::onClose);
    }

    private void addFooter(String firstKey, Runnable firstAction, String secondKey, Runnable secondAction) {
        int center = this.width / 2;
        int buttonWidth = Math.min(105, (this.width - 16) / 2);
        int total = buttonWidth * 2 + 4;
        int startX = center - total / 2;
        int y = this.height - 26;
        this.addRenderableWidget(Button.builder(
                        Component.translatable(firstKey),
                        button -> firstAction.run())
                .bounds(startX, y, buttonWidth, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                        Component.translatable(secondKey),
                        button -> secondAction.run())
                .bounds(startX + buttonWidth + 4, y, buttonWidth, 20)
                .build());
    }

    private void switchPage(Page newPage) {
        this.captureAction = null;
        this.keyboardCaptureSource = null;
        if (this.minecraft != null) {
            // 通过 setScreen 替换界面，避免在按钮点击回调中修改当前 children 列表。
            this.minecraft.setScreen(new GamepadSettingsScreen(this.parent, newPage));
        } else {
            this.page = newPage;
            this.rebuildWidgets();
        }
    }

    private void resetDefaults() {
        GamepadConfig config = ClientRuntime.config();
        if (config == null) {
            return;
        }
        config.resetDefaults();
        config.save();
        this.captureAction = null;
        this.keyboardCaptureSource = null;
        if (this.minecraft != null) {
            this.minecraft.setScreen(new GamepadSettingsScreen(this.parent, this.page));
        } else {
            this.rebuildWidgets();
        }
    }

    private void beginCapture(GamepadAction action) {
        this.keyboardCaptureSource = null;
        this.captureAction = action;
        this.refreshBindingLabels();
    }

    private void beginKeyboardCapture(String sourceToken) {
        this.captureAction = null;
        this.keyboardCaptureSource = sourceToken;
        this.refreshBindingLabels();
        this.refreshKeyboardMappingLabels();
    }

    private void cancelCapture() {
        this.captureAction = null;
        this.keyboardCaptureSource = null;
        this.refreshBindingLabels();
        this.refreshKeyboardMappingLabels();
    }

    private void clearBinding(GamepadAction action) {
        GamepadConfig config = ClientRuntime.config();
        if (config == null) {
            return;
        }
        config.setBinding(action, null);
        config.save();
        this.refreshBindingLabels();
    }

    private void clearKeyboardMapping(String sourceToken) {
        GamepadConfig config = ClientRuntime.config();
        if (config == null) {
            return;
        }
        config.clearKeyboardMapping(sourceToken);
        config.save();
        this.refreshKeyboardMappingLabels();
    }

    /**
     * 由 ScreenNavigator 在捕获模式下调用，读取手柄按键/扳机并完成动作绑定或取消键盘捕获。
     */
    public void handleGamepadCapture(InputState current, InputState previous) {
        boolean startPressed = current.button(com.mcgamepad.api.Button.START)
                && !previous.button(com.mcgamepad.api.Button.START);

        if (this.keyboardCaptureSource != null) {
            if (startPressed) {
                this.cancelCapture();
            }
            return;
        }
        if (this.captureAction == null) {
            return;
        }
        if (startPressed) {
            this.cancelCapture();
            return;
        }

        ButtonBinding captured = detectNewBinding(current, previous);
        if (captured == null) {
            return;
        }
        GamepadAction action = this.captureAction;
        assignBinding(action, captured);
        this.captureAction = null;
        this.refreshBindingLabels();
    }

    private static ButtonBinding detectNewBinding(InputState current, InputState previous) {
        for (com.mcgamepad.api.Button button : CAPTURE_ORDER) {
            if (current.button(button) && !previous.button(button)) {
                return ButtonBinding.of(button);
            }
        }
        if (current.axis(Axis.LEFT_TRIGGER) >= 0.5F && previous.axis(Axis.LEFT_TRIGGER) < 0.5F) {
            return ButtonBinding.ofAxis(Axis.LEFT_TRIGGER, 0.5F);
        }
        if (current.axis(Axis.RIGHT_TRIGGER) >= 0.5F && previous.axis(Axis.RIGHT_TRIGGER) < 0.5F) {
            return ButtonBinding.ofAxis(Axis.RIGHT_TRIGGER, 0.5F);
        }
        return null;
    }

    private static void assignBinding(GamepadAction action, ButtonBinding binding) {
        GamepadConfig config = ClientRuntime.config();
        if (config == null) {
            return;
        }
        ButtonBinding old = config.getBinding(action);
        if (old != null && old.token().equals(binding.token())) {
            return;
        }

        GamepadAction conflict = null;
        for (GamepadAction candidate : GamepadAction.values()) {
            if (candidate == action) {
                continue;
            }
            ButtonBinding existing = config.getBinding(candidate);
            if (existing != null && existing.token().equals(binding.token())) {
                conflict = candidate;
                break;
            }
        }

        config.setBinding(action, binding);
        if (conflict != null) {
            // old 可能为 null：此时冲突动作变为未绑定，避免重复。
            config.setBinding(conflict, old);
        }
        config.save();
    }

    private void refreshBindingLabels() {
        GamepadConfig config = ClientRuntime.config();
        if (config == null) {
            return;
        }
        for (Map.Entry<GamepadAction, Button> entry : this.bindingButtons.entrySet()) {
            entry.getValue().setMessage(bindingMessage(entry.getKey(), config));
        }
    }

    private void refreshKeyboardMappingLabels() {
        GamepadConfig config = ClientRuntime.config();
        if (config == null) {
            return;
        }
        for (Map.Entry<String, Button> entry : this.keyboardMappingButtons.entrySet()) {
            entry.getValue().setMessage(keyboardMappingMessage(entry.getKey(), config));
        }
        for (Map.Entry<String, Button> entry : this.keyboardClearButtons.entrySet()) {
            entry.getValue().active = config.getKeyboardMapping(entry.getKey()) != null;
        }
    }

    private Component bindingMessage(GamepadAction action, GamepadConfig config) {
        String actionName = Component.translatable(action.labelKey()).getString();
        if (this.captureAction == action) {
            return Component.translatable("screen.mcgamepad.bindings.waiting", actionName);
        }
        ButtonBinding binding = config.getBinding(action);
        String keyName = binding == null
                ? Component.translatable("screen.mcgamepad.bindings.unbound").getString()
                : Component.translatable("screen.mcgamepad.key." + binding.token()).getString();
        return Component.translatable("screen.mcgamepad.bindings.entry", actionName, keyName);
    }

    private Component keyboardMappingMessage(String sourceToken, GamepadConfig config) {
        String sourceName = Component.translatable("screen.mcgamepad.key." + sourceToken).getString();
        if (sourceToken.equals(this.keyboardCaptureSource)) {
            return Component.translatable("screen.mcgamepad.keyboard.waiting", sourceName);
        }
        String target = config.getKeyboardMapping(sourceToken);
        String targetName = target == null || target.isBlank()
                ? Component.translatable("screen.mcgamepad.bindings.unbound").getString()
                : keyboardKeyDisplay(target);
        return Component.translatable("screen.mcgamepad.keyboard.entry", sourceName, targetName);
    }

    private static String keyboardKeyDisplay(String keyName) {
        try {
            InputConstants.Key key = InputConstants.getKey(keyName);
            return key.getDisplayName().getString();
        } catch (RuntimeException e) {
            return keyName;
        }
    }

    private static boolean isIgnoredKeyboardCaptureKey(int keyCode) {
        return keyCode == GLFW.GLFW_KEY_UNKNOWN
                || keyCode == GLFW.GLFW_KEY_LEFT_SHIFT
                || keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT
                || keyCode == GLFW.GLFW_KEY_LEFT_CONTROL
                || keyCode == GLFW.GLFW_KEY_RIGHT_CONTROL
                || keyCode == GLFW.GLFW_KEY_LEFT_ALT
                || keyCode == GLFW.GLFW_KEY_RIGHT_ALT
                || keyCode == GLFW.GLFW_KEY_LEFT_SUPER
                || keyCode == GLFW.GLFW_KEY_RIGHT_SUPER;
    }

    private static Component invertMessage(GamepadConfig config) {
        return toggleMessage("screen.mcgamepad.setting.invert_y", config.invertLookY);
    }

    private static Component aimMessage(String labelKey, boolean enabled) {
        return toggleMessage(labelKey, enabled);
    }

    private static Component toggleMessage(String labelKey, boolean enabled) {
        String state = Component.translatable(enabled
                ? "screen.mcgamepad.on" : "screen.mcgamepad.off").getString();
        return Component.translatable(labelKey, state);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.keyboardCaptureSource != null) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                this.cancelCapture();
                return true;
            }
            if (isIgnoredKeyboardCaptureKey(keyCode)) {
                return true;
            }
            String keyName = InputConstants.Type.KEYSYM.getOrCreate(keyCode).getName();
            GamepadConfig config = ClientRuntime.config();
            if (config != null && GamepadConfig.isValidKeyboardKeyName(keyName)) {
                config.setKeyboardMapping(this.keyboardCaptureSource, keyName);
                config.save();
                this.keyboardCaptureSource = null;
                this.refreshKeyboardMappingLabels();
            }
            return true;
        }

        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (this.captureAction != null) {
                this.cancelCapture();
                return true;
            }
            if (this.page != Page.PARAMS) {
                this.switchPage(Page.PARAMS);
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 12, 0xFFFFFFFF);

        String hintKey;
        int hintColor;
        if (this.keyboardCaptureSource != null) {
            hintKey = "screen.mcgamepad.capture_keyboard.hint";
            hintColor = 0xFFFFD54F;
        } else if (this.captureAction != null) {
            hintKey = "screen.mcgamepad.capture.hint";
            hintColor = 0xFFFFD54F;
        } else if (this.page == Page.BINDINGS) {
            hintKey = "screen.mcgamepad.bindings.hint";
            hintColor = 0xFFB0B0B0;
        } else if (this.page == Page.KEYBOARD) {
            hintKey = "screen.mcgamepad.keyboard.hint";
            hintColor = 0xFFB0B0B0;
        } else if (this.page == Page.AIM) {
            hintKey = "screen.mcgamepad.aim.hint";
            hintColor = 0xFFB0B0B0;
        } else {
            hintKey = "screen.mcgamepad.settings.hint";
            hintColor = 0xFFB0B0B0;
        }
        graphics.drawCenteredString(this.font, Component.translatable(hintKey), this.width / 2, 26, hintColor);

        if (this.getFocused() instanceof AbstractWidget widget && widget.visible) {
            graphics.renderOutline(widget.getX() - 1, widget.getY() - 1,
                    widget.getWidth() + 2, widget.getHeight() + 2, 0xFFFFD54F);
        }
    }

    @Override
    public void onClose() {
        this.captureAction = null;
        this.keyboardCaptureSource = null;
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }

    private static final class OptionSlider extends AbstractSliderButton {
        private final double min;
        private final double max;
        private final double step;
        private final String labelKey;
        private final DoubleFunction<String> valueFormatter;
        private final DoubleConsumer setter;

        OptionSlider(int x, int y, int width, int height, double min, double max, double step, double current,
                     String labelKey, DoubleFunction<String> valueFormatter, DoubleConsumer setter) {
            super(x, y, width, height, Component.empty(), normalize(current, min, max));
            this.min = min;
            this.max = max;
            this.step = step;
            this.labelKey = labelKey;
            this.valueFormatter = valueFormatter;
            this.setter = setter;
            this.updateMessage();
        }

        @Override
        protected void updateMessage() {
            this.setMessage(Component.translatable(this.labelKey, this.valueFormatter.apply(this.currentValue())));
        }

        @Override
        protected void applyValue() {
            double snapped = this.currentValue();
            this.value = normalize(snapped, this.min, this.max);
            this.setter.accept(snapped);
        }

        private double currentValue() {
            double raw = this.min + this.value * (this.max - this.min);
            raw = Math.max(this.min, Math.min(this.max, raw));
            double snapped = Math.round(raw / this.step) * this.step;
            return Math.max(this.min, Math.min(this.max, snapped));
        }

        private static double normalize(double value, double min, double max) {
            if (max <= min) {
                return 0.0D;
            }
            return Math.max(0.0D, Math.min(1.0D, (value - min) / (max - min)));
        }
    }
}
