package dev.leivur.openwaypoints;

import com.mojang.blaze3d.platform.InputConstants;
import dev.leivur.openwaypoints.command.WaypointCommands;
import dev.leivur.openwaypoints.data.Dimensions;
import dev.leivur.openwaypoints.data.ModConfig;
import dev.leivur.openwaypoints.data.Waypoint;
import dev.leivur.openwaypoints.data.WaypointStore;
import dev.leivur.openwaypoints.gui.WaypointListScreen;
import dev.leivur.openwaypoints.render.WaypointIconHud;
import dev.leivur.openwaypoints.render.WaypointRenderer;
import dev.leivur.openwaypoints.share.ChatShare;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.Locale;

public class OpenWaypointsClient implements ClientModInitializer {
    public static final String MOD_ID = "openwaypoints";

    private static KeyMapping openKey;
    private static KeyMapping quickAddKey;
    private static boolean openRequested;

    @Override
    public void onInitializeClient() {
        ModConfig.load();

        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
        openKey = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.openwaypoints.open", InputConstants.Type.KEYBOARD, InputConstants.KEY_B, category));
        quickAddKey = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.openwaypoints.quick_add", InputConstants.Type.KEYBOARD, InputConstants.KEY_N,
                        category));

        ClientTickEvents.END_CLIENT_TICK.register(OpenWaypointsClient::onTick);
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> WaypointStore.get().load(worldKey(client)));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> WaypointStore.get().unload());
        LevelRenderEvents.COLLECT_SUBMITS.register(WaypointRenderer::render);
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "icons"), WaypointIconHud::extract);
        ClientCommandRegistrationCallback.EVENT.register(
                (dispatcher, buildContext) -> WaypointCommands.register(dispatcher));

        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, timestamp) -> {
            Minecraft mc = Minecraft.getInstance();
            if (sender != null && mc.player != null && sender.id().equals(mc.player.getUUID())) {
                return;
            }
            offerIfShared(message.getString());
        });
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) offerIfShared(message.getString());
        });
    }

    private static void offerIfShared(String text) {
        String token = ChatShare.findToken(text);
        Waypoint w = token == null ? null : ChatShare.decode(token);
        if (w != null) {
            ChatShare.offer(w, token);
        }
    }

    /** Opens the list screen on the next tick (commands run while the chat screen is still closing). */
    public static void requestOpenScreen() {
        openRequested = true;
    }

    private static void onTick(Minecraft mc) {
        if (mc.player == null) {
            return;
        }
        if (openRequested) {
            openRequested = false;
            mc.setScreenAndShow(new WaypointListScreen());
        }
        while (openKey.consumeClick()) {
            if (mc.gui.screen() == null) mc.setScreenAndShow(new WaypointListScreen());
        }
        while (quickAddKey.consumeClick()) {
            if (mc.gui.screen() == null && WaypointStore.get().isLoaded()) {
                Waypoint w = createHere("Waypoint " + (WaypointStore.get().waypoints().size() + 1));
                WaypointStore.get().add(w);
                mc.player.sendSystemMessage(Component.literal("[OpenWaypoints] Saved " + w.name));
            }
        }
    }

    public static Waypoint createHere(String name) {
        Minecraft mc = Minecraft.getInstance();
        String dimension = mc.level != null ? mc.level.dimension().identifier().toString() : Dimensions.OVERWORLD;
        Waypoint w = new Waypoint(name, mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ(), dimension);
        w.color = Waypoint.COLORS[WaypointStore.get().waypoints().size() % Waypoint.COLORS.length];
        return w;
    }

    private static String worldKey(Minecraft mc) {
        String raw;
        if (mc.getSingleplayerServer() != null) {
            raw = "world_" + mc.getSingleplayerServer().getWorldData().getLevelName();
        } else if (mc.getCurrentServer() != null) {
            raw = "server_" + mc.getCurrentServer().ip;
        } else {
            raw = "unknown";
        }
        return sanitize(raw);
    }

    private static String sanitize(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_");
    }
}
