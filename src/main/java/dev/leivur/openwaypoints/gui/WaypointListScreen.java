package dev.leivur.openwaypoints.gui;

import dev.leivur.openwaypoints.OpenWaypointsClient;
import dev.leivur.openwaypoints.command.WaypointCommands;
import dev.leivur.openwaypoints.data.CoordParser;
import dev.leivur.openwaypoints.data.Dimensions;
import dev.leivur.openwaypoints.data.Folder;
import dev.leivur.openwaypoints.data.ModConfig;
import dev.leivur.openwaypoints.data.Waypoint;
import dev.leivur.openwaypoints.data.WaypointStore;
import dev.leivur.openwaypoints.share.ChatShare;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import dev.leivur.openwaypoints.render.WaypointRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/** Main screen: searchable, sortable, folder-filtered waypoint list with paging. */
public class WaypointListScreen extends Screen {
    private enum Sort {
        NAME("Name"), DISTANCE("Distance"), DATE("Newest");

        final String label;

        Sort(String label) {
            this.label = label;
        }
    }

    private static final int ROW_H = 22;
    private static final int LIST_TOP = 52;

    // Kept between openings so the screen feels persistent.
    private static String search = "";
    private static Sort sort = Sort.NAME;
    /** null = all, "" = no folder, otherwise a folder id. */
    private static String folderFilter = null;
    private static int page = 0;
    /** false = only the current dimension (default). */
    private static boolean allDimensions = false;

    private EditBox searchBox;
    private final List<Waypoint> shown = new ArrayList<>();
    private int perPage;

    public WaypointListScreen() {
        super(Component.literal("Waypoints"));
    }

    @Override
    protected void init() {
        int left = this.width / 2 - 170;

        this.searchBox = new EditBox(this.font, left, 24, 100, 20, Component.literal("Search"));
        this.searchBox.setHint(Component.literal("Search..."));
        this.searchBox.setValue(search);
        this.searchBox.setResponder(s -> {
            search = s;
            page = 0;
            rebuild();
        });
        this.addRenderableWidget(this.searchBox);

        this.addRenderableWidget(Button.builder(Component.literal("Sort: " + sort.label), b -> {
            sort = Sort.values()[(sort.ordinal() + 1) % Sort.values().length];
            rebuild();
        }).bounds(left + 104, 24, 80, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal(folderLabel()), b -> {
            List<String> options = new ArrayList<>();
            options.add(null);
            options.add("");
            for (Folder f : WaypointStore.get().folders()) options.add(f.id);
            int i = options.indexOf(folderFilter);
            folderFilter = options.get((i + 1) % options.size());
            page = 0;
            rebuild();
        }).bounds(left + 188, 24, 74, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal(allDimensions ? "All dims" : "Here"), b -> {
            allDimensions = !allDimensions;
            page = 0;
            rebuild();
        }).bounds(left + 266, 24, 74, 20).build());

        this.perPage = Math.max(1, (this.height - LIST_TOP - 52) / ROW_H);
        this.shown.clear();
        this.shown.addAll(filtered());
        int pages = Math.max(1, (this.shown.size() + this.perPage - 1) / this.perPage);
        page = Math.min(page, pages - 1);

        int from = page * this.perPage;
        int to = Math.min(this.shown.size(), from + this.perPage);
        for (int i = from; i < to; i++) {
            Waypoint w = this.shown.get(i);
            int y = LIST_TOP + (i - from) * ROW_H;
            int bx = left + 340 - 134;
            this.addRenderableWidget(Button.builder(Component.literal(w.visible ? "Hide" : "Show"), b -> {
                w.visible = !w.visible;
                WaypointStore.get().save();
                rebuild();
            }).bounds(bx, y, 34, 20).build());
            this.addRenderableWidget(Button.builder(Component.literal("Edit"),
                    b -> this.minecraft.setScreenAndShow(new WaypointEditScreen(this, w, false))).bounds(bx + 36, y, 32, 20).build());
            this.addRenderableWidget(Button.builder(Component.literal("Share"), b -> {
                ChatShare.send(w, null);
                this.onClose();
            }).bounds(bx + 70, y, 38, 20).build());
            this.addRenderableWidget(Button.builder(Component.literal("X"), b -> this.minecraft.setScreenAndShow(
                    new ConfirmDeleteScreen(this, "Delete \"" + w.name + "\"?", () -> WaypointStore.get().remove(w))))
                    .bounds(bx + 110, y, 20, 20).build());
        }

        int by = this.height - 44;
        this.addRenderableWidget(Button.builder(Component.literal("<"), b -> {
            page = Math.max(0, page - 1);
            rebuild();
        }).bounds(left, by, 20, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal(">"), b -> {
            page = Math.min(pages - 1, page + 1);
            rebuild();
        }).bounds(left + 24, by, 20, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Here"), b -> this.minecraft.setScreenAndShow(
                new WaypointEditScreen(this, OpenWaypointsClient.createHere("Waypoint"), true)))
                .bounds(left + 48, by, 46, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("At coords"), b -> {
            Waypoint w = OpenWaypointsClient.createHere("Waypoint");
            // Start from the clipboard if it holds coordinates (e.g. F3+C), otherwise from the player's position.
            CoordParser.Result r = CoordParser.parse(this.minecraft.keyboardHandler.getClipboard());
            if (r != null) {
                w.x = r.x();
                w.y = r.y();
                w.z = r.z();
                if (r.dimension() != null) w.dimension = r.dimension();
            }
            this.minecraft.setScreenAndShow(new WaypointEditScreen(this, w, true));
        }).bounds(left + 98, by, 64, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("+ Folder"), b -> this.minecraft.setScreenAndShow(
                new TextPromptScreen(this, "Folder name", "", name -> WaypointStore.get().addFolder(name))))
                .bounds(left + 166, by, 56, 20).build());
        Button delFolder = this.addRenderableWidget(Button.builder(Component.literal("- Folder"), b -> {
            Folder f = WaypointStore.get().folder(folderFilter);
            if (f != null) {
                this.minecraft.setScreenAndShow(new ConfirmDeleteScreen(this,
                        "Delete folder \"" + f.name + "\"? Its waypoints are kept.", () -> {
                    WaypointStore.get().deleteFolder(f);
                    folderFilter = null;
                }));
            }
        }).bounds(left + 226, by, 56, 20).build());
        delFolder.active = WaypointStore.get().folder(folderFilter) != null;

        int by2 = this.height - 22;
        this.addRenderableWidget(Button.builder(Component.literal("Export"), b -> export())
                .bounds(left, by2, 50, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Import"), b -> importAll())
                .bounds(left + 54, by2, 50, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Show all"), b -> setAllVisible(true))
                .bounds(left + 108, by2, 58, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Hide all"), b -> setAllVisible(false))
                .bounds(left + 170, by2, 58, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Options"),
                b -> this.minecraft.setScreenAndShow(new OptionsScreen(this))).bounds(left + 232, by2, 58, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Done"), b -> this.onClose())
                .bounds(left + 294, by2, 46, 20).build());
    }

    /** Shows or hides everything the current filters match (search, folder, dimension). */
    private void setAllVisible(boolean visible) {
        for (Waypoint w : this.shown) w.visible = visible;
        WaypointStore.get().save();
        rebuild();
    }

    private void rebuild() {
        // Re-init keeps typed search text via the static field.
        this.rebuildWidgets();
    }

    private String folderLabel() {
        if (folderFilter == null) return "All";
        if (folderFilter.isEmpty()) return "No folder";
        Folder f = WaypointStore.get().folder(folderFilter);
        return f == null ? "All" : f.name;
    }

    private List<Waypoint> filtered() {
        String q = search.toLowerCase();
        List<Waypoint> out = new ArrayList<>();
        for (Waypoint w : WaypointStore.get().waypoints()) {
            if (!q.isEmpty() && !w.name.toLowerCase().contains(q)) continue;
            if (!allDimensions && Dimensions.project(w, currentDimension(), ModConfig.get().convertDimensions) == null) continue;
            if (folderFilter != null) {
                if (folderFilter.isEmpty() ? w.folderId != null : !folderFilter.equals(w.folderId)) continue;
            }
            out.add(w);
        }
        switch (sort) {
            case NAME -> out.sort(Comparator.comparing((Waypoint w) -> w.name.toLowerCase()));
            case DISTANCE -> out.sort(Comparator.comparingDouble(this::distanceTo));
            case DATE -> out.sort(Comparator.comparingLong((Waypoint w) -> w.createdAt).reversed());
        }
        return out;
    }

    private String currentDimension() {
        return this.minecraft.level != null ? this.minecraft.level.dimension().identifier().toString() : "";
    }

    /** Horizontal distance from the player, converting between Overworld and Nether; far away if not comparable. */
    private double distanceTo(Waypoint w) {
        var player = this.minecraft.player;
        if (player == null || this.minecraft.level == null) return Double.MAX_VALUE;
        int[] xz = Dimensions.project(w, currentDimension(), ModConfig.get().convertDimensions);
        if (xz == null) return Double.MAX_VALUE;
        double dx = xz[0] + 0.5 - player.getX();
        double dz = xz[1] + 0.5 - player.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    private void export() {
        String file = "openwaypoints-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".json";
        Path target = WaypointCommands.exportDir().resolve(file);
        try {
            WaypointStore.get().export(this.shown, target);
            message("Exported " + this.shown.size() + " waypoint(s) to " + target);
        } catch (IOException e) {
            message("Export failed: " + e.getMessage());
        }
    }

    /** Imports every .json file dropped in config/openwaypoints/import/, then moves it to imported/. */
    private void importAll() {
        Path dir = WaypointCommands.importDir();
        int total = 0;
        try {
            Files.createDirectories(dir);
            Path done = dir.resolve("imported");
            Files.createDirectories(done);
            try (Stream<Path> files = Files.list(dir)) {
                for (Path p : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                    total += WaypointStore.get().importFrom(p);
                    Files.move(p, done.resolve(p.getFileName()), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
            }
            message("Imported " + total + " waypoint(s) from " + dir);
        } catch (IOException | RuntimeException e) {
            message("Import failed: " + e.getMessage());
        }
        rebuild();
    }

    private void message(String text) {
        this.minecraft.player.sendSystemMessage(Component.literal("[OpenWaypoints] " + text));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        int left = this.width / 2 - 170;
        graphics.centeredText(this.font, this.title, this.width / 2, 8, 0xFFFFFFFF);

        int from = page * this.perPage;
        int to = Math.min(this.shown.size(), from + this.perPage);
        String dim = this.minecraft.level != null ? this.minecraft.level.dimension().identifier().toString() : "";
        for (int i = from; i < to; i++) {
            Waypoint w = this.shown.get(i);
            int y = LIST_TOP + (i - from) * ROW_H;
            int color = 0xFF000000 | w.color;
            int alpha = w.visible ? 0xFFFFFFFF : 0xFF777777;
            ItemStack stack = WaypointRenderer.stackFor(w);
            int tx = left;
            if (!stack.isEmpty()) {
                graphics.item(stack, left, y + 1);
                graphics.text(this.font, w.name, left + 20, y + 2, w.visible ? color : 0xFF777777);
                tx = left + 20;
            } else {
                graphics.text(this.font, w.icon + " " + w.name, left, y + 2, w.visible ? color : 0xFF777777);
            }
            int[] xz = Dimensions.project(w, dim, ModConfig.get().convertDimensions);
            String where = w.x + ", " + w.y + ", " + w.z;
            if (allDimensions && !w.dimension.equals(dim)) where += "  [" + Dimensions.shortName(w.dimension) + "]";
            double d = distanceTo(w);
            String dist = d == Double.MAX_VALUE ? "" : "  " + Math.round(d) + "m";
            graphics.text(this.font, where + dist, tx, y + 12, alpha == 0xFFFFFFFF ? 0xFFAAAAAA : 0xFF666666);
        }
        if (this.shown.isEmpty()) {
            graphics.centeredText(this.font, "No waypoints here. Press \"Here\", \"At coords\" or the quick-add key.",
                    this.width / 2, LIST_TOP + 10, 0xFFAAAAAA);
        }
        int pages = Math.max(1, (this.shown.size() + this.perPage - 1) / this.perPage);
        graphics.text(this.font, (page + 1) + "/" + pages, left + 300, this.height - 38, 0xFFAAAAAA);
    }

    @Override
    public void onClose() {
        this.minecraft.setScreenAndShow(null);
    }
}
