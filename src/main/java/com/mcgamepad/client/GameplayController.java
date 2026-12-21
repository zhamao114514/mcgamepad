package com.mcgamepad.client;

import com.mcgamepad.api.InputState;
import com.mcgamepad.config.GamepadAction;
import com.mcgamepad.config.GamepadConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.HitResult;

/**
 * 游戏进行中的输入接管。不通过 KeyMapping，直接调用原版客户端逻辑入口
 * （与小地图/控制器 Mod 冲突的 KeyMapping 状态无关）。
 *
 * 纯客户端：没有自定义数据包；只有原版动作本身触发的常规客户端行为。
 */
public final class GameplayController {
    private final GamepadConfig config;
    private int useDelay;
    private boolean sprintToggled;
    private boolean wasAttacking;

    public GameplayController(GamepadConfig config) {
        this.config = config;
    }

    public boolean isSprintToggled() {
        return sprintToggled;
    }

    public boolean isActionActive(InputState state, GamepadAction action) {
        return state.isActive(config.getBinding(action), config.deadzone);
    }

    public boolean isActionPressed(InputState current, InputState previous, GamepadAction action) {
        return isActionActive(current, action) && !isActionActive(previous, action);
    }

    public void onModeChanged(Minecraft mc, boolean gamepadMode) {
        if (!gamepadMode) {
            sprintToggled = false;
            releaseCombat(mc);
        }
    }

    public void onScreenOpen(Minecraft mc) {
        sprintToggled = false;
        releaseCombat(mc);
    }

    private void releaseCombat(Minecraft mc) {
        if (wasAttacking && mc != null && mc.gameMode != null) {
            mc.continueAttack(false);
        }
        wasAttacking = false;
        useDelay = 0;
    }

    public void tick(Minecraft mc, InputState current, InputState previous) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.gameMode == null || mc.screen != null) {
            return;
        }

        if (useDelay > 0) {
            --useDelay;
        }

        if (isActionPressed(current, previous, GamepadAction.SPRINT)) {
            sprintToggled = !sprintToggled;
            if (!sprintToggled) {
                player.setSprinting(false);
            }
            ClientRuntime.rumble(mc, 0.25F, 0.10F, 80);
        }

        boolean attackDown = isActionActive(current, GamepadAction.ATTACK);
        boolean attackPressed = attackDown && !isActionActive(previous, GamepadAction.ATTACK);
        boolean useDown = isActionActive(current, GamepadAction.USE);
        boolean usePressed = useDown && !isActionActive(previous, GamepadAction.USE);

        boolean instantBreak = false;
        if (player.isUsingItem()) {
            if (!useDown) {
                mc.gameMode.releaseUsingItem(player);
            }
        } else {
            if (attackPressed) {
                instantBreak = mc.startAttack();
                ClientRuntime.rumble(mc, 0.55F, 0.20F, 140);
            } else if (attackDown && mc.hitResult != null
                    && mc.hitResult.getType() == HitResult.Type.ENTITY
                    && player.getAttackStrengthScale(0.5F) >= 0.99F) {
                // 手柄长按攻击：冷却完成后自动继续攻击实体，比反复点按更顺手。
                instantBreak = mc.startAttack();
            }

            if (usePressed) {
                mc.startUseItem();
                useDelay = 4;
                ClientRuntime.rumble(mc, 0.30F, 0.10F, 100);
            }
        }

        if (useDown && useDelay == 0 && !player.isUsingItem()) {
            mc.startUseItem();
            useDelay = 4;
        }

        boolean keepAttacking = attackDown && !instantBreak;
        mc.continueAttack(keepAttacking);
        wasAttacking = keepAttacking;

        if (isActionPressed(current, previous, GamepadAction.INVENTORY)) {
            openInventory(mc, player);
            return;
        }
        if (isActionPressed(current, previous, GamepadAction.DROP)) {
            if (!player.isSpectator() && player.drop(false)) {
                player.swing(InteractionHand.MAIN_HAND);
            }
        }
        if (isActionPressed(current, previous, GamepadAction.PAUSE)) {
            mc.pauseGame(false);
            return;
        }
        if (isActionPressed(current, previous, GamepadAction.CHAT)) {
            mc.openChatScreen("");
            return;
        }
        if (isActionPressed(current, previous, GamepadAction.HOTBAR_PREV)) {
            cycleHotbar(player, -1);
        }
        if (isActionPressed(current, previous, GamepadAction.HOTBAR_NEXT)) {
            cycleHotbar(player, 1);
        }
    }

    private static void openInventory(Minecraft mc, LocalPlayer player) {
        if (mc.gameMode.isServerControlledInventory()) {
            player.sendOpenInventory();
        } else {
            mc.setScreen(new InventoryScreen(player));
        }
        ClientRuntime.rumble(mc, 0.20F, 0.05F, 80);
    }

    private static void cycleHotbar(LocalPlayer player, int delta) {
        int selected = player.getInventory().selected;
        selected = (selected + delta + 9) % 9;
        player.getInventory().selected = selected;
    }
}
