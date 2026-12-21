package com.mcgamepad.mixin;

import com.mcgamepad.client.ClientRuntime;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 原版 LocalPlayer.aiStep 中两处使用 options.keySprint.isDown() 判断是否允许冲刺。
 * 手柄模式下将其替换为手柄冲刺开关，其它输入方式仍返回原版结果。
 */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
    @Redirect(method = "aiStep",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;isDown()Z", ordinal = 0))
    private boolean mcgamepad$gamepadSprint0(KeyMapping keyMapping) {
        return ClientRuntime.gamepadSprintActive(keyMapping);
    }

    @Redirect(method = "aiStep",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;isDown()Z", ordinal = 1))
    private boolean mcgamepad$gamepadSprint1(KeyMapping keyMapping) {
        return ClientRuntime.gamepadSprintActive(keyMapping);
    }
}
