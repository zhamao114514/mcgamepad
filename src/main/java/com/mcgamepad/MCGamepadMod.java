package com.mcgamepad;

import com.mcgamepad.client.ClientBootstrap;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;

/**
 * 纯客户端手柄支持 Mod 入口。服务端不会加载任何客户端驱动与 Minecraft 客户端类。
 */
@Mod(MCGamepadMod.MOD_ID)
public final class MCGamepadMod {
    public static final String MOD_ID = "mcgamepad";

    public MCGamepadMod() {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientBootstrap::register);
    }
}
