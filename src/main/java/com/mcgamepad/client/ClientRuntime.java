package com.mcgamepad.client;

import com.mcgamepad.api.Axis;
import com.mcgamepad.api.InputState;
import com.mcgamepad.config.GamepadAction;
import com.mcgamepad.config.GamepadConfig;
import com.mcgamepad.input.GamepadService;
import com.mcgamepad.input.InputMode;
import com.mcgamepad.input.StickMath;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 客户端运行时：托管配置、驱动服务、输入模式切换和每帧/每 tick 的输入分发。
 * 所有入口都在客户端主线程调用。
 */
public final class ClientRuntime {
    private static final Logger LOGGER = LoggerFactory.getLogger("mcgamepad");

    private static boolean initialized;
    private static boolean failed;
    private static GamepadConfig config;
    private static GamepadService service;
    private static GameplayController gameplay;
    private static ScreenNavigator navigator;
    private static KeyboardMappingController keyboardMappings;
    private static EnvironmentRumbleController environmentRumble;
    private static AimAssistController aimAssist;
    private static InputMode mode = InputMode.KEYBOARD_MOUSE;
    private static InputState processedState = InputState.empty();
    private static long lastTurnNanos;
    private static int syntheticKeyboardDepth;

    private ClientRuntime() {
    }

    private static void initialize() {
        if (initialized) {
            return;
        }
        initialized = true;
        try {
            config = GamepadConfig.load(FMLPaths.CONFIGDIR.get().resolve("mcgamepad.json"));
            service = new GamepadService();
            service.init(config);
            gameplay = new GameplayController(config);
            navigator = new ScreenNavigator(config);
            keyboardMappings = new KeyboardMappingController();
            environmentRumble = new EnvironmentRumbleController();
            aimAssist = new AimAssistController(config);
            LOGGER.info("mcgamepad initialized: driver={}, devices={}", service.activeDriver(), service.devices().size());
        } catch (Throwable t) {
            failed = true;
            LOGGER.error("mcgamepad initialization failed", t);
        }
    }

    private static boolean isReady() {
        return initialized && !failed && config != null && service != null;
    }

    public static GamepadConfig config() {
        return config;
    }

    public static InputMode mode() {
        return mode;
    }

    public static ScreenNavigator navigator() {
        return navigator;
    }

    public static GamepadService service() {
        return service;
    }

    public static InputState state() {
        return service == null ? InputState.empty() : service.state();
    }

    private static void pollHardware() {
        if (service != null) {
            service.poll();
        }
    }

    public static void onClientTick() {
        Minecraft mc = Minecraft.getInstance();
        initialize();
        if (!isReady()) {
            return;
        }
        pollHardware();
        InputState current = service.state();

        if (mode != InputMode.GAMEPAD && current.hasActivity(config.deadzone)) {
            setMode(InputMode.GAMEPAD, mc);
        }

        environmentRumble.tick(mc);

        if (mode == InputMode.GAMEPAD) {
            if (mc.screen != null) {
                gameplay.onScreenOpen(mc);
                keyboardMappings.releaseAll(mc);
                navigator.tick(mc, current, processedState);
            } else {
                navigator.reset();
                if (mc.player != null && mc.level != null) {
                    if (aimAssist != null) {
                        aimAssist.tick(mc, current, processedState);
                    }
                    gameplay.tick(mc, current, processedState);
                    if (mc.screen == null) {
                        keyboardMappings.tick(mc, config, current);
                    } else {
                        keyboardMappings.releaseAll(mc);
                    }
                } else {
                    keyboardMappings.releaseAll(mc);
                }
            }
        } else {
            gameplay.onModeChanged(mc, false);
            keyboardMappings.releaseAll(mc);
        }

        processedState = current;
    }

    public static void onKeyboardActivity() {
        if (!initialized || syntheticKeyboardDepth > 0) {
            return;
        }
        if (mode != InputMode.KEYBOARD_MOUSE) {
            setMode(InputMode.KEYBOARD_MOUSE, Minecraft.getInstance());
        }
    }

    public static void onMouseActivity(Minecraft mc) {
        if (!initialized) {
            return;
        }
        if (mode != InputMode.KEYBOARD_MOUSE) {
            setMode(InputMode.KEYBOARD_MOUSE, mc);
        }
    }

    private static void setMode(InputMode newMode, Minecraft mc) {
        if (mode == newMode) {
            return;
        }
        mode = newMode;
        boolean gamepadMode = newMode == InputMode.GAMEPAD;
        if (gameplay != null) {
            gameplay.onModeChanged(mc, gamepadMode);
        }
        if (navigator != null) {
            navigator.onModeChanged(gamepadMode);
        }
        if (mc != null && mc.gui != null) {
            String key = gamepadMode ? "mcgamepad.mode.gamepad" : "mcgamepad.mode.keyboard";
            mc.gui.setOverlayMessage(Component.translatable(key), false);
        }
    }

    /**
     * 每帧由 MouseHandler.turnPlayer() 的 Mixin 调用：以帧率轮询手柄并应用右摇杆视角。
     */
    public static void onTurnPlayer(Minecraft mc) {
        initialize();
        if (!isReady()) {
            return;
        }
        long now = System.nanoTime();
        float deltaSeconds = lastTurnNanos == 0L
                ? 0.0F
                : Math.min(0.1F, (now - lastTurnNanos) / 1_000_000_000.0F);
        lastTurnNanos = now;

        pollHardware();
        InputState state = service.state();
        if (mode != InputMode.GAMEPAD && state.hasActivity(config.deadzone)) {
            setMode(InputMode.GAMEPAD, mc);
        }
        if (mode != InputMode.GAMEPAD) {
            return;
        }
        if (mc.player == null || mc.screen != null || !mc.mouseHandler.isMouseGrabbed()) {
            return;
        }
        if (deltaSeconds <= 0.0F) {
            return;
        }

        float rx = state.axis(Axis.RIGHT_X);
        float ry = state.axis(Axis.RIGHT_Y);
        float scale = StickMath.deadzoneScale(rx, ry, config.deadzone);
        if (scale <= 0.0F) {
            return;
        }

        // 辅助瞄准只对玩家原始右摇杆输入做乘法修正（接近目标时减速），
        // 不改变输入方向，也不会在没有右摇杆输入时产生任何视角移动。
        float assistMultiplier = aimAssist != null ? aimAssist.lookInputMultiplier(mc) : 1.0F;
        float yawDelta = rx * scale * assistMultiplier * config.lookSensitivity * deltaSeconds;
        float pitchDelta = ry * scale * assistMultiplier * config.lookSensitivity * deltaSeconds;
        if (config.invertLookY) {
            pitchDelta = -pitchDelta;
        }
        if (Math.abs(yawDelta) > 1.0E-5F || Math.abs(pitchDelta) > 1.0E-5F) {
            mc.player.turn(yawDelta, pitchDelta);
        }
    }

    /**
     * 每 tick 由 KeyboardInput.tick() 的 Mixin 调用，把手柄摇杆输入与原版键盘移动输入合并。
     * 只有手柄模式下才合并；键盘模式下完全保持原版行为。
     */
    public static void applyMovement(Input input, boolean slow, float movementMultiplier) {
        if (!isReady() || mode != InputMode.GAMEPAD) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        if (mc.screen != null) {
            input.forwardImpulse = 0.0F;
            input.leftImpulse = 0.0F;
            input.jumping = false;
            input.shiftKeyDown = false;
            input.up = false;
            input.down = false;
            input.left = false;
            input.right = false;
            return;
        }

        InputState state = service.state();
        float keyboardForward = input.forwardImpulse;
        float keyboardLeft = input.leftImpulse;
        boolean keyboardJump = input.jumping;
        boolean keyboardShift = input.shiftKeyDown;
        boolean keyboardUp = input.up;
        boolean keyboardDown = input.down;
        boolean keyboardLeftDown = input.left;
        boolean keyboardRight = input.right;

        float x = state.axis(Axis.LEFT_X);
        float y = state.axis(Axis.LEFT_Y);
        float scale = StickMath.deadzoneScale(x, y, config.deadzone);
        float forward = -y * scale;
        float left = -x * scale;
        if (slow) {
            forward *= movementMultiplier;
            left *= movementMultiplier;
        }
        input.forwardImpulse = StickMath.clamp(keyboardForward + forward, -1.0F, 1.0F);
        input.leftImpulse = StickMath.clamp(keyboardLeft + left, -1.0F, 1.0F);
        input.up = keyboardUp || -y > config.deadzone;
        input.down = keyboardDown || y > config.deadzone;
        input.left = keyboardLeftDown || -x > config.deadzone;
        input.right = keyboardRight || x > config.deadzone;
        input.jumping = keyboardJump || state.isActive(config.getBinding(GamepadAction.JUMP), config.deadzone);
        input.shiftKeyDown = keyboardShift || state.isActive(config.getBinding(GamepadAction.SNEAK), config.deadzone);
    }

    /**
     * 由 LocalPlayer.aiStep() 的 Mixin 调用：手柄模式下把原版“按住冲刺键”条件
     * 替换为手柄冲刺开关；其它情况保持原版 KeyMapping 结果。
     */
    public static boolean gamepadSprintActive(KeyMapping keyMapping) {
        if (isReady() && mode == InputMode.GAMEPAD && gameplay != null && gameplay.isSprintToggled()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.options != null && keyMapping == mc.options.keySprint) {
                return true;
            }
        }
        return keyMapping.isDown();
    }

    public static void rumble(Minecraft mc, float low, float high, int durationMs) {
        if (isReady() && service != null && config != null) {
            float strength = config.rumbleStrength;
            if (strength <= 0.0F) {
                service.rumble(0.0F, 0.0F, 0);
                return;
            }
            float scaledLow = Math.max(0.0F, Math.min(1.0F, low * strength));
            float scaledHigh = Math.max(0.0F, Math.min(1.0F, high * strength));
            service.rumble(scaledLow, scaledHigh, durationMs);
        }
    }

    public static void beginSyntheticKeyboard() {
        ++syntheticKeyboardDepth;
    }

    public static void endSyntheticKeyboard() {
        if (syntheticKeyboardDepth > 0) {
            --syntheticKeyboardDepth;
        }
    }

    public static boolean isInjectingKeyboard() {
        return syntheticKeyboardDepth > 0;
    }

    /**
     * 切换屏幕按键提示。状态写入配置，重启后保持。
     */
    public static void toggleHints() {
        if (!isReady()) {
            return;
        }
        config.showHints = !config.showHints;
        config.save();
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui != null) {
            Component message = Component.translatable(config.showHints
                    ? "mcgamepad.hints.on" : "mcgamepad.hints.off");
            mc.gui.setOverlayMessage(message, false);
        }
    }
}
