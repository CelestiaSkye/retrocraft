package com.sammwy.retrocraft.client;

import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWGamepadState;
import org.lwjgl.system.MemoryStack;

import com.mojang.blaze3d.platform.InputConstants;
import com.sammwy.retrocraft.client.config.ControllerProfile;
import com.sammwy.retrocraft.client.config.ControllerProfile.Action;
import com.sammwy.retrocraft.client.ui.ConsoleScreen;
import com.sammwy.retrocraft.cores.worker.PadInput;

import net.minecraft.client.Minecraft;

public final class InputControls {
    public static PadInput sample(Minecraft client) {
        if (!client.isWindowActive()
                || !(client.screen instanceof ConsoleScreen screen)
                || !screen.acceptingInput()) return PadInput.IDLE;
        var profile = ControllerProfile.of(screen.consoleId());
        long window = com.sammwy.retrocraft.compat.ClientInput.window(client.getWindow());
        PadInput keys =
                profile.sample(
                        ClientPreferences.get().controls(profile.id()),
                        key ->
                                key >= 0
                                        ? com.sammwy.retrocraft.compat.ClientInput.keyDown(key)
                                        : GLFW.glfwGetMouseButton(window, -key - 2)
                                                == GLFW.GLFW_PRESS);
        return screen.withTouch(withGamepad(profile, keys));
    }

    private static PadInput withGamepad(ControllerProfile profile, PadInput keys) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            GLFWGamepadState pad = GLFWGamepadState.calloc(stack);
            for (int id = GLFW.GLFW_JOYSTICK_1; id <= GLFW.GLFW_JOYSTICK_LAST; id++) {
                if (GLFW.glfwJoystickIsGamepad(id) && GLFW.glfwGetGamepadState(id, pad))
                    return merge(profile, keys, pad);
            }
        }
        return keys;
    }

    private static PadInput merge(ControllerProfile profile, PadInput keys, GLFWGamepadState pad) {
        var actions = profile.actions();
        int buttons = keys.buttons();

        // Face buttons are matched by position: bottom, right, left, top.
        buttons |= press(actions, Action.B, pad, GLFW.GLFW_GAMEPAD_BUTTON_A);
        buttons |= press(actions, Action.A, pad, GLFW.GLFW_GAMEPAD_BUTTON_B);
        buttons |= press(actions, Action.Y, pad, GLFW.GLFW_GAMEPAD_BUTTON_X);
        buttons |= press(actions, Action.X, pad, GLFW.GLFW_GAMEPAD_BUTTON_Y);
        buttons |= press(actions, Action.L, pad, GLFW.GLFW_GAMEPAD_BUTTON_LEFT_BUMPER);
        buttons |= press(actions, Action.R, pad, GLFW.GLFW_GAMEPAD_BUTTON_RIGHT_BUMPER);
        buttons |= press(actions, Action.SELECT, pad, GLFW.GLFW_GAMEPAD_BUTTON_BACK);
        buttons |= press(actions, Action.START, pad, GLFW.GLFW_GAMEPAD_BUTTON_START);
        buttons |= press(actions, Action.L3, pad, GLFW.GLFW_GAMEPAD_BUTTON_LEFT_THUMB);
        buttons |= press(actions, Action.R3, pad, GLFW.GLFW_GAMEPAD_BUTTON_RIGHT_THUMB);
        buttons |= press(actions, Action.UP, pad, GLFW.GLFW_GAMEPAD_BUTTON_DPAD_UP);
        buttons |= press(actions, Action.DOWN, pad, GLFW.GLFW_GAMEPAD_BUTTON_DPAD_DOWN);
        buttons |= press(actions, Action.LEFT, pad, GLFW.GLFW_GAMEPAD_BUTTON_DPAD_LEFT);
        buttons |= press(actions, Action.RIGHT, pad, GLFW.GLFW_GAMEPAD_BUTTON_DPAD_RIGHT);

        // Triggers become L2/R2, or L/R on consoles without them.
        if (pad.axes(GLFW.GLFW_GAMEPAD_AXIS_LEFT_TRIGGER) > 0f)
            buttons |= actions.contains(Action.L2) ? Action.L2.mask() : mask(actions, Action.L);
        if (pad.axes(GLFW.GLFW_GAMEPAD_AXIS_RIGHT_TRIGGER) > 0f)
            buttons |= actions.contains(Action.R2) ? Action.R2.mask() : mask(actions, Action.R);

        float x = pad.axes(GLFW.GLFW_GAMEPAD_AXIS_LEFT_X);
        float y = pad.axes(GLFW.GLFW_GAMEPAD_AXIS_LEFT_Y);
        // On consoles with no analog stick, the left stick works as the D-pad.
        if (profile.sticks() == 0) {
            if (y < -0.5f) buttons |= mask(actions, Action.UP);
            if (y > 0.5f) buttons |= mask(actions, Action.DOWN);
            if (x < -0.5f) buttons |= mask(actions, Action.LEFT);
            if (x > 0.5f) buttons |= mask(actions, Action.RIGHT);
        }

        boolean left = profile.sticks() > 0, right = profile.sticks() > 1;
        return new PadInput(
                buttons,
                axis(keys.leftX(), x, left),
                axis(keys.leftY(), y, left),
                axis(keys.rightX(), pad.axes(GLFW.GLFW_GAMEPAD_AXIS_RIGHT_X), right),
                axis(keys.rightY(), pad.axes(GLFW.GLFW_GAMEPAD_AXIS_RIGHT_Y), right));
    }

    private static int mask(java.util.List<Action> actions, Action action) {
        return actions.contains(action) ? action.mask() : 0;
    }

    private static int press(
            java.util.List<Action> actions, Action action, GLFWGamepadState pad, int button) {
        return pad.buttons(button) == GLFW.GLFW_PRESS ? mask(actions, action) : 0;
    }

    private static short axis(short keyboard, float stick, boolean enabled) {
        if (keyboard != 0 || !enabled || Math.abs(stick) < 0.2f) return keyboard;
        return (short) (Math.max(-1f, Math.min(1f, stick)) * 32767);
    }

    public static String keyName(int key) {
        if (key == -1) return "—";
        if (key <= -2)
            return InputConstants.Type.MOUSE.getOrCreate(-key - 2).getDisplayName().getString();
        return switch (key) {
            case GLFW.GLFW_KEY_UP -> "↑";
            case GLFW.GLFW_KEY_DOWN -> "↓";
            case GLFW.GLFW_KEY_LEFT -> "←";
            case GLFW.GLFW_KEY_RIGHT -> "→";
            case GLFW.GLFW_KEY_LEFT_SHIFT -> "L Shift";
            case GLFW.GLFW_KEY_RIGHT_SHIFT -> "R Shift";
            case GLFW.GLFW_KEY_LEFT_CONTROL -> "L Ctrl";
            case GLFW.GLFW_KEY_RIGHT_CONTROL -> "R Ctrl";
            default -> InputConstants.Type.KEYSYM.getOrCreate(key).getDisplayName().getString();
        };
    }

    public static String keyName(String console, ControllerProfile.Action action) {
        var profile = ControllerProfile.of(console);
        return keyName(profile.key(ClientPreferences.get().controls(console), action));
    }

    private InputControls() {}
}
