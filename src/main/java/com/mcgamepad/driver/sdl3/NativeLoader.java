package com.mcgamepad.driver.sdl3;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;

/**
 * 加载 SDL3 JNI 桥（gamepadsdl3）。
 *
 * <p>查找顺序：</p>
 * <ol>
 *   <li>系统属性 {@code mcgamepad.sdl3.bridge} 指定的库路径；</li>
 *   <li>jar 内 {@code assets/mcgamepad/natives/<platform>/<lib>}，解压到配置目录；</li>
 *   <li>系统库名 {@code gamepadsdl3}。</li>
 * </ol>
 *
 * <p>任一步失败都返回 false，由上层回退到 GLFW 驱动。</p>
 */
public final class NativeLoader {
    private static final Logger LOGGER = LoggerFactory.getLogger("mcgamepad-sdl3");
    private static final String RESOURCE_ROOT = "/assets/mcgamepad/natives/";
    private static boolean loaded;
    private static String failureReason = "not attempted";

    private NativeLoader() {
    }

    public static synchronized boolean ensureLoaded(Path cacheRoot) {
        if (loaded) {
            return true;
        }

        String explicit = System.getProperty("mcgamepad.sdl3.bridge");
        if (explicit != null && !explicit.isBlank()) {
            try {
                System.load(Path.of(explicit).toAbsolutePath().toString());
                loaded = true;
                failureReason = "";
                return true;
            } catch (UnsatisfiedLinkError | RuntimeException e) {
                failureReason = "explicit bridge load failed: " + e;
                LOGGER.warn("{}", failureReason);
            }
        }

        String platform = platformDir();
        String fileName = libraryFileName();
        String resource = RESOURCE_ROOT + platform + "/" + fileName;
        try (InputStream in = NativeLoader.class.getResourceAsStream(resource)) {
            if (in != null) {
                Path dir = cacheRoot.resolve(platform);
                Files.createDirectories(dir);
                Path target = dir.resolve(fileName);
                Path temp = dir.resolve(fileName + ".tmp");
                Files.copy(in, temp, StandardCopyOption.REPLACE_EXISTING);
                try {
                    Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException e) {
                    Files.deleteIfExists(temp);
                }
                System.load(target.toAbsolutePath().toString());
                loaded = true;
                failureReason = "";
                return true;
            }
            failureReason = "no bundled bridge for " + platform + " (" + resource + ")";
        } catch (UnsatisfiedLinkError | IOException | RuntimeException e) {
            failureReason = "bundled bridge load failed for " + platform + ": " + e;
            LOGGER.warn("{}", failureReason);
        }

        try {
            System.loadLibrary("gamepadsdl3");
            loaded = true;
            failureReason = "";
            return true;
        } catch (UnsatisfiedLinkError e) {
            if (failureReason == null || failureReason.isBlank() || failureReason.startsWith("not ")) {
                failureReason = "system library gamepadsdl3 not found: " + e.getMessage();
            }
            LOGGER.warn("{}", failureReason);
            return false;
        }
    }

    public static String failureReason() {
        return failureReason;
    }

    private static String platformDir() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String arch = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
        String osName;
        if (os.contains("win")) {
            osName = "windows";
        } else if (os.contains("mac") || os.contains("darwin")) {
            osName = "macos";
        } else {
            osName = "linux";
        }
        String archName;
        if (arch.equals("amd64") || arch.equals("x86_64")) {
            archName = "x86_64";
        } else if (arch.equals("aarch64") || arch.equals("arm64")) {
            archName = "aarch64";
        } else {
            archName = arch.replaceAll("[^a-z0-9_]", "");
        }
        return osName + "-" + archName;
    }

    private static String libraryFileName() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (os.contains("win")) {
            return "gamepadsdl3.dll";
        }
        if (os.contains("mac") || os.contains("darwin")) {
            return "libgamepadsdl3.dylib";
        }
        return "libgamepadsdl3.so";
    }
}
