package com.mcgamepad.client;

import com.mcgamepad.input.InputMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * 环境事件震动：扣血、高空落地、进入水中、浮出水面。
 * 只在手柄模式下生效，强度统一由 ClientRuntime.rumble 按整体震动倍率缩放。
 */
public final class EnvironmentRumbleController {
    private LocalPlayer lastPlayer;
    private Object lastLevel;
    private float lastHealth;
    private boolean lastOnGround;
    private boolean wasInWater;
    private boolean wasUnderWater;
    private float maxAirFallDistance;
    private boolean initialized;

    public void tick(Minecraft mc) {
        if (mc == null || ClientRuntime.mode() != InputMode.GAMEPAD) {
            reset();
            return;
        }
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            reset();
            return;
        }

        if (!initialized || player != lastPlayer || mc.level != lastLevel) {
            lastPlayer = player;
            lastLevel = mc.level;
            lastHealth = player.getHealth();
            lastOnGround = player.onGround();
            wasInWater = player.isInWater();
            wasUnderWater = player.isUnderWater();
            maxAirFallDistance = 0.0F;
            initialized = true;
            return;
        }

        // 扣血：生命值下降时给一次震动。
        float health = player.getHealth();
        if (health + 0.01F < lastHealth) {
            ClientRuntime.rumble(mc, 0.60F, 0.35F, 150);
        }
        lastHealth = health;

        // 高空落地：记录离地期间的最大下落距离，落地时检查。
        boolean onGround = player.onGround();
        boolean suppressFall = player.isInWater()
                || player.isFallFlying()
                || player.isSpectator()
                || player.getAbilities().flying
                || player.onClimbable();
        if (!onGround) {
            if (suppressFall) {
                maxAirFallDistance = 0.0F;
            } else {
                maxAirFallDistance = Math.max(maxAirFallDistance, player.fallDistance);
            }
        } else {
            if (!lastOnGround && !suppressFall && maxAirFallDistance >= 3.0F) {
                ClientRuntime.rumble(mc, 0.50F, 0.30F, 140);
            }
            maxAirFallDistance = 0.0F;
        }
        lastOnGround = onGround;

        // 进入水中：从不在水中变为在水中。
        boolean inWater = player.isInWater();
        boolean underWater = player.isUnderWater();
        if (!wasInWater && inWater) {
            ClientRuntime.rumble(mc, 0.25F, 0.15F, 90);
        }
        // 浮出水面：头部从水下回到水面之上，且仍在水中。
        if (wasUnderWater && !underWater && inWater) {
            ClientRuntime.rumble(mc, 0.30F, 0.15F, 90);
        }
        wasInWater = inWater;
        wasUnderWater = underWater;
    }

    private void reset() {
        initialized = false;
        lastPlayer = null;
        lastLevel = null;
        lastHealth = 0.0F;
        lastOnGround = false;
        wasInWater = false;
        wasUnderWater = false;
        maxAirFallDistance = 0.0F;
    }
}
