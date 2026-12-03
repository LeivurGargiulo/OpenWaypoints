package dev.leivur.openwaypoints.gui;

import dev.leivur.openwaypoints.data.Dimensions;
import dev.leivur.openwaypoints.data.Folder;
import dev.leivur.openwaypoints.data.ModConfig;
import dev.leivur.openwaypoints.data.Waypoint;
import dev.leivur.openwaypoints.data.WaypointStore;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.List;

/** Create, rename, recolour, reorder, hide/show, collapse and delete folders. Every folder belongs to one dimension. */
public class FolderManagerScreen extends Screen {
    static final String[] COLOR_NAMES = {"Red", "Orange", "Yellow", "Green", "Cyan", "Blue", "Magenta", "White"};
    private static final int ROW_H = 22;
    private static final int TOP = 52;
    private static String dimension = "here";
    private static int page = 0;

    private final Screen parent;
    private final List<Folder> shown = new ArrayList<>();
    private int perPage;

    public FolderManagerScreen(Screen parent) {
        super(Component.literal("Folders"));
        this.parent = parent;
    }

    private String currentDimension() {
        return this.minecraft.level != null ? this.minecraft.level.dimension().identifier().toString() : Dimensions.OVERWORLD;
    }

    private String targetDimension() {
        return switch (dimension) {
            case "here", "all" -> currentDimension();
            default -> dimension;
        };
    }

    @Override
    protected void init() {
        int left = this.width / 2 - 170;
        var dims = DimensionChoice.options(true);
        String label = DimensionChoice.label(dimension);
        this.addRenderableWidget(Button.builder(Component.literal(label + " ▼"), b -> this.minecraft.setScreenAndShow(
                new DropdownScreen<>(this, left, 24, 120, dims, dimension, v -> {
                    dimension = v;
                    page = 0;
                }))).bounds(left, 24, 120, 20).build());

        this.shown.clear();
        for (Folder f : WaypointStore.get().folders()) {
            if (dimension.equals("all") || f.dimension.equals(dimension.equals("here") ? currentDimension() : dimension)) {
                this.shown.add(f);
            }
        }
        this.perPage = Math.max(1, (this.height - TOP - 32) / ROW_H);
        int pages = Math.max(1, (this.shown.size() + this.perPage - 1) / this.perPage);
        page = Math.min(page, pages - 1);

        int from = page * this.perPage;
        int to = Math.min(this.shown.size(), from + this.perPage);
        int bx = left + 118;
        for (int i = from; i < to; i++) {
            Folder f = this.shown.get(i);
            int y = TOP + (i - from) * ROW_H;
            List<Waypoint> members = members(f);
            int x = bx;
            x = rowButton("Up", x, y, 22, b -> {
                WaypointStore.get().moveFolder(f, -1, this.shown);
                rebuildWidgets();
            });
            x = rowButton("Dn", x, y, 22, b -> {
                WaypointStore.get().moveFolder(f, 1, this.shown);
                rebuildWidgets();
            });
            x = rowButton("Rename", x, y, 44, b -> this.minecraft.setScreenAndShow(
                    new TextPromptScreen(this, "Folder name", f.name, name -> WaypointStore.get().renameFolder(f, name))));
            int cx = x;
            x = rowButton("Color", x, y, 34, b -> this.minecraft.setScreenAndShow(new DropdownScreen<>(this, cx, y, 90,
                    colorOptions(), f.color, c -> WaypointStore.get().setFolderColor(f, c)))); 
            boolean anyVisible = members.stream().anyMatch(w -> w.visible);
            x = rowButton(anyVisible ? "Hide" : "Show", x, y, 34, b -> {
                for (Waypoint w : members) w.visible = !anyVisible;
                WaypointStore.get().save();
                rebuildWidgets();
            });
            boolean collapsed = ModConfig.get().collapsedFolders.contains(f.id);
            x = rowButton(collapsed ? "Open" : "Fold", x, y, 30, b -> {
                var list = ModConfig.get().collapsedFolders;
                if (!list.remove(f.id)) list.add(f.id);
                ModConfig.save();
                rebuildWidgets();
            });
            rowButton("Del", x, y, 24, b -> this.minecraft.setScreenAndShow(new ConfirmDeleteScreen(this,
                    "Delete folder \"" + f.name + "\"? Its waypoints are kept.", () -> WaypointStore.get().deleteFolder(f))));
        }

        int by = this.height - 24;
        this.addRenderableWidget(Button.builder(Component.literal("<"), b -> {
            page = Math.max(0, page - 1);
            rebuildWidgets();
        }).bounds(left, by, 20, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal(">"), b -> {
            page = Math.min(pages - 1, page + 1);
            rebuildWidgets();
        }).bounds(left + 24, by, 20, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("+ New folder"), b -> this.minecraft.setScreenAndShow(
                new TextPromptScreen(this, "Folder name", "", name -> WaypointStore.get().addFolder(name, targetDimension()))))
                .bounds(left + 52, by, 100, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
                .bounds(left + 240, by, 100, 20).build());
    }

    private int rowButton(String text, int x, int y, int w, Button.OnPress action) {
        this.addRenderableWidget(Button.builder(Component.literal(text), action).bounds(x, y, w, 20).build());
        return x + w + 2;
    }

    static List<DropdownScreen.Option<Integer>> colorOptions() {
        List<DropdownScreen.Option<Integer>> out = new ArrayList<>();
        out.add(new DropdownScreen.Option<>(Component.literal("Default"), 0));
        for (int i = 0; i < Waypoint.COLORS.length; i++) {
            out.add(new DropdownScreen.Option<>(Component.literal("■ " + COLOR_NAMES[i % COLOR_NAMES.length])
                    .withStyle(Style.EMPTY.withColor(Waypoint.COLORS[i])), Waypoint.COLORS[i]));
        }
        return out;
    }

    private static List<Waypoint> members(Folder f) {
        return WaypointStore.get().waypoints().stream().filter(w -> f.id.equals(w.folderId)).toList();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        int left = this.width / 2 - 170;
        graphics.centeredText(this.font, this.title, this.width / 2, 8, 0xFFFFFFFF);
        int from = page * this.perPage;
        int to = Math.min(this.shown.size(), from + this.perPage);
        for (int i = from; i < to; i++) {
            Folder f = this.shown.get(i);
            int y = TOP + (i - from) * ROW_H;
            int color = f.color == 0 ? 0xFFFFFFFF : 0xFF000000 | f.color;
            graphics.text(this.font, f.name, left, y + 2, color);
            String info = members(f).size() + " waypoints";
            if (dimension.equals("all")) info += " [" + Dimensions.shortName(f.dimension) + "]";
            graphics.text(this.font, info, left, y + 12, 0xFFAAAAAA);
        }
        if (this.shown.isEmpty()) {
            graphics.centeredText(this.font, "No folders here. Press \"+ New folder\".", this.width / 2, TOP + 10, 0xFFAAAAAA);
        }
    }

    @Override
    public void onClose() {
        this.minecraft.setScreenAndShow(this.parent);
    }
}
