package com.mcgamepad.driver;

import com.mcgamepad.api.GamepadDevice;
import com.mcgamepad.api.GamepadDriver;
import com.mcgamepad.driver.glfw.GlfwDriver;
import com.mcgamepad.driver.sdl3.Sdl3Driver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * 按优先级启动驱动：默认 SDL3 优先，初始化失败自动回退 GLFW。
 */
public final class GamepadDriverManager implements AutoCloseable {
    private static final Logger LOGGER = LoggerFactory.getLogger("mcgamepad-driver");

    private final List<String> attempts = new ArrayList<>();
    private GamepadDriver active;
    private boolean started;

    public boolean start(String preferred) {
        if (started) {
            return active != null;
        }
        started = true;
        List<GamepadDriver> candidates = new ArrayList<>();
        String pref = preferred == null ? "auto" : preferred.trim().toLowerCase(java.util.Locale.ROOT);
        if (!pref.equals("glfw")) {
            candidates.add(new Sdl3Driver());
            if (!pref.equals("sdl3")) {
                candidates.add(new GlfwDriver());
            }
        } else {
            candidates.add(new GlfwDriver());
        }

        for (GamepadDriver candidate : candidates) {
            String id = candidate.id();
            try {
                if (candidate.start()) {
                    active = candidate;
                    attempts.add(id + ":ok");
                    LOGGER.info("Gamepad driver selected: {} (priority {})", id, candidate.priority());
                    return true;
                }
                attempts.add(id + ":unavailable");
                LOGGER.info("Gamepad driver {} unavailable, trying fallback", id);
                safeStop(candidate);
            } catch (Throwable t) {
                attempts.add(id + ":error(" + t.getClass().getSimpleName() + ")");
                LOGGER.warn("Gamepad driver {} failed: {}", id, t.toString());
                safeStop(candidate);
            }
        }
        LOGGER.warn("No gamepad driver available. Attempts: {}", attempts);
        return false;
    }

    private static void safeStop(GamepadDriver driver) {
        try {
            driver.stop();
        } catch (Throwable ignored) {
        }
    }

    public void poll() {
        if (active != null) {
            active.poll();
        }
    }

    public List<GamepadDevice> devices() {
        return active == null ? List.of() : active.devices();
    }

    public String activeId() {
        return active == null ? "none" : active.id();
    }

    public List<String> attempts() {
        return List.copyOf(attempts);
    }

    @Override
    public void close() {
        if (active != null) {
            safeStop(active);
            active = null;
        }
    }
}
