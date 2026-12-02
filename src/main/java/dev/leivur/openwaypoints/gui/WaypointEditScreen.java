package dev.leivur.openwaypoints.gui;

import dev.leivur.openwaypoints.data.Folder;
import dev.leivur.openwaypoints.data.Waypoint;
import dev.leivur.openwaypoints.data.WaypointStore;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import dev.leivur.openwaypoints.render.WaypointRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.List;

/** Create/edit one waypoint: name, coordinates, color, icon, folder. */
public class WaypointEditScreen extends Screen {
    private final Screen parent;
    private final Waypoint waypoint;
    private final boolean isNew;
    private EditBox name;
    private EditBox x;
    private EditBox y;
    private EditBox z;
    private Button iconButton;
    private Button folderButton;
    private Button itemButton;

    public WaypointEditScreen(Screen parent, Waypoint waypoint, boolean isNew) {
        super(Component.literal(isNew ? "New waypoint" : "Edit waypoint"));
        this.parent = parent;
        this.waypoint = waypoint.copy();
        this.isNew = isNew;
    }

    @Override
    protected void init() {
        int left = this.width / 2 - 100;
        int top = this.height / 2 - 90;

        this.name = new EditBox(this.font, left, top, 200, 20, Component.literal("Name"));
        this.name.setMaxLength(32);
        this.name.setValue(this.waypoint.name);
        this.addRenderableWidget(this.name);
        this.setInitialFocus(this.name);

        this.x = coordBox(left, top + 40, this.waypoint.x);
        this.y = coordBox(left + 68, top + 40, this.waypoint.y);
        this.z = coordBox(left + 136, top + 40, this.waypoint.z);

        // Color swatches.
        int sw = 24;
        for (int i = 0; i < Waypoint.COLORS.length; i++) {
            int color = Waypoint.COLORS[i];
            this.addRenderableWidget(Button.builder(Component.literal("■").withStyle(Style.EMPTY.withColor(color)),
                    b -> this.waypoint.color = color).bounds(left + i * 25, top + 68, sw, 20).build());
        }

        this.iconButton = this.addRenderableWidget(Button.builder(Component.empty(), b -> {
            int i = indexOf(Waypoint.ICONS, this.waypoint.icon);
            this.waypoint.icon = Waypoint.ICONS[(i + 1) % Waypoint.ICONS.length];
            refreshLabels();
        }).bounds(left, top + 96, 98, 20).build());

        this.folderButton = this.addRenderableWidget(Button.builder(Component.empty(), b -> {
            List<String> ids = new ArrayList<>();
            ids.add(null);
            for (Folder f : WaypointStore.get().folders()) ids.add(f.id);
            int i = ids.indexOf(this.waypoint.folderId);
            this.waypoint.folderId = ids.get((i + 1) % ids.size());
            refreshLabels();
        }).bounds(left + 102, top + 96, 98, 20).build());

        this.itemButton = this.addRenderableWidget(Button.builder(Component.literal("Item icon..."),
                b -> this.minecraft.setScreenAndShow(new ItemPickerScreen(this, id -> this.waypoint.item = id)))
                .bounds(left, top + 124, 98, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Clear item"), b -> this.waypoint.item = null)
                .bounds(left + 102, top + 124, 98, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Save"), b -> save())
                .bounds(left, top + 152, 98, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> onClose())
                .bounds(left + 102, top + 152, 98, 20).build());
        refreshLabels();
    }

    private EditBox coordBox(int px, int py, int value) {
        EditBox box = new EditBox(this.font, px, py, 64, 20, Component.literal("coord"));
        box.setMaxLength(9);
        box.setValue(Integer.toString(value));
        this.addRenderableWidget(box);
        return box;
    }

    private void refreshLabels() {
        this.iconButton.setMessage(Component.literal("Icon: " + this.waypoint.icon));
        Folder f = WaypointStore.get().folder(this.waypoint.folderId);
        if (f == null) this.waypoint.folderId = null;
        this.folderButton.setMessage(Component.literal(f == null ? "No folder" : f.name));
    }

    private static int indexOf(String[] arr, String value) {
        for (int i = 0; i < arr.length; i++) if (arr[i].equals(value)) return i;
        return 0;
    }

    private static int parse(EditBox box, int fallback) {
        try {
            return Integer.parseInt(box.getValue().trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private void save() {
        String n = this.name.getValue().trim();
        this.waypoint.name = n.isEmpty() ? "Waypoint" : n;
        this.waypoint.x = parse(this.x, this.waypoint.x);
        this.waypoint.y = parse(this.y, this.waypoint.y);
        this.waypoint.z = parse(this.z, this.waypoint.z);
        if (this.isNew) {
            WaypointStore.get().add(this.waypoint);
        } else {
            WaypointStore.get().replace(this.waypoint);
        }
        this.minecraft.setScreenAndShow(this.parent);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        int left = this.width / 2 - 100;
        int top = this.height / 2 - 90;
        graphics.centeredText(this.font, this.title, this.width / 2, top - 18, 0xFFFFFFFF);
        graphics.text(this.font, "X", left + 2, top + 31, 0xFFAAAAAA);
        graphics.text(this.font, "Y", left + 70, top + 31, 0xFFAAAAAA);
        graphics.text(this.font, "Z", left + 138, top + 31, 0xFFAAAAAA);
        ItemStack icon = WaypointRenderer.stackFor(this.waypoint);
        if (!icon.isEmpty()) {
            graphics.item(icon, left + 204, top + 126);
        }
        // Mark the selected color.
        for (int i = 0; i < Waypoint.COLORS.length; i++) {
            if (Waypoint.COLORS[i] == this.waypoint.color) {
                graphics.fill(left + i * 25, top + 90, left + i * 25 + 24, top + 92, 0xFFFFFFFF);
            }
        }
    }

    @Override
    public void onClose() {
        this.minecraft.setScreenAndShow(this.parent);
    }
}
