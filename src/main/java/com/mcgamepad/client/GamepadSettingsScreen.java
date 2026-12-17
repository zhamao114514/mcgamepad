package com.mcgamepad.client;

import com.mcgamepad.api.Axis;
import com.mcgamepad.api.ButtonBinding;
import com.mcgamepad.api.InputState;
import com.mcgamepad.config.GamepadAction;
import com.mcgamepad.config.GamepadConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;

/**
 * 游戏内手柄设置界面：参数页调节灵敏度/死区/反转 Y 等，按键页重绑动作键。
 * 修改会直接写入 ClientRuntime 正在使用的 GamepadConfig 并立即保存。
 */
public final class GamepadSettingsScreen extends Screen {
    public enum Page {
        PARAMS,
        BINDINGS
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

    private final Screen parent;
    private Page page;
    private GamepadAction captureAction;
    private final Map<GamepadAction, Button> bindingButtons = new EnumMap<>(GamepadAction.class);
    private OptionSlider sensitivitySlider;
    private OptionSlider deadzoneSlider;
    private OptionSlider uiDeadzoneSlider;
    private OptionSlider repeatSlider;

    public GamepadSettingsScreen(Screen parent) {
        this(parent, Page.PARAMS);
    }

    public GamepadSettingsScreen(Screen parent, Page page) {
        super(Component.translatable("screen.mcgamepad.title"));
        this.parent = parent;
        this.page = page;
    }

    public boolean isCapturing() {
        return captureAction != null;
    }

    @Override
    protected void init() {
        this.captureAction = null;
        this.bindingButtons.clear();
        GamepadConfig config = ClientRuntime.config();
        if (config == null) {
            return;
        }
        if (page == Page.PARAMS) {
            initParams(config);
        } else {
            initBindings(config);
        }
    }

    private void initParams(GamepadConfig config) {
        int center = this.width / 2;
        int sliderWidth = Math.min(230, this.width - 24);
        int x = center - sliderWidth / 2;
        int y = 42;

        sensitivitySlider = this.addRenderableWidget(new OptionSlider(
                x, y, sliderWidth, 20, 10.0D, 720.0D, 5.0D, config.lookSensitivity,
                "screen.mcgamepad.setting.look_sensitivity", value -> String.valueOf(Math.round(value)),
                value -> {
                    config.lookSensitivity = (float) value;
                    config.save();
                }));
        y += 23;

        deadzoneSlider = this.addRenderableWidget(new OptionSlider(
                x, y, sliderWidth, 20, 0.05D, 0.80D, 0.01D, config.deadzone,
                "screen.mcgamepad.setting.deadzone", value -> String.valueOf(Math.round(value * 100.0D)),
                value -> {
                    config.deadzone = (float) value;
                    config.save();
                }));
        y += 23;

        uiDeadzoneSlider = this.addRenderableWidget(new OptionSlider(
                x, y, sliderWidth, 20, 0.05D, 0.95D, 0.05D, config.uiDeadzone,
                "screen.mcgamepad.setting.ui_deadzone", value -> String.valueOf(Math.round(value * 100.0D)),
                value -> {
                    config.uiDeadzone = (float) value;
                    config.save();
                }));
        y += 23;

        repeatSlider = this.addRenderableWidget(new OptionSlider(
                x, y, sliderWidth, 20, 30.0D, 1000.0D, 5.0D, config.uiRepeatDelayMs,
                "screen.mcgamepad.setting.ui_repeat", value -> String.valueOf(Math.round(value)),
                value -> {
                    config.uiRepeatDelayMs = (int) Math.round(value);
                    config.save();
                }));
        y += 23;

        int toggleWidth = Math.min(180, this.width - 24);
        Button invertButton = Button.builder(invertMessage(config), button -> {
                    config.invertLookY = !config.invertLookY;
                    button.setMessage(invertMessage(config));
                    config.save();
                })
                .bounds(center - toggleWidth / 2, y, toggleWidth, 20)
                .build();
        this.addRenderableWidget(invertButton);

        int footerY = this.height - 26;
        int buttonWidth = Math.min(105, (this.width - 16) / 3);
        int gap = 4;
        int total = buttonWidth * 3 + gap * 2;
        int startX = center - total / 2;

        this.addRenderableWidget(Button.builder(
                        Component.translatable("screen.mcgamepad.button.bindings"),
                        button -> this.switchPage(Page.BINDINGS))
                .bounds(startX, footerY, buttonWidth, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                        Component.translatable("screen.mcgamepad.button.reset"),
                        button -> this.resetDefaults())
                .bounds(startX + buttonWidth + gap, footerY, buttonWidth, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                        Component.translatable("screen.mcgamepad.button.done"),
                        button -> this.onClose())
                .bounds(startX + (buttonWidth + gap) * 2, footerY, buttonWidth, 20)
                .build());
    }

    private void initBindings(GamepadConfig config) {
        int center = this.width / 2;
        int colWidth = Math.max(60, Math.min(150, (this.width - 14) / 2));
        int gap = 6;
        int total = colWidth * 2 + gap;
        int leftX = center - total / 2;
        int top = 42;
        int rowsPerColumn = (GamepadAction.values().length + 1) / 2;

        GamepadAction[] actions = GamepadAction.values();
        for (int i = 0; i < actions.length; i++) {
            GamepadAction action = actions[i];
            int column = i / rowsPerColumn;
            int row = i % rowsPerColumn;
            int bx = leftX + column * (colWidth + gap);
            int by = top + row * 22;
            Button button = Button.builder(bindingMessage(action, config), pressed -> this.beginCapture(action))
                    .bounds(bx, by, colWidth, 20)
                    .build();
            this.bindingButtons.put(action, button);
            this.addRenderableWidget(button);
        }

        int footerY = this.height - 26;
        int buttonWidth = Math.min(105, (this.width - 16) / 2);
        int totalWidth = buttonWidth * 2 + 4;
        int startX = center - totalWidth / 2;
        this.addRenderableWidget(Button.builder(
                        Component.translatable("screen.mcgamepad.button.back"),
                        button -> this.switchPage(Page.PARAMS))
                .bounds(startX, footerY, buttonWidth, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                        Component.translatable("screen.mcgamepad.button.done"),
                        button -> this.onClose())
                .bounds(startX + buttonWidth + 4, footerY, buttonWidth, 20)
                .build());
    }

    private void switchPage(Page newPage) {
        this.captureAction = null;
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
        if (this.minecraft != null) {
            this.minecraft.setScreen(new GamepadSettingsScreen(this.parent, this.page));
        } else {
            this.rebuildWidgets();
        }
    }

    private void beginCapture(GamepadAction action) {
        this.captureAction = action;
        this.refreshBindingLabels();
    }

    private void cancelCapture() {
        this.captureAction = null;
        this.refreshBindingLabels();
    }

    /**
     * 由 ScreenNavigator 在捕获模式下调用，读取手柄按键/扳机并完成绑定。
     */
    public void handleGamepadCapture(InputState current, InputState previous) {
        if (this.captureAction == null) {
            return;
        }
        boolean startPressed = current.button(com.mcgamepad.api.Button.START)
                && !previous.button(com.mcgamepad.api.Button.START);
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
        if (conflict != null && old != null) {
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

    private Component bindingMessage(GamepadAction action, GamepadConfig config) {
        String actionName = Component.translatable(action.labelKey()).getString();
        if (this.captureAction == action) {
            return Component.translatable("screen.mcgamepad.bindings.waiting", actionName);
        }
        ButtonBinding binding = config.getBinding(action);
        String keyName = binding == null
                ? "?"
                : Component.translatable("screen.mcgamepad.key." + binding.token()).getString();
        return Component.translatable("screen.mcgamepad.bindings.entry", actionName, keyName);
    }

    private static Component invertMessage(GamepadConfig config) {
        String state = Component.translatable(config.invertLookY
                ? "screen.mcgamepad.on" : "screen.mcgamepad.off").getString();
        return Component.translatable("screen.mcgamepad.setting.invert_y", state);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (this.captureAction != null) {
                this.cancelCapture();
                return true;
            }
            if (this.page == Page.BINDINGS) {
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
        if (this.captureAction != null) {
            hintKey = "screen.mcgamepad.capture.hint";
            hintColor = 0xFFFFD54F;
        } else if (this.page == Page.BINDINGS) {
            hintKey = "screen.mcgamepad.bindings.hint";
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
