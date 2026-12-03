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
            var picked = new java.util.concurrent.atomic.AtomicReference<String>();
            double[] cell = new double[2];
            context.runOnClient(mc -> mc.setScreenAndShow(new ItemPickerScreen(null, picked::set)));
            context.waitForScreen(ItemPickerScreen.class);
            context.takeScreenshot("1e-item-picker");
            // Real mouse click on the first grid cell (window pixels = gui coords * scale).
            context.runOnClient(mc -> {
                double s = mc.getWindow().getGuiScale();
                int left = mc.getWindow().getGuiScaledWidth() / 2 - 11 * 20 / 2;
                cell[0] = (left + 10) * s;
                cell[1] = (44 + 10) * s;
            });
            context.getInput().setCursorPos(cell[0], cell[1]);
            context.waitTicks(2);
            context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(3);
            if (picked.get() == null) {
                throw new AssertionError("clicking an item in the picker did nothing");
            }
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
            context.runOnClient(mc -> {
                var folder = WaypointStore.get().addFolder("Mining", "minecraft:overworld");
                var ws = WaypointStore.get().waypoints();
                for (Waypoint w : ws) {
                    if (w.name.equals("Mine") || w.name.equals("Furnace")) w.folderId = folder.id;
                    if (w.name.equals("Furnace")) w.visible = false;
                }
                WaypointStore.get().save();
            });
            context.runOnClient(mc -> mc.setScreenAndShow(new WaypointListScreen()));
            context.waitForScreen(WaypointListScreen.class);
            context.takeScreenshot("3-list");
            // Open the dimension dropdown with a click and pick "End".
            context.runOnClient(mc -> click(mc, mc.getWindow().getGuiScaledWidth() / 2 - 170 + 266 + 20, 34));
            context.waitForScreen(dev.leivur.openwaypoints.gui.DropdownScreen.class);
            context.waitTicks(2);
            context.takeScreenshot("3a-dimension-dropdown");
            context.runOnClient(mc -> click(mc, mc.getWindow().getGuiScaledWidth() / 2 - 170 + 266 + 20, 44 + 16 * 3 + 8));
            context.waitForScreen(WaypointListScreen.class);
            context.waitTicks(3);
            context.takeScreenshot("3a-list-end");
            // Folder manager.
            context.runOnClient(mc -> mc.setScreenAndShow(new dev.leivur.openwaypoints.gui.FolderManagerScreen(mc.gui.screen())));
            context.waitForScreen(dev.leivur.openwaypoints.gui.FolderManagerScreen.class);
            context.takeScreenshot("3d-folder-manager");
            context.runOnClient(mc -> mc.setScreenAndShow(new WaypointListScreen()));
            context.waitForScreen(WaypointListScreen.class);
            context.runOnClient(mc -> mc.setScreenAndShow(new dev.leivur.openwaypoints.gui.ConfirmDeleteScreen(
                    mc.gui.screen(), "Delete \"Home base\"?", () -> {})));
            context.waitForScreen(dev.leivur.openwaypoints.gui.ConfirmDeleteScreen.class);
            context.takeScreenshot("3b-confirm");

            context.runOnClient(mc -> mc.setScreenAndShow(new WaypointEditScreen(mc.gui.screen(),
                    OpenWaypointsClient.createHere("New"), true)));
            context.waitForScreen(WaypointEditScreen.class);
            context.takeScreenshot("4-edit");

            // Click through the screens by calling the real mouseClicked handlers on the render thread.
            context.runOnClient(mc -> {
                int l = mc.getWindow().getGuiScaledWidth() / 2 - 100;
                int t = Math.max(22, mc.getWindow().getGuiScaledHeight() / 2 - 106);
                var ev = new net.minecraft.client.input.MouseButtonEvent(l + 49, t + 162,
                        new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0));
                mc.gui.screen().mouseClicked(ev, false);
                mc.gui.screen().mouseReleased(ev);
            });
            context.waitForScreen(ItemPickerScreen.class);
            context.takeScreenshot("4b-picker-from-editor");
            context.runOnClient(mc -> {
                int l = mc.getWindow().getGuiScaledWidth() / 2 - 11 * 20 / 2;
                var ev = new net.minecraft.client.input.MouseButtonEvent(l + 10, 44 + 10,
                        new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0));
                mc.gui.screen().mouseClicked(ev, false);
                mc.gui.screen().mouseReleased(ev);
            });
            context.waitForScreen(WaypointEditScreen.class);
            context.waitTicks(3);
            context.takeScreenshot("4c-editor-after-pick");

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

    private static void click(net.minecraft.client.Minecraft mc, double x, double y) {
        var ev = new net.minecraft.client.input.MouseButtonEvent(x, y, new net.minecraft.client.input.MouseButtonInfo(
                com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0));
        mc.gui.screen().mouseClicked(ev, false);
        mc.gui.screen().mouseReleased(ev);
    }
}
