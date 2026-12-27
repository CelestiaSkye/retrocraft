package com.sammwy.retrocraft.client;

import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reads the controller through Controlify, which owns the device when installed. Uses reflection, so
 * Controlify is not needed to build or run the mod.
 */
final class ControlifyInput {
    private static final String API = "dev.isxander.controlify.api.";
    private static final Map<String, Float> STATE = new ConcurrentHashMap<>();
    private static Object watched;
    private static boolean failed;

    /** Held buttons and axes by name, or null when Controlify has no controller to offer. */
    static Map<String, Float> state() {
        if (failed) return null;
        try {
            Class<?> apiType = type("ControlifyApi");
            Object api = apiType.getMethod("get").invoke(null);
            var current =
                    (Optional<?>) apiType.getMethod("getCurrentController").invoke(api);
            if (current.isEmpty()) return null;
            Object controller = current.get();
            if (controller != watched) {
                watch(controller);
                watched = controller;
            }
            return STATE;
        } catch (ClassNotFoundException notInstalled) {
            failed = true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed = true;
            System.err.println("[retrocraft] Cannot read input from Controlify: " + e);
        }
        return null;
    }

    private static void watch(Object controller) throws ReflectiveOperationException {
        STATE.clear();
        Object input = type("controller.Controller").getMethod("input").invoke(controller);
        Object pipeline = input.getClass().getMethod("inputPipeline").invoke(input);
        Object source =
                pipeline.getClass().getMethod("sourceMappedPhysicalSignals").invoke(pipeline);
        Class<?> sink = type("utils.event.EventSink");
        Object listener =
                Proxy.newProxyInstance(
                        sink.getClassLoader(),
                        new Class<?>[] {sink},
                        (self, method, args) -> {
                            if (method.getDeclaringClass() == Object.class)
                                return switch (method.getName()) {
                                    case "equals" -> self == args[0];
                                    case "hashCode" -> System.identityHashCode(self);
                                    default -> "RetroCraft input listener";
                                };
                            record(args[0]);
                            return null;
                        });
        type("utils.event.EventSource")
                .getMethod("subscribeForever", sink)
                .invoke(source, listener);
    }

    private static void record(Object signal) throws ReflectiveOperationException {
        Class<?> kind = signal.getClass();
        boolean button = kind.getSimpleName().equals("ButtonChanged");
        if (!button && !kind.getSimpleName().equals("AxisMoved")) return;
        // Names look like "controlify:button/south"; keep the last part.
        String id = kind.getMethod("input").invoke(signal).toString();
        String name = id.substring(id.lastIndexOf('/') + 1);
        float value =
                button
                        ? ((boolean) kind.getMethod("state").invoke(signal) ? 1f : 0f)
                        : (float) kind.getMethod("value").invoke(signal);
        STATE.put(name, value);
    }

    private static Class<?> type(String name) throws ClassNotFoundException {
        return Class.forName(API + name, false, ControlifyInput.class.getClassLoader());
    }

    private ControlifyInput() {}
}
