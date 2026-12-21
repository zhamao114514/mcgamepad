package com.mcgamepad.client;

import com.mcgamepad.api.Button;
import com.mcgamepad.api.Axis;
import com.mcgamepad.api.InputState;
import com.mcgamepad.config.GamepadConfig;
import com.mcgamepad.input.StickMath;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * 界面导航（容器、聊天、设置等）。
 *
 * - 容器界面：自己维护槽位光标，用原版 {@code gameMode.handleInventoryMouseClick} 点击，
 * 完整支持 PICKUP / QUICK_MOVE / THROW。
 * - 其它界面：直接向当前 Screen 的 keyPressed 发送方向/回车/Esc 合成键事件，
 * 复用原版焦点导航与屏幕自身逻辑（不经过 KeyMapping）。
 */
public final class ScreenNavigator {
    private static final Logger LOGGER = LoggerFactory.getLogger("mcgamepad-ui");

    private static final int DIR_NONE = 0;
    private static final int DIR_UP = 1;
    private static final int DIR_DOWN = 2;
    private static final int DIR_LEFT = 3;
    private static final int DIR_RIGHT = 4;

    private final GamepadConfig config;
    private Screen currentScreen;
    private int selectedSlot;
    private int heldDirection = DIR_NONE;
    private int activeDirection = DIR_NONE;
    private long nextNavigationTime;
    private long nextScrollTime;

    public ScreenNavigator(GamepadConfig config) {
        this.config = config;
    }

    public int selectedSlotIndex() {
        return selectedSlot;
    }

    public Screen currentScreen() {
        return currentScreen;
    }

    public void reset() {
        currentScreen = null;
        heldDirection = DIR_NONE;
        activeDirection = DIR_NONE;
        nextNavigationTime = 0L;
        nextScrollTime = 0L;
    }

    public void onModeChanged(boolean gamepadMode) {
        heldDirection = DIR_NONE;
        activeDirection = DIR_NONE;
        nextNavigationTime = 0L;
        nextScrollTime = 0L;
    }

    public void tick(Minecraft mc, InputState current, InputState previous) {
        Screen screen = mc.screen;
        if (screen == null) {
            reset();
            return;
        }
        if (screen != currentScreen) {
            currentScreen = screen;
            selectedSlot = 0;
            heldDirection = DIR_NONE;
            activeDirection = DIR_NONE;
            nextNavigationTime = 0L;
            nextScrollTime = 0L;
        }

        if (screen instanceof AbstractContainerScreen<?> container && mc.gameMode != null && mc.player != null) {
            tickContainer(mc, container, current, previous);
        } else if (screen instanceof GamepadSettingsScreen settings && settings.isCapturing()) {
            settings.handleGamepadCapture(current, previous);
        } else {
            tickGeneric(screen, current, previous);
        }
    }

    private void tickContainer(Minecraft mc, AbstractContainerScreen<?> screen, InputState current, InputState previous) {
        handleScroll(screen, current);
        if (pressed(current, previous, Button.LEFT_BUMPER)) {
            pressPageButton(screen, false);
        }
        if (pressed(current, previous, Button.RIGHT_BUMPER)) {
            pressPageButton(screen, true);
        }

        List<Slot> slots = screen.getMenu().slots;
        if (slots.isEmpty()) {
            return;
        }
        if (selectedSlot < 0 || selectedSlot >= slots.size()) {
            selectedSlot = 0;
        }

        if (navigationDue(current)) {
            moveSelectedSlot(slots);
            ClientRuntime.rumble(mc, 0.12F, 0.04F, 35);
        }

        ClickType clickType = null;
        int clickButton = 0;
        if (pressed(current, previous, Button.SOUTH)) {
            clickType = ClickType.PICKUP;
        } else if (pressed(current, previous, Button.WEST)) {
            clickType = ClickType.QUICK_MOVE;
        } else if (pressed(current, previous, Button.NORTH)) {
            clickType = ClickType.THROW;
        }

        if (clickType != null) {
            Slot slot = slots.get(selectedSlot);
            try {
                mc.gameMode.handleInventoryMouseClick(screen.getMenu().containerId, slot.index, clickButton, clickType, mc.player);
                ClientRuntime.rumble(mc, 0.18F, 0.06F, 50);
            } catch (Throwable t) {
                LOGGER.warn("Container slot click failed: {}", t.toString());
            }
        }

        if (pressed(current, previous, Button.EAST) || pressed(current, previous, Button.START)) {
            sendKey(screen, GLFW.GLFW_KEY_ESCAPE);
        }
    }

    private void tickGeneric(Screen screen, InputState current, InputState previous) {
        if (screen instanceof PauseScreen && pressed(current, previous, Button.BACK)) {
            if (ClientRuntime.config() != null) {
                Minecraft.getInstance().setScreen(
                        new GamepadSettingsScreen(screen, GamepadSettingsScreen.Page.PARAMS));
            }
            return;
        }

        ensureInitialFocus(screen);

        if (pressed(current, previous, Button.LEFT_BUMPER)) {
            pressPageButton(screen, false);
        }
        if (pressed(current, previous, Button.RIGHT_BUMPER)) {
            pressPageButton(screen, true);
        }
        handleScroll(screen, current);

        if (screen.getFocused() instanceof AbstractSliderButton slider) {
            // 手柄模式下允许滑条响应左右键，否则原版只在鼠标/Tab 聚焦时允许。
            slider.canChangeValue = true;
        }

        if (navigationDue(current)) {
            int key = switch (activeDirection) {
                case DIR_UP -> GLFW.GLFW_KEY_UP;
                case DIR_DOWN -> GLFW.GLFW_KEY_DOWN;
                case DIR_LEFT -> GLFW.GLFW_KEY_LEFT;
                default -> GLFW.GLFW_KEY_RIGHT;
            };
            sendKey(screen, key);
        }

        if (pressed(current, previous, Button.SOUTH)) {
            sendKey(screen, GLFW.GLFW_KEY_ENTER);
        }
        if (pressed(current, previous, Button.EAST) || pressed(current, previous, Button.START)) {
            if (screen.shouldCloseOnEsc()) {
                sendKey(screen, GLFW.GLFW_KEY_ESCAPE);
            } else {
                screen.onClose();
            }
        }
    }

    private boolean navigationDue(InputState current) {
        int dir = directionOf(current);
        long now = System.currentTimeMillis();
        if (dir == DIR_NONE) {
            heldDirection = DIR_NONE;
            activeDirection = DIR_NONE;
            return false;
        }
        if (dir != heldDirection) {
            heldDirection = dir;
            activeDirection = dir;
            nextNavigationTime = now + config.uiInitialRepeatDelayMs;
            return true;
        }
        if (now >= nextNavigationTime) {
            activeDirection = dir;
            nextNavigationTime = now + config.uiRepeatDelayMs;
            return true;
        }
        activeDirection = dir;
        return false;
    }

    private int directionOf(InputState state) {
        float dx = 0.0F;
        float dy = 0.0F;
        if (state.button(Button.DPAD_LEFT)) {
            dx -= 1.0F;
        }
        if (state.button(Button.DPAD_RIGHT)) {
            dx += 1.0F;
        }
        if (state.button(Button.DPAD_UP)) {
            dy -= 1.0F;
        }
        if (state.button(Button.DPAD_DOWN)) {
            dy += 1.0F;
        }
        float stickX = StickMath.applyDeadzone(state.axis(com.mcgamepad.api.Axis.LEFT_X), config.uiDeadzone);
        float stickY = StickMath.applyDeadzone(state.axis(com.mcgamepad.api.Axis.LEFT_Y), config.uiDeadzone);
        dx += stickX;
        dy += stickY;
        if (Math.abs(dx) < 0.01F && Math.abs(dy) < 0.01F) {
            return DIR_NONE;
        }
        if (Math.abs(dx) > Math.abs(dy)) {
            return dx < 0.0F ? DIR_LEFT : DIR_RIGHT;
        }
        return dy < 0.0F ? DIR_UP : DIR_DOWN;
    }

    private void moveSelectedSlot(List<Slot> slots) {
        Slot origin = slots.get(selectedSlot);
        float ox = origin.x + 8.0F;
        float oy = origin.y + 8.0F;
        boolean horizontal = activeDirection == DIR_LEFT || activeDirection == DIR_RIGHT;
        int sign = activeDirection == DIR_RIGHT || activeDirection == DIR_DOWN ? 1 : -1;

        int best = -1;
        float bestScore = Float.MAX_VALUE;
        for (int i = 0; i < slots.size(); i++) {
            if (i == selectedSlot) {
                continue;
            }
            Slot candidate = slots.get(i);
            float dx = (candidate.x + 8.0F) - ox;
            float dy = (candidate.y + 8.0F) - oy;
            float primary = horizontal ? dx : dy;
            float secondary = horizontal ? dy : dx;
            if (primary * sign <= 0.5F) {
                continue;
            }
            float score = Math.abs(primary) + Math.abs(secondary) * 0.45F;
            if (score < bestScore) {
                bestScore = score;
                best = i;
            }
        }
        if (best >= 0) {
            selectedSlot = best;
        }
    }

    private static boolean pressed(InputState current, InputState previous, Button button) {
        return current.button(button) && !previous.button(button);
    }

    /**
     * 翻页：优先点击界面上的 &lt; / &gt; 翻页按钮（例如创造模式物品栏的分页按钮）；
     * 找不到按钮时退回发送 PageUp / PageDown 按键事件，兼容使用键盘翻页的界面。
     */
    private static void pressPageButton(Screen screen, boolean forward) {
        String label = forward ? ">" : "<";
        for (GuiEventListener child : screen.children()) {
            if (child instanceof AbstractButton button && button.visible && button.active
                    && button.getMessage().getString().trim().equals(label)) {
                try {
                    button.onPress();
                } catch (Throwable t) {
                    LOGGER.warn("Page button press failed: {}", t.toString());
                }
                return;
            }
        }
        sendKey(screen, forward ? GLFW.GLFW_KEY_PAGE_DOWN : GLFW.GLFW_KEY_PAGE_UP);
    }

    /**
     * 右摇杆上下滑动：通过原版 Screen.mouseScrolled 发送滚轮事件，兼容创造模式物品列表
     * 以及自行实现鼠标滚轮的背包/容器界面。
     */
    private void handleScroll(Screen screen, InputState current) {
        float axis = StickMath.applyDeadzone(current.axis(Axis.RIGHT_Y), config.deadzone);
        long now = System.currentTimeMillis();
        if (Math.abs(axis) < 0.01F) {
            nextScrollTime = 0L;
            return;
        }
        if (now < nextScrollTime) {
            return;
        }

        double mouseX;
        double mouseY;
        if (screen instanceof AbstractContainerScreen<?> container) {
            mouseX = container.getGuiLeft() + container.getXSize() / 2.0D;
            mouseY = container.getGuiTop() + container.getYSize() / 2.0D;
        } else {
            mouseX = screen.width / 2.0D;
            mouseY = screen.height / 2.0D;
        }

        // 右摇杆向上（轴值接近 -1）对应鼠标滚轮向上（正 delta）。
        double delta = axis < 0.0F ? 1.0D : -1.0D;
        try {
            screen.mouseScrolled(mouseX, mouseY, delta);
        } catch (Throwable t) {
            LOGGER.warn("Screen scroll failed: {}", t.toString());
        }
        nextScrollTime = now + Math.max(50, config.uiRepeatDelayMs);
    }

    private static void ensureInitialFocus(Screen screen) {
        if (screen.getFocused() != null) {
            return;
        }
        for (GuiEventListener child : screen.children()) {
            if (child instanceof AbstractWidget widget && widget.visible && widget.active) {
                screen.setFocused(widget);
                widget.setFocused(true);
                return;
            }
        }
    }

    private static void sendKey(Screen screen, int keyCode) {
        try {
            screen.keyPressed(keyCode, 0, 0);
        } catch (Throwable t) {
            LOGGER.warn("Sending key {} to {} failed: {}", keyCode, screen.getClass().getName(), t.toString());
        }
    }
}
