package com.mcgamepad.client;

import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

/**
 * 客户端入口：只在 Dist.CLIENT 下由 mod 主类调用。
 */
public final class ClientBootstrap {
    private ClientBootstrap() {
    }

    public static void register() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(ClientBootstrap::onRegisterGuiOverlays);
        MinecraftForge.EVENT_BUS.register(new ClientForgeEvents());
    }

    private static void onRegisterGuiOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("gamepad_hints", new GamepadHudOverlay());
    }
}
