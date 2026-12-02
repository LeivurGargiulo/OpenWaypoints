package dev.leivur.openwaypoints.gui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Searchable, paged grid of every item and block; click one to pick it as a waypoint icon. */
public class ItemPickerScreen extends Screen {
    private static final int CELL = 20;
    private static final int COLS = 11;

    private final Screen parent;
    private final Consumer<String> onPick;
    private final List<Item> all = new ArrayList<>();
    private final List<Item> shown = new ArrayList<>();
    private EditBox search;
    private int page;
    private int rows;
    private int gridLeft;
    private int gridTop;

    public ItemPickerScreen(Screen parent, Consumer<String> onPick) {
        super(Component.literal("Pick an item or block"));
        this.parent = parent;
        this.onPick = onPick;
        for (Item item : BuiltInRegistries.ITEM) {
            if (item != Items.AIR) this.all.add(item);
        }
    }

    @Override
    protected void init() {
        this.gridLeft = this.width / 2 - COLS * CELL / 2;
        this.gridTop = 44;
        this.rows = Math.max(1, (this.height - this.gridTop - 34) / CELL);

        this.search = new EditBox(this.font, this.width / 2 - 100, 20, 200, 18, Component.literal("Search"));
        this.search.setHint(Component.literal("Search..."));
        this.search.setResponder(s -> {
            this.page = 0;
            refilter();
        });
        this.addRenderableWidget(this.search);
        this.setInitialFocus(this.search);

        int by = this.height - 26;
        this.addRenderableWidget(Button.builder(Component.literal("<"), b -> this.page = Math.max(0, this.page - 1))
                .bounds(this.width / 2 - 104, by, 20, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal(">"), b -> this.page = Math.min(pages() - 1, this.page + 1))
                .bounds(this.width / 2 - 80, by, 20, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> onClose())
                .bounds(this.width / 2 + 4, by, 100, 20).build());
        refilter();
    }

    private void refilter() {
        String q = this.search.getValue().trim().toLowerCase();
        this.shown.clear();
        for (Item item : this.all) {
            if (q.isEmpty() || BuiltInRegistries.ITEM.getKey(item).getPath().contains(q.replace(' ', '_'))
                    || item.getName(new ItemStack(item)).getString().toLowerCase().contains(q)) {
                this.shown.add(item);
            }
        }
    }

    private int perPage() {
        return COLS * this.rows;
    }

    private int pages() {
        return Math.max(1, (this.shown.size() + perPage() - 1) / perPage());
    }

    private Item itemAt(double mx, double my) {
        int cx = (int) Math.floor((mx - this.gridLeft) / CELL);
        int cy = (int) Math.floor((my - this.gridTop) / CELL);
        if (cx < 0 || cx >= COLS || cy < 0 || cy >= this.rows) return null;
        int index = this.page * perPage() + cy * COLS + cx;
        return index < this.shown.size() ? this.shown.get(index) : null;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            Item item = itemAt(event.x(), event.y());
            if (item != null) {
                this.onPick.accept(BuiltInRegistries.ITEM.getKey(item).toString());
                this.minecraft.setScreenAndShow(this.parent);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        this.page = Math.max(0, Math.min(pages() - 1, this.page - (int) Math.signum(sy)));
        return true;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(this.font, this.title, this.width / 2, 6, 0xFFFFFFFF);
        int from = this.page * perPage();
        Item hovered = itemAt(mouseX, mouseY);
        for (int i = 0; i < perPage() && from + i < this.shown.size(); i++) {
            int x = this.gridLeft + (i % COLS) * CELL;
            int y = this.gridTop + (i / COLS) * CELL;
            Item item = this.shown.get(from + i);
            if (item == hovered) graphics.fill(x, y, x + CELL, y + CELL, 0x80FFFFFF);
            graphics.item(new ItemStack(item), x + 2, y + 2);
        }
        String info = hovered != null ? hovered.getName(new ItemStack(hovered)).getString()
                : this.shown.size() + " items";
        graphics.text(this.font, info, this.width / 2 - 56, this.height - 21, 0xFFCCCCCC);
        graphics.text(this.font, (this.page + 1) + "/" + pages(), this.width / 2 + 110, this.height - 21, 0xFFAAAAAA);
    }

    @Override
    public void onClose() {
        this.minecraft.setScreenAndShow(this.parent);
    }
}
