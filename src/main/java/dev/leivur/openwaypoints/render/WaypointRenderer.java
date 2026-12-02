package dev.leivur.openwaypoints.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.leivur.openwaypoints.data.Dimensions;
import dev.leivur.openwaypoints.data.Format;
import dev.leivur.openwaypoints.data.ModConfig;
import dev.leivur.openwaypoints.data.Waypoint;
import dev.leivur.openwaypoints.data.WaypointStore;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3fc;

import java.util.Optional;

/** Draws beam, block outline, floating label and item icon. */
public final class WaypointRenderer {
    private static final double MAX_LABEL_DISTANCE = 40.0;

    private WaypointRenderer() {
    }

    public static ItemStack stackFor(Waypoint w) {
        if (w.item == null) {
            return ItemStack.EMPTY;
        }
        Identifier id = Identifier.tryParse(w.item);
        if (id == null) {
            return ItemStack.EMPTY;
        }
        Optional<ItemStack> stack = BuiltInRegistries.ITEM.getOptional(id).map(ItemStack::new);
        return stack.orElse(ItemStack.EMPTY);
    }

    public static void render(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !WaypointStore.get().isLoaded()) {
            return;
        }
        ModConfig config = ModConfig.get();
        String dimension = mc.level.dimension().identifier().toString();
        Camera camera = mc.gameRenderer.mainCamera();
        Vec3 eye = camera.position();

        try (var ignored = context.levelRenderer().collectPerFrameRenderThreadGizmos()) {
            for (Waypoint w : WaypointStore.get().waypoints()) {
                if (!w.visible) continue;
                int[] xz = Dimensions.project(w, dimension);
                if (xz == null) continue;

                Vec3 base = new Vec3(xz[0] + 0.5, w.y, xz[1] + 0.5);
                double distance = eye.distanceTo(base);
                if (config.renderDistance > 0 && distance > config.renderDistance) continue;
                if (config.hideNearbyDistance > 0 && distance < config.hideNearbyDistance) continue;

                int argb = 0xFF000000 | w.color;
                if (config.showBlockOutline) {
                    GizmoProperties outline = Gizmos.cuboid(new BlockPos(xz[0], w.y, xz[1]), GizmoStyle.stroke(argb, 2.0f));
                    if (config.outlineThroughBlocks) outline.setAlwaysOnTop();
                }
                if (config.showBeam) {
                    Gizmos.line(base, base.add(0, 320, 0), argb, 3.0f);
                }

                // Keep label and icon at a readable size by pulling them towards the camera when far away.
                Vec3 toWp = base.add(0, 2.3, 0).subtract(eye);
                double length = toWp.length();
                double shown = Math.min(length, MAX_LABEL_DISTANCE);
                Vec3 pos = length > 0 ? eye.add(toWp.scale(shown / length)) : base;
                float scale = (float) (config.labelScale * Math.max(0.6, shown / 10.0));

                ItemStack stack = config.showIcon ? stackFor(w) : ItemStack.EMPTY;
                if (config.showLabel) {
                    StringBuilder text = new StringBuilder();
                    if (config.showIcon && stack.isEmpty()) text.append(w.icon).append(' ');
                    text.append(w.name).append(" · ").append(Format.distance(distance, config.distanceFormat));
                    if (config.showCoordsInLabel) text.append(" (").append(xz[0]).append(", ").append(w.y).append(", ")
                            .append(xz[1]).append(')');
                    GizmoProperties label = Gizmos.billboardText(text.toString(), pos,
                            TextGizmo.Style.forColorAndCentered(argb).withScale(scale));
                    if (config.labelThroughBlocks) label.setAlwaysOnTop();
                }
                if (!stack.isEmpty()) {
                    renderItem(context, mc, camera, stack, pos, scale);
                }
            }
        }
    }

    /** Floating, camera-facing item above the label. */
    private static void renderItem(LevelRenderContext context, Minecraft mc, Camera camera, ItemStack stack, Vec3 labelPos, float scale) {
        ItemStackRenderState state = new ItemStackRenderState();
        mc.getItemModelResolver().updateForTopItem(state, stack, ItemDisplayContext.GUI, mc.level, mc.player, 0);
        if (state.isEmpty()) {
            return;
        }
        Vector3fc up = camera.upVector();
        float size = 1.1f * scale;
        Vec3 center = labelPos.add(up.x() * size * 0.8, up.y() * size * 0.8, up.z() * size * 0.8);
        Vec3 rel = center.subtract(camera.position());

        PoseStack pose = context.poseStack();
        pose.pushPose();
        pose.translate(rel.x, rel.y, rel.z);
        pose.mulPose(new Matrix4f().rotation(camera.rotation()));
        pose.scale(size, size, size);
        state.submit(pose, context.submitNodeCollector(), 0xF000F0, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}
