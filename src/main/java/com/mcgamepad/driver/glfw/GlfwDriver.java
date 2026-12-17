package com.mcgamepad.driver.glfw;

import com.mcgamepad.api.GamepadDevice;
import com.mcgamepad.api.GamepadDriver;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * GLFW 回退驱动。Minecraft 运行期间 GLFW 已由游戏初始化，这里只轮询手柄状态，
 * 绝不调用 glfwInit / glfwTerminate。
 */
public final class GlfwDriver implements GamepadDriver {
    public static final String ID = "glfw";
    private static final Logger LOGGER = LoggerFactory.getLogger("mcgamepad-glfw");
    private static final int GLFW_JOYSTICK_LAST = 15;

    private final Map<Integer, GlfwDevice> devices = new LinkedHashMap<>();
    private List<GamepadDevice> snapshot = List.of();
    private boolean running;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public int priority() {
        return 10;
    }

    @Override
    public boolean start() {
        running = true;
        poll();
        return true;
    }

    @Override
    public void poll() {
        if (!running) {
            return;
        }
        Set<Integer> seen = new HashSet<>();
        try {
            for (int jid = 0; jid <= GLFW_JOYSTICK_LAST; jid++) {
                if (!GLFW.glfwJoystickPresent(jid) || !GLFW.glfwJoystickIsGamepad(jid)) {
                    continue;
                }
                seen.add(jid);
                if (!devices.containsKey(jid)) {
                    GlfwDevice device = new GlfwDevice(jid, GlfwDevice.nameOf(jid));
                    devices.put(jid, device);
                    LOGGER.info("GLFW gamepad connected: {} (id={})", device.name(), device.id());
                }
            }
        } catch (Throwable t) {
            LOGGER.warn("GLFW gamepad poll failed: {}", t.toString());
            return;
        }

        Iterator<Map.Entry<Integer, GlfwDevice>> iterator = devices.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Integer, GlfwDevice> entry = iterator.next();
            if (!seen.contains(entry.getKey())) {
                LOGGER.info("GLFW gamepad disconnected: {} (id={})", entry.getValue().name(), entry.getKey());
                entry.getValue().close();
                iterator.remove();
            }
        }

        List<GamepadDevice> next = new ArrayList<>(devices.size());
        for (GlfwDevice device : devices.values()) {
            device.poll();
            next.add(device);
        }
        snapshot = List.copyOf(next);
    }

    @Override
    public List<GamepadDevice> devices() {
        return snapshot;
    }

    @Override
    public void stop() {
        for (GlfwDevice device : devices.values()) {
            device.close();
        }
        devices.clear();
        snapshot = List.of();
        running = false;
    }
}
