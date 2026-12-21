package com.mcgamepad.driver.sdl3;

import com.mcgamepad.api.GamepadDevice;
import com.mcgamepad.api.GamepadDriver;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * SDL3 主驱动。初始化失败（例如缺少内嵌 JNI 桥或系统没有 SDL3）时返回 false，
 * DriverManager 会降级到 GLFW。
 */
public final class Sdl3Driver implements GamepadDriver {
    public static final String ID = "sdl3";
    private static final Logger LOGGER = LoggerFactory.getLogger("mcgamepad-sdl3");

    private final Map<Long, Sdl3Device> devices = new LinkedHashMap<>();
    private List<GamepadDevice> snapshot = List.of();
    private boolean running;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public int priority() {
        return 100;
    }

    @Override
    public boolean start() {
        if (running) {
            return true;
        }
        Path cache = FMLPaths.CONFIGDIR.get().resolve("mcgamepad").resolve("natives");
        if (!NativeLoader.ensureLoaded(cache)) {
            LOGGER.info("SDL3 bridge unavailable: {}", NativeLoader.failureReason());
            return false;
        }
        try {
            if (!Sdl3Native.nativeInit()) {
                LOGGER.info("SDL3 gamepad subsystem initialization failed: {}", Sdl3Native.nativeGetError());
                return false;
            }
        } catch (Throwable t) {
            LOGGER.info("SDL3 initialization threw: {}", t.toString());
            return false;
        }
        running = true;
        poll();
        return true;
    }

    @Override
    public void poll() {
        if (!running) {
            return;
        }
        int count;
        try {
            count = Sdl3Native.nativeUpdate();
        } catch (Throwable t) {
            LOGGER.warn("SDL3 poll failed: {}", t.toString());
            return;
        }

        Set<Long> seen = new HashSet<>();
        List<PendingDevice> pending = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            long id = Sdl3Native.nativeGetDeviceId(i);
            if (id < 0) {
                continue;
            }
            seen.add(id);
            if (!devices.containsKey(id)) {
                pending.add(new PendingDevice(id, Sdl3Native.nativeGetDeviceName(i)));
            }
        }

        for (PendingDevice pendingDevice : pending) {
            Sdl3Device device = new Sdl3Device(pendingDevice.id(), pendingDevice.name());
            devices.put(pendingDevice.id(), device);
            LOGGER.info("SDL3 gamepad connected: {} (id={}, rumbleSupported={})",
                    device.name(), device.id(), device.rumble().isSupported());
        }

        Iterator<Map.Entry<Long, Sdl3Device>> iterator = devices.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Long, Sdl3Device> entry = iterator.next();
            if (!seen.contains(entry.getKey())) {
                LOGGER.info("SDL3 gamepad disconnected: {} (id={})", entry.getValue().name(), entry.getKey());
                entry.getValue().close();
                iterator.remove();
            }
        }

        List<GamepadDevice> next = new ArrayList<>(devices.size());
        for (Sdl3Device device : devices.values()) {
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
        for (Sdl3Device device : devices.values()) {
            device.close();
        }
        devices.clear();
        snapshot = List.of();
        if (running) {
            running = false;
            try {
                Sdl3Native.nativeShutdown();
            } catch (Throwable t) {
                LOGGER.warn("SDL3 shutdown failed: {}", t.toString());
            }
        }
    }

    private record PendingDevice(long id, String name) {
    }
}
