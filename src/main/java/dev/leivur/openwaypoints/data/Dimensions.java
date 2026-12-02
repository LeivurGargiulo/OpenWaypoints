package dev.leivur.openwaypoints.data;

import org.jspecify.annotations.Nullable;

public final class Dimensions {
    public static final String OVERWORLD = "minecraft:overworld";
    public static final String NETHER = "minecraft:the_nether";
    public static final String END = "minecraft:the_end";

    private Dimensions() {
    }

    /**
     * Horizontal coordinates of a waypoint as seen from {@code currentDimension}, applying the x8 Overworld/Nether
     * conversion. Returns null when the waypoint is not meaningful in the current dimension.
     */
    public static int @Nullable [] project(Waypoint w, String currentDimension) {
        if (w.dimension.equals(currentDimension)) {
            return new int[]{w.x, w.z};
        } else if (w.dimension.equals(OVERWORLD) && currentDimension.equals(NETHER)) {
            return new int[]{Math.floorDiv(w.x, 8), Math.floorDiv(w.z, 8)};
        } else if (w.dimension.equals(NETHER) && currentDimension.equals(OVERWORLD)) {
            return new int[]{w.x * 8, w.z * 8};
        }
        return null;
    }

    public static String shortName(String dimension) {
        return dimension.startsWith("minecraft:") ? dimension.substring("minecraft:".length()) : dimension;
    }

    public static String fullName(String dimension) {
        return dimension.contains(":") ? dimension : "minecraft:" + dimension;
    }
}
