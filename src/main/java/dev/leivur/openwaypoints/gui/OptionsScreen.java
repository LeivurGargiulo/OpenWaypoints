package dev.leivur.openwaypoints.gui;

import dev.leivur.openwaypoints.data.ModConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;

/** Options screen, opened from Mod Menu or from the waypoint list. */
public class OptionsScreen extends Screen {
    private final Screen parent;

    public OptionsScreen(Screen parent) {
        super(Component.literal("OpenWaypoints options"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        ModConfig c = ModConfig.get();
        int left = this.width / 2 - 155;
        int right = this.width / 2 + 5;
        int y = 32;
        int step = 24;

        toggle(left, y, "Beam", () -> c.showBeam, v -> c.showBeam = v);
        toggle(left, y + step, "Block outline", () -> c.showBlockOutline, v -> c.showBlockOutline = v);
        toggle(left, y + step * 2, "Label", () -> c.showLabel, v -> c.showLabel = v);
        toggle(left, y + step * 3, "Item/icon", () -> c.showIcon, v -> c.showIcon = v);
        toggle(left, y + step * 4, "Outline through blocks", () -> c.outlineThroughBlocks, v -> c.outlineThroughBlocks = v);
        toggle(left, y + step * 5, "Label through blocks", () -> c.labelThroughBlocks, v -> c.labelThroughBlocks = v);
        toggle(left, y + step * 6, "Coords in label", () -> c.showCoordsInLabel, v -> c.showCoordsInLabel = v);

        this.addRenderableWidget(Button.builder(Component.literal("Distance: " + c.distanceFormat), b -> {
            c.distanceFormat = c.distanceFormat == ModConfig.DistanceFormat.METERS
                    ? ModConfig.DistanceFormat.AUTO : ModConfig.DistanceFormat.METERS;
            b.setMessage(Component.literal("Distance: " + c.distanceFormat));
        }).bounds(right, y, 150, 20).build());
        slider(right, y + step, "Max distance", 0, 2000, 50, c.renderDistance,
                v -> v == 0 ? "Unlimited" : v + " blocks", v -> c.renderDistance = (int) v);
        slider(right, y + step * 2, "Label scale", 0.5, 3.0, 0.1, c.labelScale,
                v -> String.format("%.1fx", v), v -> c.labelScale = (float) v);
        slider(right, y + step * 3, "Hide closer than", 0, 64, 1, c.hideNearbyDistance,
                v -> v == 0 ? "Off" : v + " blocks", v -> c.hideNearbyDistance = (int) v);

        this.addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
                .bounds(this.width / 2 - 100, this.height - 28, 200, 20).build());
    }

    private void toggle(int x, int y, String label, BooleanSupplier get, Consumer<Boolean> set) {
        this.addRenderableWidget(Button.builder(text(label, get.getAsBoolean()), b -> {
            set.accept(!get.getAsBoolean());
            b.setMessage(text(label, get.getAsBoolean()));
        }).bounds(x, y, 150, 20).build());
    }

    private static Component text(String label, boolean on) {
        return Component.literal(label + ": " + (on ? "ON" : "OFF"));
    }

    private void slider(int x, int y, String label, double min, double max, double step, double current,
                        DoubleFunction<String> format, DoubleConsumer set) {
        this.addRenderableWidget(new ConfigSlider(x, y, label, min, max, step, current, format, set));
    }

    private static class ConfigSlider extends AbstractSliderButton {
        private final String label;
        private final double min;
        private final double max;
        private final double step;
        private final DoubleFunction<String> format;
        private final DoubleConsumer set;

        ConfigSlider(int x, int y, String label, double min, double max, double step, double current,
                     DoubleFunction<String> format, DoubleConsumer set) {
            super(x, y, 150, 20, Component.empty(), (current - min) / (max - min));
            this.label = label;
            this.min = min;
            this.max = max;
            this.step = step;
            this.format = format;
            this.set = set;
            updateMessage();
        }

        private double real() {
            double raw = this.min + this.value * (this.max - this.min);
            return Math.round(raw / this.step) * this.step;
        }

        @Override
        protected void updateMessage() {
            this.setMessage(Component.literal(this.label + ": " + this.format.apply(real())));
        }

        @Override
        protected void applyValue() {
            this.set.accept(real());
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(this.font, this.title, this.width / 2, 12, 0xFFFFFFFF);
    }

    @Override
    public void onClose() {
        ModConfig.save();
        this.minecraft.setScreenAndShow(this.parent);
    }
}
