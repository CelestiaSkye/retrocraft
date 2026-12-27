package com.sammwy.retrocraft.client;

import java.util.*;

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
    // Controller bindings are stored as negative codes, well below the mouse button codes.
    private static final int PAD = -100, LEFT_TRIGGER = -120, RIGHT_TRIGGER = -121;
    private static final String[] NAMES = {
        "Pad A", "Pad B", "Pad X", "Pad Y", "LB", "RB", "Back", "Start", "Guide",
        "L Stick", "R Stick", "D-pad \u2191", "D-pad \u2192", "D-pad \u2193", "D-pad \u2190"
    };

    private record Sticks(Set<Integer> held, float lx, float ly, float rx, float ry) {}

    public static PadInput sample(Minecraft client) {
        if (!client.isWindowActive()
                || !(client.screen instanceof ConsoleScreen screen)
                || !screen.acceptingInput()) return PadInput.IDLE;
        var profile = ControllerProfile.of(screen.consoleId());
        long window = com.sammwy.retrocraft.compat.ClientInput.window(client.getWindow());
        var bindings = ClientPreferences.get().controls(profile.id());
        Sticks pad = read();
        PadInput keys =
                profile.sample(
                        bindings,
                        key -> {
                            if (key <= PAD) return pad.held().contains(key);
                            if (key >= 0) return com.sammwy.retrocraft.compat.ClientInput.keyDown(key);
                            return GLFW.glfwGetMouseButton(window, -key - 2) == GLFW.GLFW_PRESS;
                        });
        return screen.withTouch(merge(profile, bindings, keys, pad));
    }

    /** Controller buttons and triggers currently held, as binding codes. */
    public static Set<Integer> gamepadHeld() {
        return read().held();
    }

    // Same order as GLFW's gamepad buttons.
    private static final String[] CONTROLIFY_BUTTONS = {
        "south", "east", "west", "north", "left_shoulder", "right_shoulder", "back", "start",
        "guide", "left_stick", "right_stick", "dpad_up", "dpad_right", "dpad_down", "dpad_left"
    };

    private static Sticks fromControlify(Map<String, Float> state) {
        var held = new HashSet<Integer>();
        for (int b = 0; b < CONTROLIFY_BUTTONS.length; b++)
            if (state.getOrDefault(CONTROLIFY_BUTTONS[b], 0f) > 0.5f) held.add(PAD - b);
        if (state.getOrDefault("left_trigger", 0f) > 0.5f) held.add(LEFT_TRIGGER);
        if (state.getOrDefault("right_trigger", 0f) > 0.5f) held.add(RIGHT_TRIGGER);
        return new Sticks(
                held,
                stick(state, "left_stick_right", "left_stick_left"),
                stick(state, "left_stick_down", "left_stick_up"),
                stick(state, "right_stick_right", "right_stick_left"),
                stick(state, "right_stick_down", "right_stick_up"));
    }

    private static float stick(Map<String, Float> state, String positive, String negative) {
        return state.getOrDefault(positive, 0f) - state.getOrDefault(negative, 0f);
    }

    private static Sticks read() {
        var controlify = ControlifyInput.state();
        if (controlify != null) return fromControlify(controlify);
        var held = new HashSet<Integer>();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            GLFWGamepadState pad = GLFWGamepadState.calloc(stack);
            for (int id = GLFW.GLFW_JOYSTICK_1; id <= GLFW.GLFW_JOYSTICK_LAST; id++) {
                if (!GLFW.glfwJoystickIsGamepad(id) || !GLFW.glfwGetGamepadState(id, pad)) continue;
                for (int b = 0; b < NAMES.length; b++)
                    if (pad.buttons(b) == GLFW.GLFW_PRESS) held.add(PAD - b);
                if (pad.axes(GLFW.GLFW_GAMEPAD_AXIS_LEFT_TRIGGER) > 0f) held.add(LEFT_TRIGGER);
                if (pad.axes(GLFW.GLFW_GAMEPAD_AXIS_RIGHT_TRIGGER) > 0f) held.add(RIGHT_TRIGGER);
                return new Sticks(
                        held,
                        pad.axes(GLFW.GLFW_GAMEPAD_AXIS_LEFT_X),
                        pad.axes(GLFW.GLFW_GAMEPAD_AXIS_LEFT_Y),
                        pad.axes(GLFW.GLFW_GAMEPAD_AXIS_RIGHT_X),
                        pad.axes(GLFW.GLFW_GAMEPAD_AXIS_RIGHT_Y));
            }
        }
        return new Sticks(held, 0f, 0f, 0f, 0f);
    }

    private static int defaultPad(ControllerProfile profile, Action action) {
        return switch (action) {
            case B -> PAD - GLFW.GLFW_GAMEPAD_BUTTON_A;
            case A -> PAD - GLFW.GLFW_GAMEPAD_BUTTON_B;
            case Y -> PAD - GLFW.GLFW_GAMEPAD_BUTTON_X;
            case X -> PAD - GLFW.GLFW_GAMEPAD_BUTTON_Y;
            case L -> PAD - GLFW.GLFW_GAMEPAD_BUTTON_LEFT_BUMPER;
            case R -> PAD - GLFW.GLFW_GAMEPAD_BUTTON_RIGHT_BUMPER;
            case L2 -> LEFT_TRIGGER;
            case R2 -> RIGHT_TRIGGER;
            case SELECT -> PAD - GLFW.GLFW_GAMEPAD_BUTTON_BACK;
            case START -> PAD - GLFW.GLFW_GAMEPAD_BUTTON_START;
            case L3 -> PAD - GLFW.GLFW_GAMEPAD_BUTTON_LEFT_THUMB;
            case R3 -> PAD - GLFW.GLFW_GAMEPAD_BUTTON_RIGHT_THUMB;
            case UP -> PAD - GLFW.GLFW_GAMEPAD_BUTTON_DPAD_UP;
            case DOWN -> PAD - GLFW.GLFW_GAMEPAD_BUTTON_DPAD_DOWN;
            case LEFT -> PAD - GLFW.GLFW_GAMEPAD_BUTTON_DPAD_LEFT;
            case RIGHT -> PAD - GLFW.GLFW_GAMEPAD_BUTTON_DPAD_RIGHT;
            default -> 0;
        };
    }

    private static PadInput merge(
            ControllerProfile profile, Map<String, Integer> bindings, PadInput keys, Sticks pad) {
        var actions = profile.actions();
        var claimed = new HashSet<Integer>();
        for (Action action : actions) claimed.add(profile.key(bindings, action));
        int buttons = keys.buttons();
        // Default controller layout, skipping anything the player has rebound.
        for (Action action : actions) {
            int code = defaultPad(profile, action);
            if (code != 0
                    && profile.key(bindings, action) > PAD
                    && !claimed.contains(code)
                    && pad.held().contains(code)) buttons |= action.mask();
        }
        // Triggers act as L and R on consoles without L2 and R2.
        if (!actions.contains(Action.L2)
                && actions.contains(Action.L)
                && !claimed.contains(LEFT_TRIGGER)
                && pad.held().contains(LEFT_TRIGGER)) buttons |= Action.L.mask();
        if (!actions.contains(Action.R2)
                && actions.contains(Action.R)
                && !claimed.contains(RIGHT_TRIGGER)
                && pad.held().contains(RIGHT_TRIGGER)) buttons |= Action.R.mask();
        // On consoles with no analog stick, the left stick works as the D-pad.
        if (profile.sticks() == 0) {
            if (pad.ly() < -0.5f) buttons |= Action.UP.mask();
            if (pad.ly() > 0.5f) buttons |= Action.DOWN.mask();
            if (pad.lx() < -0.5f) buttons |= Action.LEFT.mask();
            if (pad.lx() > 0.5f) buttons |= Action.RIGHT.mask();
        }
        boolean left = profile.sticks() > 0, right = profile.sticks() > 1;
        return new PadInput(
                buttons,
                axis(keys.leftX(), pad.lx(), left),
                axis(keys.leftY(), pad.ly(), left),
                axis(keys.rightX(), pad.rx(), right),
                axis(keys.rightY(), pad.ry(), right));
    }

    private static short axis(short keyboard, float stick, boolean enabled) {
        if (keyboard != 0 || !enabled || Math.abs(stick) < 0.2f) return keyboard;
        return (short) (Math.max(-1f, Math.min(1f, stick)) * 32767);
    }

    public static String keyName(int key) {
        if (key == -1) return "\u2014";
        if (key == LEFT_TRIGGER) return "LT";
        if (key == RIGHT_TRIGGER) return "RT";
        if (key <= PAD && PAD - key < NAMES.length) return NAMES[PAD - key];
        if (key <= -2)
            return InputConstants.Type.MOUSE.getOrCreate(-key - 2).getDisplayName().getString();
        return switch (key) {
            case GLFW.GLFW_KEY_UP -> "\u2191";
            case GLFW.GLFW_KEY_DOWN -> "\u2193";
            case GLFW.GLFW_KEY_LEFT -> "\u2190";
            case GLFW.GLFW_KEY_RIGHT -> "\u2192";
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
