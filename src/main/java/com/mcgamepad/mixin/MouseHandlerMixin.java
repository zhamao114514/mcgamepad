package com.mcgamepad.mixin;

import com.mcgamepad.client.ClientRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 1) 在每帧 turnPlayer 前轮询手柄并应用右摇杆视角（独立于鼠标灵敏度）。
 * 2) 真实鼠标移动超过阈值时，把输入模式切回键盘鼠标。
 */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    private double mcgamepad$lastMouseX = Double.NaN;
    private double mcgamepad$lastMouseY = Double.NaN;

    @Inject(method = "turnPlayer", at = @At("HEAD"))
    private void mcgamepad$onTurnPlayer(CallbackInfo ci) {
        ClientRuntime.onTurnPlayer(Minecraft.getInstance());
    }

    @Inject(method = "onMove", at = @At("HEAD"))
    private void mcgamepad$onMouseMove(long handle, double x, double y, CallbackInfo ci) {
        if (Double.isNaN(mcgamepad$lastMouseX)
                || Math.abs(x - mcgamepad$lastMouseX) + Math.abs(y - mcgamepad$lastMouseY) > 2.0D) {
            mcgamepad$lastMouseX = x;
            mcgamepad$lastMouseY = y;
            ClientRuntime.onMouseActivity(Minecraft.getInstance());
        }
    }
}
