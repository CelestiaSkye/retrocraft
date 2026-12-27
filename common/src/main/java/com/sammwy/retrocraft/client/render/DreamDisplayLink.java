package com.sammwy.retrocraft.client.render;

/**
 * Finds the Dream Displays screen nearest a TV. Uses reflection, so Dream Displays is not needed to
 * build or run the mod.
 */
final class DreamDisplayLink {
    /** How far a display may be from the TV, in blocks. */
    private static final double RANGE = 8;

    private static boolean failed;

    /** Bottom centre of a display's picture, its size in blocks and the way it faces. */
    record Area(double x, double y, double z, int width, int height, String facing) {}

    static Area nearest(double tvX, double tvY, double tvZ) {
        if (failed) return null;
        try {
            var api = Class.forName("com.dreamdisplays.api.DreamDisplays");
            var displays = (Iterable<?>) api.getMethod("getDisplays").invoke(null);
            var info = Class.forName("com.dreamdisplays.api.Display").getMethod("getInfo");
            var bounds = info.getReturnType().getMethod("getBounds");
            var type = bounds.getReturnType();
            Area best = null;
            double bestDistance = RANGE;
            for (Object display : displays) {
                Object details = info.invoke(display);
                if (details == null) continue;
                Object b = bounds.invoke(details);
                int w = number(type, b, "getWidth").intValue();
                int h = number(type, b, "getHeight").intValue();
                double x = Math.floor(number(type, b, "getX").doubleValue());
                double y = Math.floor(number(type, b, "getY").doubleValue());
                double z = Math.floor(number(type, b, "getZ").doubleValue());
                String facing = ((Enum<?>) type.getMethod("getFacing").invoke(b)).name();
                boolean alongX = facing.equals("NORTH") || facing.equals("SOUTH");
                if (!alongX && !facing.equals("EAST") && !facing.equals("WEST")) continue;
                double endX = x + (alongX ? w : 1), endZ = z + (alongX ? 1 : w);
                // Distance from the TV to the display's box, so wide displays count too.
                double dx = gap(tvX, x, endX), dy = gap(tvY, y, y + h), dz = gap(tvZ, z, endZ);
                double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (distance <= bestDistance) {
                    bestDistance = distance;
                    best = new Area((x + endX) / 2, y, (z + endZ) / 2, w, h, facing);
                }
            }
            return best;
        } catch (ClassNotFoundException notInstalled) {
            failed = true;
        } catch (ReflectiveOperationException | LinkageError e) {
            failed = true;
            System.err.println("[retrocraft] Dream Displays link failed: " + e);
        } catch (RuntimeException notReady) {
            // Dream Displays has no world yet.
        }
        return null;
    }

    private static Number number(Class<?> type, Object bounds, String getter)
            throws ReflectiveOperationException {
        return (Number) type.getMethod(getter).invoke(bounds);
    }

    private static double gap(double point, double from, double to) {
        return Math.max(0, Math.max(from - point, point - to));
    }

    private DreamDisplayLink() {}
}
