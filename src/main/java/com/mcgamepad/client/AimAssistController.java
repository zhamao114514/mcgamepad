package com.mcgamepad.client;

import com.mcgamepad.api.InputState;
import com.mcgamepad.api.ButtonBinding;
import com.mcgamepad.config.GamepadAction;
import com.mcgamepad.config.GamepadConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 辅助瞄准：按配置的“辅助瞄准”动作（默认 R3）切换总开关；开启时，在屏幕中心
 * 附近的视角锥内寻找满足类别开关的目标，并根据目标离准星的远近降低右摇杆视角
 * 输入的速度。切换时通过 actionbar 提示开/关状态。
 *
 * <p>本类只返回一个 [0,1] 的乘数，由 {@link ClientRuntime#onTurnPlayer(Minecraft)}
 * 乘以玩家原本的右摇杆输入。它从不计算或叠加朝向目标的旋转，不直接调用
 * {@code LocalPlayer#turn}；右摇杆没有输入时乘数不会产生任何视角变化。
 * 只使用客户端可见实体和射线检测，不修改服务端逻辑、不发送额外数据包。</p>
 */
public final class AimAssistController {
    /** 屏幕中心辅助窗口的半角（度）；窗口边缘处不再影响输入。 */
    private static final double ASSIST_WINDOW_HALF_ANGLE_DEGREES = 15.0D;
    private static final double ASSIST_WINDOW_COS = Math.cos(Math.toRadians(ASSIST_WINDOW_HALF_ANGLE_DEGREES));
    /** 100% 强度时，目标位于准星正中心的输入乘数（0.6 = 降低 40% 视角速度）。 */
    private static final double BASE_CENTER_MULTIPLIER = 0.6D;
    /** 任意强度下最低保留的输入比例，避免 300% 强度时把视角完全锁死。 */
    private static final double MIN_LOOK_INPUT_MULTIPLIER = 0.1D;
    /** 辅助瞄准只考虑以玩家位置为中心、这个半径（格）内的目标。 */
    private static final double MAX_DISTANCE = 10.0D;
    private static final double MAX_DISTANCE_SQR = MAX_DISTANCE * MAX_DISTANCE;

    private final GamepadConfig config;

    public AimAssistController(GamepadConfig config) {
        this.config = config;
    }

    /**
     * 每 tick 由 ClientRuntime.onClientTick 在游戏进行中调用：检测“辅助瞄准”动作的
     * 按下边沿并切换总开关。长按不会重复切换，必须松开后再按才切换一次。
     */
    public void tick(Minecraft mc, InputState current, InputState previous) {
        if (mc.player == null || mc.level == null) {
            return;
        }
        ButtonBinding binding = config.getBinding(GamepadAction.AIM_ASSIST);
        if (binding == null) {
            return;
        }
        boolean down = current.isActive(binding, config.deadzone);
        boolean wasDown = previous.isActive(binding, config.deadzone);
        if (!down || wasDown) {
            return;
        }
        config.aimAssistEnabled = !config.aimAssistEnabled;
        config.save();
        if (mc.gui != null) {
            Component message = Component.translatable(config.aimAssistEnabled
                    ? "mcgamepad.aim_assist.on" : "mcgamepad.aim_assist.off");
            mc.gui.setOverlayMessage(message, false);
        }
    }

    /**
     * 每帧由 ClientRuntime.onTurnPlayer 调用。
     *
     * @return 右摇杆视角输入的乘数，范围 [MIN_LOOK_INPUT_MULTIPLIER, 1]；没有启用/没有目标/强度为 0 时为 1
     */
    public float lookInputMultiplier(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            return 1.0F;
        }
        if (!config.aimAssistEnabled || config.getBinding(GamepadAction.AIM_ASSIST) == null) {
            return 1.0F;
        }
        if (!config.anyAimAssistEnabled()) {
            return 1.0F;
        }
        if (config.aimAssistStrength <= 0.0F) {
            return 1.0F;
        }
        LocalPlayer player = mc.player;
        if (!player.isAlive() || player.isSpectator()) {
            return 1.0F;
        }

        Vec3 eye = player.getEyePosition();
        Vec3 playerPos = player.position();
        Vec3 view = player.getViewVector(1.0F);
        AABB searchArea = player.getBoundingBox().inflate(MAX_DISTANCE);
        double bestDot = ASSIST_WINDOW_COS;
        boolean found = false;

        for (Entity entity : mc.level.getEntities(player, searchArea, candidate -> canTarget(player, candidate))) {
            // 以玩家位置为球心，超过 10 格的目标不触发辅助瞄准。
            if (playerPos.distanceToSqr(entity.position()) > MAX_DISTANCE_SQR) {
                continue;
            }
            Vec3 targetCenter = entity.getBoundingBox().getCenter();
            Vec3 offset = targetCenter.subtract(eye);
            double distance = offset.length();
            if (distance < 0.5D) {
                continue;
            }
            double dot = view.dot(offset) / distance;
            if (dot <= ASSIST_WINDOW_COS) {
                continue;
            }
            if (dot <= bestDot || !player.hasLineOfSight(entity)) {
                continue;
            }
            bestDot = dot;
            found = true;
        }
        if (!found) {
            return 1.0F;
        }

        // 只根据“目标离准星中心多近”缩放原始输入速度，不注入任何朝向目标的旋转。
        double closeness = (bestDot - ASSIST_WINDOW_COS) / (1.0D - ASSIST_WINDOW_COS);
        closeness = Math.max(0.0D, Math.min(1.0D, closeness));
        double strength = Math.max(0.0D, Math.min(3.0D, config.aimAssistStrength));
        double reduction = (1.0D - BASE_CENTER_MULTIPLIER) * strength * closeness;
        return (float) Math.max(MIN_LOOK_INPUT_MULTIPLIER, Math.min(1.0D, 1.0D - reduction));
    }

    private boolean canTarget(LocalPlayer player, Entity entity) {
        if (entity == player || !entity.isAlive()) {
            return false;
        }
        if (entity instanceof Player targetPlayer) {
            return config.aimAssistPlayers && !targetPlayer.isSpectator();
        }
        if (!(entity instanceof Mob)) {
            return false;
        }
        // Enderman、狼、蜜蜂等实现 NeutralMob 的中立生物归入“中立”。
        if (entity instanceof NeutralMob) {
            return config.aimAssistNeutral;
        }
        if (entity instanceof Enemy || entity.getType().getCategory() == MobCategory.MONSTER) {
            return config.aimAssistHostile;
        }
        // 其余生物（动物、村民等被动/非敌对生物）归入“中立”类别。
        return config.aimAssistNeutral;
    }
}
