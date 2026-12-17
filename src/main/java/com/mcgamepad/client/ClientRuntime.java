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
    private static InputMode mode = InputMode.KEYBOARD_MOUSE;
    private static InputState processedState = InputState.empty();
    private static long lastTurnNanos;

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

        if (mode == InputMode.GAMEPAD) {
            if (mc.screen != null) {
                gameplay.onScreenOpen(mc);
                navigator.tick(mc, current, processedState);
            } else {
                navigator.reset();
                if (mc.player != null && mc.level != null) {
                    gameplay.tick(mc, current, processedState);
                }
            }
        } else {
            gameplay.onModeChanged(mc, false);
        }

        processedState = current;
    }

    public static void onKeyboardActivity() {
        if (!initialized) {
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
        if (mode != InputMode.GAMEPAD || deltaSeconds <= 0.0F) {
            return;
        }
        if (mc.player == null || mc.screen != null || !mc.mouseHandler.isMouseGrabbed()) {
            return;
        }

        float rx = state.axis(Axis.RIGHT_X);
        float ry = state.axis(Axis.RIGHT_Y);
        float scale = StickMath.deadzoneScale(rx, ry, config.deadzone);
        if (scale <= 0.0F) {
            return;
        }

        float yawDelta = rx * scale * config.lookSensitivity * deltaSeconds;
        float pitchDelta = ry * scale * config.lookSensitivity * deltaSeconds;
        if (config.invertLookY) {
            pitchDelta = -pitchDelta;
        }
        if (Math.abs(yawDelta) > 1.0E-5F || Math.abs(pitchDelta) > 1.0E-5F) {
            mc.player.turn(yawDelta, pitchDelta);
        }
    }

    /**
     * 每 tick 由 KeyboardInput.tick() 的 Mixin 调用，用摇杆数值覆盖原版键盘移动输入。
     * 只有手柄模式下才覆盖；键盘模式下完全保持原版行为。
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
        float x = state.axis(Axis.LEFT_X);
        float y = state.axis(Axis.LEFT_Y);
        float scale = StickMath.deadzoneScale(x, y, config.deadzone);
        float forward = -y * scale;
        float left = -x * scale;
        if (slow) {
            forward *= movementMultiplier;
            left *= movementMultiplier;
        }
        input.forwardImpulse = StickMath.clamp(forward, -1.0F, 1.0F);
        input.leftImpulse = StickMath.clamp(left, -1.0F, 1.0F);
        input.up = -y > config.deadzone;
        input.down = y > config.deadzone;
        input.left = -x > config.deadzone;
        input.right = x > config.deadzone;
        input.jumping = state.isActive(config.getBinding(GamepadAction.JUMP), config.deadzone);
        input.shiftKeyDown = state.isActive(config.getBinding(GamepadAction.SNEAK), config.deadzone);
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
        if (isReady() && service != null) {
            service.rumble(low, high, durationMs);
        }
    }
}
