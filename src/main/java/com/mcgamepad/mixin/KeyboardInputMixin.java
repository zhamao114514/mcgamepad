package com.mcgamepad.mixin;

import com.mcgamepad.client.ClientRuntime;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 在原版 KeyboardInput 完成键盘计算后，于手柄模式下覆盖其移动输出。
 * 这样不需要改动或依赖 KeyMapping 的状态。
 */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin {
    @Inject(method = "tick(ZF)V", at = @At("TAIL"))
    private void mcgamepad$applyGamepadMovement(boolean isMovingSlowly, float movementMultiplier, CallbackInfo ci) {
        ClientRuntime.applyMovement((Input) (Object) this, isMovingSlowly, movementMultiplier);
    }
}
