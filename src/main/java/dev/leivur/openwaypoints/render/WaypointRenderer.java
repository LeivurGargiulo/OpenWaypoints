package dev.leivur.openwaypoints.render;

import dev.leivur.openwaypoints.data.Dimensions;
import dev.leivur.openwaypoints.data.ModConfig;
import dev.leivur.openwaypoints.data.Waypoint;
import dev.leivur.openwaypoints.data.WaypointStore;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.phys.Vec3;

/** Draws beam, block outline and floating label using vanilla gizmos. */
public final class WaypointRenderer {
    private static final double MAX_LABEL_DISTANCE = 40.0;

    private WaypointRenderer() {
    }

    public static void render(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !WaypointStore.get().isLoaded()) {
            return;
        }
        ModConfig config = ModConfig.get();
        String dimension = mc.level.dimension().identifier().toString();
        Vec3 eye = mc.player.getEyePosition();

        try (var ignored = context.levelRenderer().collectPerFrameRenderThreadGizmos()) {
            for (Waypoint w : WaypointStore.get().waypoints()) {
                if (!w.visible) continue;
                int[] xz = Dimensions.project(w, dimension);
                if (xz == null) continue;

                Vec3 base = new Vec3(xz[0] + 0.5, w.y, xz[1] + 0.5);
                double distance = eye.distanceTo(base);
                if (config.renderDistance > 0 && distance > config.renderDistance) continue;

                int argb = 0xFF000000 | w.color;
                if (config.showBlockOutline) {
                    Gizmos.cuboid(new BlockPos(xz[0], w.y, xz[1]), GizmoStyle.stroke(argb, 2.0f)).setAlwaysOnTop();
                }
                if (config.showBeam) {
                    Gizmos.line(base, base.add(0, 320, 0), argb, 3.0f);
                }
                if (config.showLabel) {
                    // Keep the label at a readable size by pulling it towards the camera when far away.
                    Vec3 toWp = base.add(0, 2.3, 0).subtract(eye);
                    double length = toWp.length();
                    double shown = Math.min(length, MAX_LABEL_DISTANCE);
                    Vec3 pos = length > 0 ? eye.add(toWp.scale(shown / length)) : base;
                    float scale = (float) (config.labelScale * Math.max(0.6, shown / 10.0));
                    String text = w.icon + " " + w.name + " · " + Math.round(distance) + "m";
                    Gizmos.billboardText(text, pos, TextGizmo.Style.forColorAndCentered(argb).withScale(scale))
                            .setAlwaysOnTop();
                }
            }
        }
    }
}
