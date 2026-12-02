package dev.leivur.openwaypoints.gametest;

import dev.leivur.openwaypoints.OpenWaypointsClient;
import dev.leivur.openwaypoints.data.Waypoint;
import dev.leivur.openwaypoints.data.WaypointStore;
import dev.leivur.openwaypoints.data.ModConfig;
import dev.leivur.openwaypoints.gui.ItemPickerScreen;
import dev.leivur.openwaypoints.gui.OptionsScreen;
import dev.leivur.openwaypoints.gui.WaypointEditScreen;
import dev.leivur.openwaypoints.gui.WaypointListScreen;
import dev.leivur.openwaypoints.share.ChatShare;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

public class WaypointGameTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.waitTicks(40);

            context.runOnClient(mc -> {
                Waypoint a = OpenWaypointsClient.createHere("Home base");
                a.x += 8;
                a.z += 20;
                a.color = 0x55FF55;
                a.icon = "★";
                WaypointStore.get().add(a);
                Waypoint b = OpenWaypointsClient.createHere("Mine");
                b.x -= 30;
                b.z += 5;
                b.color = 0xFF5555;
                WaypointStore.get().add(b);
            });
            context.waitTicks(10);
            context.takeScreenshot("1-world-with-waypoints");

            // Item icons in the world, then through-blocks switches.
            context.runOnClient(mc -> {
                Waypoint c = OpenWaypointsClient.createHere("Diamond stash");
                c.x += 3;
                c.z += 12;
                c.color = 0x55FFFF;
                c.item = "minecraft:diamond";
                WaypointStore.get().add(c);
                Waypoint d = OpenWaypointsClient.createHere("Furnace");
                d.x -= 6;
                d.z += 14;
                d.color = 0xFFAA00;
                d.item = "minecraft:furnace";
                WaypointStore.get().add(d);
            });
            context.waitTicks(10);
            context.takeScreenshot("1b-item-icons");

            context.runOnClient(mc -> mc.player.setYRot(mc.player.getYRot() + 6f));
            context.waitTicks(3);
            context.takeScreenshot("1a-yaw-shifted");
            context.runOnClient(mc -> mc.player.setYRot(mc.player.getYRot() - 6f));
            context.waitTicks(3);
            for (var level : ModConfig.Boldness.values()) {
                context.runOnClient(mc -> ModConfig.get().textBoldness = level);
                context.waitTicks(3);
                context.takeScreenshot("1b-" + level.name().toLowerCase());
            }
            context.runOnClient(mc -> {
                ModConfig.get().textBoldness = ModConfig.Boldness.NORMAL;
                ModConfig.get().showDistance = false;
                ModConfig.get().iconScale = 2.0f;
            });
            context.waitTicks(3);
            context.takeScreenshot("1b-nodist-bigicon");
            context.runOnClient(mc -> {
                ModConfig.get().showDistance = true;
                ModConfig.get().iconScale = 1.0f;
                if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            });
            context.waitTicks(3);
            context.takeScreenshot("1b-f1-hidden");
            context.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
            context.waitTicks(3);
            context.runOnClient(mc -> {
                ModConfig.get().showCoordsInLabel = true;
                ModConfig.get().hideNearbyDistance = 15;
            });
            context.waitTicks(5);
            context.takeScreenshot("1c-options-applied");
            context.runOnClient(mc -> {
                ModConfig.get().showCoordsInLabel = false;
                ModConfig.get().hideNearbyDistance = 0;
            });

            context.runOnClient(mc -> mc.setScreenAndShow(new OptionsScreen(null)));
            context.waitForScreen(OptionsScreen.class);
            context.takeScreenshot("1d-options");
            context.runOnClient(mc -> mc.setScreenAndShow(new ItemPickerScreen(null, id -> {})));
            context.waitForScreen(ItemPickerScreen.class);
            context.takeScreenshot("1e-item-picker");
            context.runOnClient(mc -> mc.setScreenAndShow(null));
            context.waitTicks(3);

            // Chat share: simulate receiving a token and see the clickable offer.
            context.runOnClient(mc -> {
                Waypoint shared = new Waypoint("Shared spot", 100, 70, 100, "minecraft:overworld");
                ChatShare.offer(shared, ChatShare.encode(shared));
            });
            context.waitTicks(5);
            context.takeScreenshot("2-chat-offer");

            // A waypoint in another dimension must not show up here.
            context.runOnClient(mc -> {
                Waypoint far = new Waypoint("Elsewhere in the End", 5, 70, 5, "minecraft:the_end");
                WaypointStore.get().add(far);
            });
            context.runOnClient(mc -> mc.setScreenAndShow(new WaypointListScreen()));
            context.waitForScreen(WaypointListScreen.class);
            context.takeScreenshot("3-list");
            context.runOnClient(mc -> mc.setScreenAndShow(new dev.leivur.openwaypoints.gui.ConfirmDeleteScreen(
                    mc.gui.screen(), "Delete \"Home base\"?", () -> {})));
            context.waitForScreen(dev.leivur.openwaypoints.gui.ConfirmDeleteScreen.class);
            context.takeScreenshot("3b-confirm");

            context.runOnClient(mc -> mc.setScreenAndShow(new WaypointEditScreen(mc.gui.screen(),
                    OpenWaypointsClient.createHere("New"), true)));
            context.waitForScreen(WaypointEditScreen.class);
            context.takeScreenshot("4-edit");

            context.runOnClient(mc -> mc.setScreenAndShow(null));
            context.waitTicks(5);

            // The clickable "[+ Add]" runs this command.
            context.runOnClient(mc -> mc.getConnection().sendCommand("openwaypoints addshared "
                    + ChatShare.encode(new Waypoint("Shared spot", 100, 70, 100, "minecraft:overworld"))));
            context.waitTicks(5);
            if (WaypointStore.get().waypoints().size() != 6) {
                throw new AssertionError("addshared failed, have " + WaypointStore.get().waypoints().size());
            }
            // Sharing again must not duplicate.
            context.runOnClient(mc -> mc.getConnection().sendCommand("wp addshared "
                    + ChatShare.encode(new Waypoint("Shared spot", 100, 70, 100, "minecraft:overworld"))));
            context.waitTicks(5);
            if (WaypointStore.get().waypoints().size() != 6) {
                throw new AssertionError("duplicate added");
            }
            context.runOnClient(mc -> mc.getConnection().sendCommand("openwaypoints add Cmd spot"));
            context.waitTicks(5);
            if (WaypointStore.get().findByName("Cmd spot").isEmpty()) {
                throw new AssertionError("add command failed");
            }
            context.runOnClient(mc -> mc.getConnection().sendCommand("openwaypoints addat 120 64 -300 Far away"));
            context.waitTicks(5);
            var far = WaypointStore.get().findByName("Far away");
            if (far.isEmpty() || far.get().x != 120 || far.get().y != 64 || far.get().z != -300) {
                throw new AssertionError("addat command failed");
            }
            context.runOnClient(mc -> mc.setScreenAndShow(new dev.leivur.openwaypoints.gui.WaypointListScreen()));
            context.waitForScreen(dev.leivur.openwaypoints.gui.WaypointListScreen.class);
            context.takeScreenshot("3c-list-final");
            context.runOnClient(mc -> mc.setScreenAndShow(null));
            context.waitTicks(3);
            context.runOnClient(mc -> mc.getConnection().sendCommand("openwaypoints export"));
            context.waitTicks(5);
            context.runOnClient(mc -> mc.getConnection().sendCommand("openwaypoints remove Cmd spot"));
            context.waitTicks(5);
            if (WaypointStore.get().findByName("Cmd spot").isPresent()) {
                throw new AssertionError("remove command failed");
            }
            context.takeScreenshot("5-final");
        }
    }
}
