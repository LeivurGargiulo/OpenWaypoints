package dev.leivur.openwaypoints.gui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Consumer;

/**
 * A dropdown list drawn over its parent screen (the parent is rendered underneath, unchanged). Click an entry to pick
 * it, click anywhere else or press Escape to close.
 */
public class DropdownScreen<T> extends Screen {
    public record Option<T>(Component label, T value) {
    }

    private static final int ROW = 16;

    private final Screen parent;
    private int x;
    private final int anchorY;
    private int boxWidth;
    private final List<Option<T>> options;
    private final T selected;
    private final Consumer<T> onSelect;
    private int top;
    private int visibleRows;
    private int scroll;

    /** {@code (x, y, width)} describe the button that opened the dropdown; the list opens below it (or above). */
    public DropdownScreen(Screen parent, int x, int y, int width, List<Option<T>> options, T selected, Consumer<T> onSelect) {
        super(Component.empty());
        this.parent = parent;
        this.x = x;
        this.anchorY = y;
        this.boxWidth = width;
        this.options = options;
        this.selected = selected;
        this.onSelect = onSelect;
    }

    @Override
    protected void init() {
        for (Option<T> option : this.options) {
            this.boxWidth = Math.max(this.boxWidth, this.font.width(option.label()) + 12);
        }
        this.x = Math.max(2, Math.min(this.x, this.width - this.boxWidth - 2)); // keep the box on screen
        int maxRows = Math.max(1, (this.height - 8) / ROW);
        this.visibleRows = Math.min(this.options.size(), maxRows);
        int below = this.height - (this.anchorY + 20) - 4;
        if (this.visibleRows * ROW <= below) {
            this.top = this.anchorY + 20;
        } else if (this.visibleRows * ROW <= this.anchorY - 4) {
            this.top = this.anchorY - this.visibleRows * ROW;
        } else {
            this.top = Math.max(4, this.height - 4 - this.visibleRows * ROW);
        }
    }

    private int indexAt(double mx, double my) {
        if (mx < this.x || mx >= this.x + this.boxWidth || my < this.top || my >= this.top + this.visibleRows * ROW) return -1;
        int index = this.scroll + (int) ((my - this.top) / ROW);
        return index < this.options.size() ? index : -1;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // The parent draws its own background.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.parent.extractRenderState(graphics, -1, -1, partialTick);
        graphics.fill(0, 0, this.width, this.height, 0x66000000);
        graphics.fill(this.x - 1, this.top - 1, this.x + this.boxWidth + 1, this.top + this.visibleRows * ROW + 1, 0xFFFFFFFF);
        graphics.fill(this.x, this.top, this.x + this.boxWidth, this.top + this.visibleRows * ROW, 0xFF101010);
        int hover = indexAt(mouseX, mouseY);
        for (int row = 0; row < this.visibleRows; row++) {
            int index = this.scroll + row;
            if (index >= this.options.size()) break;
            Option<T> option = this.options.get(index);
            int y = this.top + row * ROW;
            if (index == hover) graphics.fill(this.x, y, this.x + this.boxWidth, y + ROW, 0xFF404060);
            else if (option.value().equals(this.selected)) graphics.fill(this.x, y, this.x + this.boxWidth, y + ROW, 0xFF2A2A2A);
            graphics.text(this.font, option.label(), this.x + 4, y + 4, 0xFFFFFFFF);
        }
        if (this.options.size() > this.visibleRows) {
            graphics.text(this.font, "▼", this.x + this.boxWidth - 10, this.top + this.visibleRows * ROW - 11, 0xFF888888);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            int index = indexAt(event.x(), event.y());
            // Apply the choice first: showing the parent rebuilds its widgets from the state the callback changes.
            if (index >= 0) this.onSelect.accept(this.options.get(index).value());
            this.minecraft.setScreenAndShow(this.parent);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        int max = Math.max(0, this.options.size() - this.visibleRows);
        this.scroll = Math.max(0, Math.min(max, this.scroll - (int) Math.signum(sy)));
        return true;
    }

    @Override
    public void onClose() {
        this.minecraft.setScreenAndShow(this.parent);
    }
}
