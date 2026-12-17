package com.mcgamepad.input;

import com.mcgamepad.api.GamepadDevice;
import com.mcgamepad.api.InputState;
import com.mcgamepad.api.RumbleComponent;
import com.mcgamepad.config.GamepadConfig;
import com.mcgamepad.driver.GamepadDriverManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * 驱动选择、设备轮询与合并状态入口。只负责输入层，不含游戏逻辑。
 */
public final class GamepadService implements AutoCloseable {
    private static final Logger LOGGER = LoggerFactory.getLogger("mcgamepad");

    private final GamepadDriverManager drivers = new GamepadDriverManager();
    private GamepadConfig config;
    private InputState state = InputState.empty();
    private boolean initialized;

    public void init(GamepadConfig config) {
        if (initialized) {
            return;
        }
        this.config = config;
        boolean started = drivers.start(config.driver);
        initialized = true;
        LOGGER.info("Gamepad service initialized: driver={}, attempts={}", drivers.activeId(), drivers.attempts());
        if (!started) {
            LOGGER.warn("No gamepad driver is active; gamepad input disabled");
        }
    }

    public void poll() {
        if (!initialized) {
            return;
        }
        try {
            drivers.poll();
            state = InputState.fromDevices(drivers.devices());
        } catch (Throwable t) {
            LOGGER.warn("Gamepad polling failed: {}", t.toString());
        }
    }

    public InputState state() {
        return state;
    }

    public List<GamepadDevice> devices() {
        return drivers.devices();
    }

    public String activeDriver() {
        return drivers.activeId();
    }

    public boolean isInitialized() {
        return initialized;
    }

    public void rumble(float low, float high, int durationMs) {
        List<GamepadDevice> devices = drivers.devices();
        for (GamepadDevice device : devices) {
            RumbleComponent rumble = device.rumble();
            if (rumble != null && rumble.isSupported()) {
                rumble.rumble(low, high, durationMs);
            }
        }
    }

    @Override
    public void close() {
        drivers.close();
        state = InputState.empty();
        initialized = false;
    }
}
