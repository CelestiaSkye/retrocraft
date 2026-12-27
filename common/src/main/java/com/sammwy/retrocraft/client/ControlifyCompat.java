package com.sammwy.retrocraft.client;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.Set;
import java.util.function.BooleanSupplier;

import com.sammwy.retrocraft.client.ui.ConsoleScreen;
import com.sammwy.retrocraft.client.ui.SettingsScreen;

/**
 * Stops Controlify reacting to the controller while a game is being played or the F8 menu is open. Uses reflection, so
 * Controlify is not needed to build or run the mod.
 */
final class ControlifyCompat {
    private static final String API = "dev.isxander.controlify.api.";
    private static final Set<String> BLOCKED =
            Set.of("handleNavigation", "handleInteraction", "update", "collectSnapPoints");

    static void register() {
        try {
            Class<?> events = type("screenop.ScreenopEvents");
            Class<?> sink = type("utils.event.EventSink");
            Class<?> registry = type("screenop.ScreenBehaviourRegistry");
            Class<?> factory = type("screenop.ScreenBehaviourFactory");
            Class<?> behaviour = type("screenop.ScreenBehaviour");
            Class<?> context = type("screenop.ScreenContext");
            var register =
                    registry.getMethod("register", Class.class, int.class, factory);
            var screen = context.getMethod("screen");
            Object play =
                    proxy(
                            factory,
                            (self, method, args) -> {
                                var console = (ConsoleScreen) screen.invoke(args[0]);
                                return behaviour(behaviour, console::acceptingInput);
                            });
            Object settings =
                    proxy(factory, (self, method, args) -> behaviour(behaviour, () -> true));
            Object listener =
                    proxy(
                            sink,
                            (self, method, args) -> {
                                // A high priority runs before Controlify's own handling.
                                register.invoke(args[0], ConsoleScreen.class, 1000, play);
                                register.invoke(args[0], SettingsScreen.class, 1000, settings);
                                return null;
                            });
            Object source = events.getField("REGISTER_SCREEN_BEHAVIOURS").get(null);
            type("utils.event.EventSource")
                    .getMethod("subscribeForever", sink)
                    .invoke(source, listener);
        } catch (ClassNotFoundException notInstalled) {
            // Controlify is not installed.
        } catch (ReflectiveOperationException | LinkageError e) {
            System.err.println("[retrocraft] Controlify compatibility failed: " + e);
        }
    }

    private static Object behaviour(Class<?> type, BooleanSupplier ignore) {
        return proxy(
                type,
                (self, method, args) -> {
                    if (args != null
                            && args[args.length - 1] instanceof Runnable next
                            && !(BLOCKED.contains(method.getName()) && ignore.getAsBoolean()))
                        next.run();
                    return null;
                });
    }

    private static Class<?> type(String name) throws ClassNotFoundException {
        return Class.forName(API + name, false, ControlifyCompat.class.getClassLoader());
    }

    private static Object proxy(Class<?> type, InvocationHandler handler) {
        return Proxy.newProxyInstance(
                type.getClassLoader(),
                new Class<?>[] {type},
                (self, method, args) -> {
                    if (method.getDeclaringClass() == Object.class)
                        return switch (method.getName()) {
                            case "equals" -> self == args[0];
                            case "hashCode" -> System.identityHashCode(self);
                            default -> type.getSimpleName() + " (RetroCraft)";
                        };
                    return handler.invoke(self, method, args);
                });
    }

    private ControlifyCompat() {}
}
