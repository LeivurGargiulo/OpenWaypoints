package dev.leivur.openwaypoints.gui;

import dev.leivur.openwaypoints.OpenWaypointsClient;
import dev.leivur.openwaypoints.command.WaypointCommands;
import dev.leivur.openwaypoints.api.FlightController;
import dev.leivur.openwaypoints.api.FlightControllers;
import dev.leivur.openwaypoints.api.FlyTargets;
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
import java.util.Optional;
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
    private static String dimFilter = "here";
    /** Ids of the waypoints ticked for a bulk move. */
    /** Tick boxes (and Sel buttons) only show while this is on. */
    private static boolean selectMode = false;
    private static final java.util.Set<String> selected = new java.util.HashSet<>();

    private EditBox searchBox;
    /** All waypoints matching the filters (used by export and show/hide all). */
    private final List<Waypoint> shown = new ArrayList<>();
    /** What is drawn: folder headers followed by their waypoints, collapsed folders only show the header. */
    private final List<Row> rows = new ArrayList<>();
    private int perPage;

    /** One list line: a folder header (waypoint == null) or a waypoint. */
    private record Row(String groupId, Folder folder, int count, Waypoint waypoint) {
    }

    public WaypointListScreen() {
        super(Component.literal("Waypoints"));
        ModConfig c = ModConfig.get();
        try {
            sort = Sort.valueOf(c.listSort);
        } catch (IllegalArgumentException e) {
            sort = Sort.NAME;
        }
        dimFilter = "here"; // always open on the dimension you are in; a remembered Overworld filter looked wrong in the Nether
    }

    private static void remember() {
        ModConfig c = ModConfig.get();
        c.listSort = sort.name();
        ModConfig.save();
    }

    private static boolean collapsed(String groupId) {
        return ModConfig.get().collapsedFolders.contains(groupId);
    }

    private static void toggleCollapsed(String groupId) {
        var list = ModConfig.get().collapsedFolders;
        if (!list.remove(groupId)) list.add(groupId);
        ModConfig.save();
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

        List<Folder> viewFolders = viewFolders();
        if (folderFilter != null && !folderFilter.isEmpty() && viewFolders.stream().noneMatch(f -> f.id.equals(folderFilter))) {
            folderFilter = null; // the chosen folder is not in the dimension being viewed
        }

        this.addRenderableWidget(Button.builder(Component.literal("Sort: " + sort.label + " ▼"), b -> {
            List<DropdownScreen.Option<Sort>> options = new ArrayList<>();
            for (Sort so : Sort.values()) options.add(new DropdownScreen.Option<>(Component.literal(so.label), so));
            this.minecraft.setScreenAndShow(new DropdownScreen<>(this, left + 104, 24, 80, options, sort, v -> {
                sort = v;
                remember();
            }));
        }).bounds(left + 104, 24, 80, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal(folderLabel() + " ▼"), b -> {
            List<DropdownScreen.Option<String>> options = new ArrayList<>();
            options.add(new DropdownScreen.Option<>(Component.literal("All folders"), "*"));
            options.add(new DropdownScreen.Option<>(Component.literal("No folder"), ""));
            for (Folder f : viewFolders) {
                String name = dimFilter.equals("all") ? f.name + " [" + Dimensions.shortName(f.dimension) + "]" : f.name;
                options.add(new DropdownScreen.Option<>(Component.literal(name), f.id));
            }
            this.minecraft.setScreenAndShow(new DropdownScreen<>(this, left + 188, 24, 120, options,
                    folderFilter == null ? "*" : folderFilter, v -> {
                folderFilter = v.equals("*") ? null : v;
                page = 0;
            }));
        }).bounds(left + 188, 24, 74, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal(DimensionChoice.label(dimFilter) + " ▼"), b ->
                this.minecraft.setScreenAndShow(new DropdownScreen<>(this, left + 266, 24, 110, DimensionChoice.options(true),
                        dimFilter, v -> {
                    dimFilter = v;
                    remember();
                    page = 0;
                }))).bounds(left + 266, 24, 74, 20).build());

        Optional<FlightController> flight = FlightControllers.get();
        this.perPage = Math.max(1, (this.height - LIST_TOP - 52 - (flight.isPresent() ? 22 : 0)) / ROW_H);
        this.shown.clear();
        this.shown.addAll(filtered());
        buildRows();
        int pages = Math.max(1, (this.rows.size() + this.perPage - 1) / this.perPage);
        page = Math.min(page, pages - 1);

        int from = page * this.perPage;
        int to = Math.min(this.rows.size(), from + this.perPage);
        int bx = left + 340 - 134;
        for (int i = from; i < to; i++) {
            Row row = this.rows.get(i);
            int y = LIST_TOP + (i - from) * ROW_H;
            if (row.waypoint() == null) {
                String arrow = collapsed(row.groupId()) ? "> " : "v ";
                String groupName = row.folder() == null ? "No folder" : row.folder().name;
                if (row.folder() != null && dimFilter.equals("all")) groupName += " [" + Dimensions.shortName(row.folder().dimension) + "]";
                Component headerText = Component.literal(arrow + groupName + " (" + row.count() + ")");
                if (row.folder() != null && row.folder().color != 0) {
                    headerText = headerText.copy().withStyle(net.minecraft.network.chat.Style.EMPTY.withColor(row.folder().color));
                }
                this.addRenderableWidget(Button.builder(headerText, b -> {
                    toggleCollapsed(row.groupId());
                    rebuild();
                }).bounds(left, y, selectMode ? 166 : 198, 20).build());
                List<Waypoint> members = this.shown.stream().filter(w -> groupOf(w).equals(row.groupId())).toList();
                boolean allSelected = members.stream().allMatch(w -> selected.contains(w.id));
                if (selectMode) this.addRenderableWidget(Button.builder(Component.literal(allSelected ? "None" : "Sel"), b -> {
                    for (Waypoint w : members) {
                        if (allSelected) selected.remove(w.id);
                        else selected.add(w.id);
                    }
                    rebuild();
                }).bounds(left + 168, y, 30, 20).build());
                boolean anyVisible = this.shown.stream().anyMatch(w -> groupOf(w).equals(row.groupId()) && w.visible);
                this.addRenderableWidget(Button.builder(Component.literal(anyVisible ? "Hide all" : "Show all"), b -> {
                    for (Waypoint w : this.shown) if (groupOf(w).equals(row.groupId())) w.visible = !anyVisible;
                    WaypointStore.get().save();
                    rebuild();
                }).bounds(bx, y, 68, 20).build());
                continue;
            }
            Waypoint w = row.waypoint();
            if (selectMode) this.addRenderableWidget(Button.builder(Component.literal(selected.contains(w.id) ? "x" : ""), b -> {
                if (!selected.remove(w.id)) selected.add(w.id);
                rebuild();
            }).bounds(left, y + 2, 16, 16).build());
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

        if (flight.isPresent()) {
            FlightController controller = flight.get();
            int fy = this.height - 66;
            this.addRenderableWidget(Button.builder(Component.literal("Fly to... ▼"), b -> openFlyMenu(controller, left, fy))
                    .bounds(left, fy, 230, 20).build());
            Button stop = this.addRenderableWidget(Button.builder(Component.literal("Stop"), b -> controller.stop())
                    .bounds(left + 234, fy, 106, 20).build());
            stop.active = controller.isActive();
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
            if (!dimFilter.equals("here") && !dimFilter.equals("all")) w.dimension = dimFilter;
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
        this.addRenderableWidget(Button.builder(Component.literal("Folders"),
                b -> this.minecraft.setScreenAndShow(new FolderManagerScreen(this))).bounds(left + 166, by, 56, 20).build());
        selected.removeIf(id -> WaypointStore.get().waypoints().stream().noneMatch(w -> w.id.equals(id)));
        if (selectMode) {
            Button move = this.addRenderableWidget(Button.builder(Component.literal("Move (" + selected.size() + ")"),
                    b -> openMoveMenu(left + 226, by)).bounds(left + 226, by, 62, 20).build());
            move.active = !selected.isEmpty();
            this.addRenderableWidget(Button.builder(Component.literal("x"), b -> {
                selectMode = false;
                selected.clear();
                rebuild();
            }).bounds(left + 290, by, 20, 20).build());
        } else {
            this.addRenderableWidget(Button.builder(Component.literal("Select"), b -> {
                selectMode = true;
                rebuild();
            }).bounds(left + 226, by, 62, 20).build());
        }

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

    /** Folders that belong to the dimension(s) being viewed. */
    private List<Folder> viewFolders() {
        List<Folder> out = new ArrayList<>();
        for (Folder f : WaypointStore.get().folders()) {
            boolean show = switch (dimFilter) {
                case "all" -> true;
                case "here" -> f.dimension.equals(currentDimension());
                default -> f.dimension.equals(dimFilter);
            };
            if (show) out.add(f);
        }
        return out;
    }

    /** Dropdown of this dimension's waypoints, nearest first; picking one closes the screen and starts the flight. */
    private void openFlyMenu(FlightController controller, int x, int y) {
        var player = this.minecraft.player;
        var targets = FlyTargets.of(WaypointStore.get().waypoints(), currentDimension(),
                player == null ? 0 : player.getX(), player == null ? 0 : player.getZ());
        if (targets.isEmpty()) {
            message("No waypoints in this dimension to fly to.");
            return;
        }
        List<DropdownScreen.Option<FlyTargets.Target>> options = new ArrayList<>();
        for (FlyTargets.Target t : targets) {
            options.add(new DropdownScreen.Option<>(Component.literal(t.name() + "  " + Math.round(t.distance()) + "m"), t));
        }
        this.minecraft.setScreenAndShow(new DropdownScreen<>(this, x, y, 230, options, null, t -> {
            this.minecraft.setScreenAndShow(null);
            controller.flyTo(t.name(), t.x(), t.z());
        }));
    }

    /** Moves the ticked waypoints into a folder; only folders of their dimension are offered. */
    private void openMoveMenu(int x, int y) {
        List<Waypoint> picked = WaypointStore.get().waypoints().stream().filter(w -> selected.contains(w.id)).toList();
        var dims = picked.stream().map(w -> w.dimension).distinct().toList();
        List<DropdownScreen.Option<String>> options = new ArrayList<>();
        options.add(new DropdownScreen.Option<>(Component.literal("No folder"), ""));
        if (dims.size() == 1) {
            for (Folder f : WaypointStore.get().foldersIn(dims.get(0))) {
                options.add(new DropdownScreen.Option<>(Component.literal(f.name), f.id));
            }
        } else {
            message("The ticked waypoints are in different dimensions: they can only be moved out of folders.");
        }
        this.minecraft.setScreenAndShow(new DropdownScreen<>(this, x, y, 120, options, "", id -> {
            WaypointStore.get().setFolder(picked, id.isEmpty() ? null : WaypointStore.get().folder(id));
            selected.clear();
            selectMode = false;
        }));
    }

    private boolean matchesDimension(Waypoint w) {
        return switch (dimFilter) {
            case "all" -> true;
            case "here" -> Dimensions.project(w, currentDimension(), ModConfig.get().convertDimensions) != null;
            default -> w.dimension.equals(dimFilter);
        };
    }

    private static String groupOf(Waypoint w) {
        Folder f = WaypointStore.get().folder(w.folderId);
        return f != null && w.dimension.equals(f.dimension) ? f.id : "";
    }

    /** Groups the filtered waypoints by folder (folders in creation order, then "No folder"), keeping the sort order. */
    private void buildRows() {
        this.rows.clear();
        List<Folder> groups = new ArrayList<>(viewFolders());
        groups.add(null);
        for (Folder f : groups) {
            String id = f == null ? "" : f.id;
            List<Waypoint> members = this.shown.stream().filter(w -> groupOf(w).equals(id)).toList();
            if (members.isEmpty()) continue;
            this.rows.add(new Row(id, f, members.size(), null));
            if (!collapsed(id)) {
                for (Waypoint w : members) this.rows.add(new Row(id, f, 0, w));
            }
        }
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
            if (!matchesDimension(w)) continue;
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
        int to = Math.min(this.rows.size(), from + this.perPage);
        String dim = this.minecraft.level != null ? this.minecraft.level.dimension().identifier().toString() : "";
        for (int i = from; i < to; i++) {
            Row row = this.rows.get(i);
            if (row.waypoint() == null) continue; // headers are buttons
            Waypoint w = row.waypoint();
            int y = LIST_TOP + (i - from) * ROW_H;
            int color = 0xFF000000 | w.color;
            ItemStack stack = WaypointRenderer.stackFor(w);
            int tx = left + (selectMode ? 22 : 2);
            int nameWidth;
            if (!stack.isEmpty()) {
                graphics.item(stack, tx, y + 1);
                graphics.text(this.font, w.name, tx + 20, y + 2, color);
                nameWidth = this.font.width(w.name);
                tx += 20;
            } else {
                String label = w.icon + " " + w.name;
                graphics.text(this.font, label, tx, y + 2, color);
                nameWidth = this.font.width(label);
            }
            if (!w.visible) {
                // Hidden waypoints keep their colour and get a small gray x after the name.
                graphics.text(this.font, "×", tx + nameWidth + 4, y + 2, 0xFF888888);
            }
            String where = w.x + ", " + w.y + ", " + w.z;
            if (!dimFilter.equals("here") && !w.dimension.equals(dim)) where += "  [" + Dimensions.shortName(w.dimension) + "]";
            double d = distanceTo(w);
            String dist = d == Double.MAX_VALUE ? "" : "  " + Math.round(d) + "m";
            graphics.text(this.font, where + dist, tx, y + 12, 0xFFAAAAAA);
        }
        if (this.shown.isEmpty()) {
            graphics.centeredText(this.font, "No waypoints here. Press \"Here\", \"At coords\" or the quick-add key.",
                    this.width / 2, LIST_TOP + 10, 0xFFAAAAAA);
        }
        int pages = Math.max(1, (this.rows.size() + this.perPage - 1) / this.perPage);
        graphics.text(this.font, (page + 1) + "/" + pages, left + 316, this.height - 38, 0xFFAAAAAA);
    }

    @Override
    public void onClose() {
        this.minecraft.setScreenAndShow(null);
    }
}
