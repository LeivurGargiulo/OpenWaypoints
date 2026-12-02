package dev.leivur.openwaypoints.render;

import dev.leivur.openwaypoints.data.Format;
import dev.leivur.openwaypoints.data.ModConfig;
import dev.leivur.openwaypoints.data.Waypoint;

/** Builds the label string. Pure logic, no Minecraft classes, so it can be unit tested. */
public final class LabelText {
    private LabelText() {
    }

    public static String build(Waypoint w, boolean glyphIcon, double distance, int x, int z, ModConfig config) {
        StringBuilder text = new StringBuilder();
        if (glyphIcon && config.showIcon) {
            text.append(w.icon).append(' ');
        }
        text.append(w.name);
        if (config.showDistance) {
            text.append(" · ").append(Format.distance(distance, config.distanceFormat));
        }
        if (config.showCoordsInLabel) {
            text.append(" (").append(x).append(", ").append(w.y).append(", ").append(z).append(')');
        }
        return text.toString();
    }
}
