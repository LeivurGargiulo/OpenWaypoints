package dev.leivur.openwaypoints.gui;

import dev.leivur.openwaypoints.data.Dimensions;
import dev.leivur.openwaypoints.data.Folder;
import dev.leivur.openwaypoints.data.Waypoint;
import dev.leivur.openwaypoints.data.WaypointStore;
import dev.leivur.ui.dialog.ConfirmDialog;
import dev.leivur.ui.dialog.TextPrompt;
import dev.leivur.ui.screen.ListScreen;
import dev.leivur.ui.widget.Dropdown;
import dev.leivur.ui.widget.ListView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.List;

/** Create, rename, recolour, reorder, hide/show and delete folders. Every folder belongs to one dimension. */
public final class FolderManagerScreen {
    static final String[] COLOR_NAMES = {"Red", "Orange", "Yellow", "Green", "Cyan", "Blue", "Magenta", "White"};
    private static final String[] DIMS = {"here", Dimensions.OVERWORLD, Dimensions.NETHER, Dimensions.END, "all"};

    private FolderManagerScreen() {
    }

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    private static String currentDimension() {
        return mc().level != null ? mc().level.dimension().identifier().toString() : Dimensions.OVERWORLD;
    }

    @SuppressWarnings("unchecked")
    private static List<Folder> shown() {
        return mc().gui.screen() instanceof ListScreen<?> s ? (List<Folder>) s.shownItems() : List.of();
    }

    private static List<Waypoint> members(Folder f) {
        return WaypointStore.get().waypoints().stream().filter(w -> f.id.equals(w.folderId)).toList();
    }

    /** Folder list; the waypoint list under it re-reads its folder choices when it is shown again. */
    public static ListScreen<Folder> create(Screen parent) {
        ListScreen.Builder<Folder> b = ListScreen.builder(Component.literal("Folders"),
                () -> List.copyOf(WaypointStore.get().folders()), f -> f.id, f -> f.name);
        b.emptyText(Component.literal("No folders here. Press \"+ New folder\"."));
        b.title(f -> {
            MutableComponent t = Component.literal(f.name);
            return f.color != 0 ? t.withColor(0xFF000000 | f.color) : t;
        }).subtitle(f -> Component.literal(members(f).size() + (members(f).size() == 1 ? " waypoint  [" : " waypoints  [") + Dimensions.shortName(f.dimension) + "]"))
                .filter(Component.literal("Dimension"), () -> {
                    List<ListScreen.FilterChoice<Folder>> out = new ArrayList<>();
                    for (String d : DIMS) {
                        out.add(new ListScreen.FilterChoice<>(Component.literal(DimensionChoice.label(d)), f -> switch (d) {
                            case "all" -> true;
                            case "here" -> f.dimension.equals(currentDimension());
                            default -> f.dimension.equals(d);
                        }));
                    }
                    return out;
                })
                .action(ListView.RowAction.of("↑", 20, f -> WaypointStore.get().moveFolder(f, -1, shown())))
                .action(ListView.RowAction.of("↓", 20, f -> WaypointStore.get().moveFolder(f, 1, shown())))
                .action(ListView.RowAction.of("Rename", 44, f -> mc().setScreenAndShow(new TextPrompt(mc().gui.screen(),
                        Component.literal("Folder name"), f.name, 32, s -> true, name -> WaypointStore.get().renameFolder(f, name)))))
                .action(ListView.RowAction.of("Color", 34, f -> mc().setScreenAndShow(new Dropdown<>(mc().gui.screen(),
                        mc().getWindow().getGuiScaledWidth() / 2, mc().getWindow().getGuiScaledHeight() / 2, 90, 20,
                        colorOptions(), f.color, c -> WaypointStore.get().setFolderColor(f, c)))))
                .action(new ListView.RowAction<>(f -> Component.literal(members(f).stream().anyMatch(w -> w.visible) ? "Hide" : "Show"),
                        34, f -> true, f -> {
                    boolean any = members(f).stream().anyMatch(w -> w.visible);
                    for (Waypoint w : members(f)) w.visible = !any;
                    WaypointStore.get().save();
                }))
                .action(ListView.RowAction.of("Delete", 44, f -> ConfirmDialog.open(mc().gui.screen(), "Delete folder",
                        "Delete folder \"" + f.name + "\"? Its waypoints are kept, just without a folder.", "Delete", true,
                        () -> WaypointStore.get().deleteFolder(f))))
                .extra(Component.literal("+ New folder"), () -> mc().setScreenAndShow(new TextPrompt(mc().gui.screen(),
                        Component.literal("Folder name"), "", 32, s -> true,
                        name -> WaypointStore.get().addFolder(name, currentDimension()))));
        return b.build(parent);
    }

    static List<Dropdown.Option<Integer>> colorOptions() {
        List<Dropdown.Option<Integer>> out = new ArrayList<>();
        out.add(new Dropdown.Option<>(Component.literal("Default"), 0));
        for (int i = 0; i < Waypoint.COLORS.length; i++) {
            out.add(new Dropdown.Option<>(Component.literal("■ " + COLOR_NAMES[i % COLOR_NAMES.length])
                    .withStyle(Style.EMPTY.withColor(Waypoint.COLORS[i])), Waypoint.COLORS[i]));
        }
        return out;
    }
}
