package com.mcgamepad.client;

import com.mcgamepad.api.ButtonBinding;
import com.mcgamepad.config.GamepadAction;
import com.mcgamepad.config.GamepadConfig;
import com.mcgamepad.input.InputMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * 手柄 HUD 提示与界面内高亮。仅在 GAMEPAD 模式显示；切回键鼠模式时自动隐藏，
 * 实现“手柄模式显示按键图标而非键盘提示”的 UI 切换。
 */
public final class GamepadHudOverlay implements IGuiOverlay {
    private static final GamepadAction[] GAMEPLAY_ACTIONS = {
            GamepadAction.ATTACK,
            GamepadAction.USE,
            GamepadAction.AIM_ASSIST,
            GamepadAction.JUMP,
            GamepadAction.SNEAK,
            GamepadAction.INVENTORY,
            GamepadAction.DROP,
            GamepadAction.SPRINT,
            GamepadAction.CHAT,
            GamepadAction.PAUSE
    };

    @Override
    public void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int screenWidth, int screenHeight) {
        if (ClientRuntime.mode() != InputMode.GAMEPAD) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        GamepadConfig config = ClientRuntime.config();
        if (mc == null || mc.player == null || mc.screen != null || config == null) {
            return;
        }
        if (!config.showHints) {
            return;
        }
        HintRenderer.draw(graphics, mc.font, gameplayHints(config), 4, screenHeight - 44, screenWidth - 4);
    }

    /**
     * 由 ScreenEvent.Render.Post 调用：界面打开时绘制焦点/槽位高亮与界面提示。
     */
    public static void renderScreen(Screen screen, GuiGraphics graphics) {
        if (screen == null || ClientRuntime.mode() != InputMode.GAMEPAD) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        GamepadConfig config = ClientRuntime.config();
        if (mc == null || config == null) {
            return;
        }
        if (screen instanceof GamepadSettingsScreen) {
            // 设置界面自己绘制焦点高亮与操作提示，避免与 HUD 提示重叠。
            return;
        }

        int guiWidth = mc.getWindow().getGuiScaledWidth();
        int guiHeight = mc.getWindow().getGuiScaledHeight();
        List<HintRenderer.Hint> hints = new ArrayList<>();

        if (screen instanceof AbstractContainerScreen<?> container && mc.player != null) {
            ScreenNavigator navigator = ClientRuntime.navigator();
            if (navigator != null && navigator.currentScreen() == screen) {
                List<Slot> slots = container.getMenu().slots;
                int index = navigator.selectedSlotIndex();
                if (index >= 0 && index < slots.size()) {
                    Slot slot = slots.get(index);
                    int x = container.getGuiLeft() + slot.x;
                    int y = container.getGuiTop() + slot.y;
                    if (x > -16 && y > -16 && x < guiWidth && y < guiHeight) {
                        graphics.renderOutline(x - 1, y - 1, 18, 18, 0xFFFFD54F);
                    }
                }
            }

            hints.add(new HintRenderer.Hint("a", tr("hud.mcgamepad.ui.pick")));
            hints.add(new HintRenderer.Hint("x", tr("hud.mcgamepad.ui.quick_move")));
            hints.add(new HintRenderer.Hint("y", tr("hud.mcgamepad.ui.throw")));
            hints.add(new HintRenderer.Hint("b", tr("hud.mcgamepad.ui.back")));
            hints.add(new HintRenderer.Hint("dpad", tr("hud.mcgamepad.ui.navigate")));
            if (hasPageButton(screen)) {
                hints.add(new HintRenderer.Hint("lb_rb", tr("hud.mcgamepad.ui.page")));
            }
            if (hasCustomScroll(screen)) {
                hints.add(new HintRenderer.Hint("rs", tr("hud.mcgamepad.ui.scroll")));
            }
        } else {
            GuiEventListener focused = screen.getFocused();
            if (focused instanceof AbstractWidget widget && widget.visible) {
                graphics.renderOutline(widget.getX() - 1, widget.getY() - 1,
                        widget.getWidth() + 2, widget.getHeight() + 2, 0xFFFFD54F);
            }

            if (screen instanceof ChatScreen) {
                hints.add(new HintRenderer.Hint("b", tr("hud.mcgamepad.ui.back")));
                hints.add(new HintRenderer.Hint(null, tr("hud.mcgamepad.ui.chat_keyboard")));
            } else {
                hints.add(new HintRenderer.Hint("a", tr("hud.mcgamepad.ui.confirm")));
                if (screen.shouldCloseOnEsc()) {
                    hints.add(new HintRenderer.Hint("b", tr("hud.mcgamepad.ui.back")));
                }
                hints.add(new HintRenderer.Hint("dpad", tr("hud.mcgamepad.ui.navigate")));
                if (screen instanceof PauseScreen) {
                    hints.add(new HintRenderer.Hint("back", tr("screen.mcgamepad.open")));
                }
            }
        }

        if (config.showHints) {
            HintRenderer.draw(graphics, mc.font, hints, 4, 4, guiWidth - 4);
        }
    }

    private static List<HintRenderer.Hint> gameplayHints(GamepadConfig config) {
        List<HintRenderer.Hint> hints = new ArrayList<>();
        for (GamepadAction action : GAMEPLAY_ACTIONS) {
            if (action == GamepadAction.AIM_ASSIST && !config.anyAimAssistEnabled()) {
                continue;
            }
            ButtonBinding binding = config.getBinding(action);
            if (binding != null) {
                String label = action == GamepadAction.AIM_ASSIST
                        ? tr(config.aimAssistEnabled ? "mcgamepad.aim_assist.on" : "mcgamepad.aim_assist.off")
                        : tr(action.labelKey());
                hints.add(new HintRenderer.Hint(binding.token(), label));
            }
        }
        return hints;
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }

    private static boolean hasPageButton(Screen screen) {
        for (GuiEventListener child : screen.children()) {
            if (child instanceof AbstractButton button && button.visible && button.active) {
                String label = button.getMessage().getString().trim();
                if (label.equals("<") || label.equals(">")) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean hasCustomScroll(Screen screen) {
        try {
            Method method = screen.getClass().getMethod("mouseScrolled", double.class, double.class, double.class);
            Class<?> declaring = method.getDeclaringClass();
            return declaring != Screen.class && declaring != AbstractContainerScreen.class;
        } catch (NoSuchMethodException e) {
            return false;
        }
    }
}
