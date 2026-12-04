package dev.leivur.openwaypoints.gui;

import dev.leivur.openwaypoints.data.ModConfig;
import dev.leivur.ui.config.ConfigBuilder;
import dev.leivur.ui.logic.SliderMapping;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Options screen, opened from Mod Menu or from the waypoint list. Built with LeivurUI. */
public final class OptionsScreen {
    private OptionsScreen() {
    }

    private static Component blocks(double v) {
        return Component.literal(v == 0 ? "Off" : (int) v + " blocks");
    }

    private static Component times(double v) {
        return Component.literal(String.format("%.2fx", v));
    }

    public static Screen create(Screen parent) {
        ModConfig c = ModConfig.get();
        return ConfigBuilder.create("OpenWaypoints options")
                .onSave(ModConfig::save)
                .section("In the world")
                .toggle("Beam", () -> c.showBeam, v -> c.showBeam = v, true)
                .toggle("Block outline", () -> c.showBlockOutline, v -> c.showBlockOutline = v, true)
                .toggle("Name label", () -> c.showLabel, v -> c.showLabel = v, true)
                .toggle("Icon or item", () -> c.showIcon, v -> c.showIcon = v, true)
                .toggle("Show distance in label", () -> c.showDistance, v -> c.showDistance = v, true)
                .toggle("Show coordinates in label", () -> c.showCoordsInLabel, v -> c.showCoordsInLabel = v, false)
                .toggle("See outline through blocks", () -> c.outlineThroughBlocks, v -> c.outlineThroughBlocks = v, true)
                .toggle("See label through blocks", () -> c.labelThroughBlocks, v -> c.labelThroughBlocks = v, true)
                .toggle("See icon through blocks", () -> c.iconThroughBlocks, v -> c.iconThroughBlocks = v, false)
                .section("Size and style")
                .slider("Text size", SliderMapping.centered(0.1, 1.0, 4.0, 0.05), () -> c.labelScale,
                        v -> c.labelScale = (float) v, 1.0, OptionsScreen::times)
                .slider("Icon size", SliderMapping.centered(0.1, 1.0, 4.0, 0.05), () -> c.iconScale,
                        v -> c.iconScale = (float) v, 1.0, OptionsScreen::times)
                .choice("Text style", List.of(ModConfig.Boldness.values()), () -> c.textBoldness, v -> c.textBoldness = v,
                        ModConfig.Boldness.NORMAL, b -> Component.literal(switch (b) {
                            case NORMAL -> "Normal";
                            case BOLD -> "Bold";
                            case EXTRA -> "Extra bold";
                        }))
                .choice("Distance units", List.of(ModConfig.DistanceFormat.values()), () -> c.distanceFormat,
                        v -> c.distanceFormat = v, ModConfig.DistanceFormat.METERS, f -> Component.literal(f == ModConfig.DistanceFormat.METERS ? "Meters" : "Auto (m or km)"))
                .section("Hide by distance")
                .slider("Hide waypoints farther than", SliderMapping.linear(0, 10000, 100), () -> c.renderDistance,
                        v -> c.renderDistance = (int) v, 0, OptionsScreen::blocks)
                // Inverted: the right end is Off; further left hides waypoints closer than a longer distance.
                .slider("Hide waypoints closer than", SliderMapping.inverted(0, 500, 5), () -> c.hideNearbyDistance,
                        v -> c.hideNearbyDistance = (int) v, 0, OptionsScreen::blocks)
                .section("Dimensions")
                .toggle("Show Overworld and Nether waypoints in each other (x8)", () -> c.convertDimensions, v -> c.convertDimensions = v, false)
                .build(parent);
    }
}
