package com.mcgamepad.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.lwjgl.glfw.GLFW;

/**
 * 客户端入口：只在 Dist.CLIENT 下由 mod 主类调用。
 */
public final class ClientBootstrap {
    private static KeyMapping openSettingsKey;

    private ClientBootstrap() {
    }

    public static void register() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(ClientBootstrap::onRegisterGuiOverlays);
        modBus.addListener(ClientBootstrap::onRegisterKeyMappings);
        MinecraftForge.EVENT_BUS.register(new ClientForgeEvents());
    }

    public static KeyMapping openSettingsKey() {
        return openSettingsKey;
    }

    private static void onRegisterGuiOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("gamepad_hints", new GamepadHudOverlay());
    }

    private static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        openSettingsKey = new KeyMapping(
                "key.mcgamepad.settings",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_F8,
                "key.categories.mcgamepad");
        event.register(openSettingsKey);
    }
}
