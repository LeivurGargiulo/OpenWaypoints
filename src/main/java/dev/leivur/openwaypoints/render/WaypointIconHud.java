package dev.leivur.openwaypoints.render;

import dev.leivur.openwaypoints.data.Dimensions;
import dev.leivur.openwaypoints.data.ModConfig;
import dev.leivur.openwaypoints.data.Waypoint;
import dev.leivur.openwaypoints.data.WaypointStore;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * Draws item/block icons as flat 2D sprites (the same as in the list) above each waypoint label. The waypoint position
 * is projected onto the screen and the sprite is drawn on the HUD.
 */
public final class WaypointIconHud {
    private WaypointIconHud() {
    }

    public static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        ModConfig config = ModConfig.get();
        if (mc.player == null || mc.level == null || !WaypointStore.get().isLoaded() || !config.showIcon
                || mc.gui.hud.isHidden()) {
            return;
        }
        String dimension = mc.level.dimension().identifier().toString();
        Camera camera = mc.gameRenderer.mainCamera();
        Vec3 eye = camera.position();
        Matrix4f viewProjection = camera.getViewRotationProjectionMatrix(new Matrix4f());
        int guiW = mc.getWindow().getGuiScaledWidth();
        int guiH = mc.getWindow().getGuiScaledHeight();

        for (Waypoint w : WaypointStore.get().waypoints()) {
            if (!w.visible) continue;
            ItemStack stack = WaypointRenderer.stackFor(w);
            if (stack.isEmpty()) continue;
            int[] xz = Dimensions.project(w, dimension, config.convertDimensions);
            if (xz == null) continue;

            Vec3 base = new Vec3(xz[0] + 0.5, w.y, xz[1] + 0.5);
            double distance = eye.distanceTo(base);
            if (config.renderDistance > 0 && distance > config.renderDistance) continue;
            if (config.hideNearbyDistance > 0 && distance < config.hideNearbyDistance) continue;

            Vec3 anchor = WaypointRenderer.anchor(eye, base).pos();
            if (!config.labelThroughBlocks) {
                var hit = mc.level.clip(new ClipContext(eye, base.add(0, 2.3, 0), ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE, mc.player));
                if (hit.getType() != HitResult.Type.MISS) continue;
            }

            Vec3 rel = anchor.subtract(eye);
            Vector4f clip = viewProjection.transform(new Vector4f((float) rel.x, (float) rel.y, (float) rel.z, 1f));
            if (clip.w <= 0.01f) continue; // behind the camera
            float sx = (clip.x / clip.w * 0.5f + 0.5f) * guiW;
            float sy = (1f - (clip.y / clip.w * 0.5f + 0.5f)) * guiH;
            if (sx < -20 || sx > guiW + 20 || sy < -20 || sy > guiH + 20) continue;

            float scale = Math.max(0.25f, Math.min(4f, config.iconScale));
            float size = 16f * scale;
            graphics.pose().pushMatrix();
            graphics.pose().translate(sx - size / 2f, sy - size - 8f * scale);
            graphics.pose().scale(scale, scale);
            graphics.item(stack, 0, 0);
            graphics.pose().popMatrix();
        }
    }
}
