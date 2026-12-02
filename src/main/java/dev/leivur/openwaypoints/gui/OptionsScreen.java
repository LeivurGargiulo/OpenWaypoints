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
import java.util.function.DoubleUnaryOperator;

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
        slider(right, y + step, "Max distance", 50, c.renderDistance,
                t -> t * 5000, v -> v / 5000, v -> v == 0 ? "Unlimited" : (int) v + " blocks", v -> c.renderDistance = (int) v);
        // 1.0x sits in the middle of the slider; left half shrinks (down to 0.1x), right half grows (up to 4x).
        slider(right, y + step * 2, "Label scale", 0.05, c.labelScale,
                t -> t < 0.5 ? 0.1 + t / 0.5 * 0.9 : 1.0 + (t - 0.5) / 0.5 * 3.0,
                v -> v <= 1.0 ? (v - 0.1) / 0.9 * 0.5 : 0.5 + (v - 1.0) / 3.0 * 0.5,
                v -> String.format("%.2fx", v), v -> c.labelScale = (float) v);
        // Inverted: right end = Off, further left hides waypoints that are closer than a longer distance.
        slider(right, y + step * 3, "Hide closer than", 5, c.hideNearbyDistance,
                t -> (1.0 - t) * 500, v -> 1.0 - v / 500,
                v -> v == 0 ? "Off" : (int) v + " blocks", v -> c.hideNearbyDistance = (int) v);
        toggle(right, y + step * 4, "Convert dims x8", () -> c.convertDimensions, v -> c.convertDimensions = v);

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

    /** Slider with a custom mapping between the 0..1 handle position and the real value. */
    private void slider(int x, int y, String label, double step, double current, DoubleUnaryOperator toValue,
                        DoubleUnaryOperator toPos, DoubleFunction<String> format, DoubleConsumer set) {
        this.addRenderableWidget(new ConfigSlider(x, y, label, step, current, toValue, toPos, format, set));
    }

    private static class ConfigSlider extends AbstractSliderButton {
        private final String label;
        private final double step;
        private final DoubleUnaryOperator toValue;
        private final DoubleFunction<String> format;
        private final DoubleConsumer set;

        ConfigSlider(int x, int y, String label, double step, double current, DoubleUnaryOperator toValue,
                     DoubleUnaryOperator toPos, DoubleFunction<String> format, DoubleConsumer set) {
            super(x, y, 150, 20, Component.empty(), Math.max(0, Math.min(1, toPos.applyAsDouble(current))));
            this.label = label;
            this.step = step;
            this.toValue = toValue;
            this.format = format;
            this.set = set;
            updateMessage();
        }

        private double real() {
            double raw = this.toValue.applyAsDouble(this.value);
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
