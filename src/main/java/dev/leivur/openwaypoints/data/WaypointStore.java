package dev.leivur.openwaypoints.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Waypoints of the world/server currently joined, persisted as one JSON file per world. */
public final class WaypointStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final WaypointStore INSTANCE = new WaypointStore();

    /** Serialized shape; also used for import/export files. */
    public static class Data {
        public List<Folder> folders = new ArrayList<>();
        public List<Waypoint> waypoints = new ArrayList<>();
    }

    private Data data = new Data();
    private @Nullable String key;

    public static WaypointStore get() {
        return INSTANCE;
    }

    public List<Waypoint> waypoints() {
        return this.data.waypoints;
    }

    public List<Folder> folders() {
        return this.data.folders;
    }

    public void load(String key) {
        this.key = key;
        this.data = new Data();
        Path file = file();
        try {
            if (Files.exists(file)) {
                Data loaded = GSON.fromJson(Files.readString(file), Data.class);
                if (loaded != null) {
                    if (loaded.folders == null) loaded.folders = new ArrayList<>();
                    if (loaded.waypoints == null) loaded.waypoints = new ArrayList<>();
                    this.data = loaded;
                    repairDuplicateIds();
                }
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[OpenWaypoints] Could not read " + file + ": " + e);
        }
    }

    /** Files written by older versions or imported from other mods can contain duplicate ids; give them new ones. */
    private void repairDuplicateIds() {
        Set<String> seen = new HashSet<>();
        for (Waypoint w : this.data.waypoints) {
            if (w.id == null || !seen.add(w.id)) {
                w.id = java.util.UUID.randomUUID().toString();
                seen.add(w.id);
            }
        }
    }

    public void unload() {
        this.key = null;
        this.data = new Data();
    }

    public boolean isLoaded() {
        return this.key != null;
    }

    public void save() {
        if (this.key == null) {
            return;
        }
        try {
            Files.createDirectories(ModConfig.dir().resolve("worlds"));
            Files.writeString(file(), GSON.toJson(this.data));
        } catch (IOException e) {
            System.err.println("[OpenWaypoints] Could not save waypoints: " + e);
        }
    }

    private Path file() {
        return ModConfig.dir().resolve("worlds").resolve(this.key + ".json");
    }

    public void add(Waypoint waypoint) {
        this.data.waypoints.add(waypoint);
        save();
    }

    public void replace(Waypoint edited) {
        for (int i = 0; i < this.data.waypoints.size(); i++) {
            if (this.data.waypoints.get(i).id.equals(edited.id)) {
                this.data.waypoints.set(i, edited);
                save();
                return;
            }
        }
        add(edited);
    }

    public void remove(Waypoint waypoint) {
        this.data.waypoints.removeIf(w -> w.id.equals(waypoint.id));
        save();
    }

    public Optional<Waypoint> findByName(String name) {
        return this.data.waypoints.stream().filter(w -> w.name.equalsIgnoreCase(name)).findFirst();
    }

    public Folder addFolder(String name) {
        Folder folder = new Folder(name);
        this.data.folders.add(folder);
        save();
        return folder;
    }

    public void deleteFolder(Folder folder) {
        this.data.folders.removeIf(f -> f.id.equals(folder.id));
        for (Waypoint w : this.data.waypoints) {
            if (folder.id.equals(w.folderId)) {
                w.folderId = null;
            }
        }
        save();
    }

    public @Nullable Folder folder(@Nullable String id) {
        if (id == null) return null;
        return this.data.folders.stream().filter(f -> f.id.equals(id)).findFirst().orElse(null);
    }

    // ---- JSON import / export -------------------------------------------------------------------------------

    /** Writes the given waypoints (and the folders they use) to a JSON file. */
    public void export(List<Waypoint> waypoints, Path target) throws IOException {
        Data out = new Data();
        Set<String> usedFolders = new HashSet<>();
        for (Waypoint w : waypoints) {
            out.waypoints.add(w);
            if (w.folderId != null) usedFolders.add(w.folderId);
        }
        for (Folder f : this.data.folders) {
            if (usedFolders.contains(f.id)) out.folders.add(f);
        }
        Files.createDirectories(target.getParent());
        Files.writeString(target, GSON.toJson(out));
    }

    /**
     * Merges waypoints from a JSON file. Waypoints with the same name and position that already exist are skipped. Returns the number of imported waypoints.
     */
    public int importFrom(Path source) throws IOException {
        Data in = GSON.fromJson(Files.readString(source), Data.class);
        if (in == null || in.waypoints == null) {
            return 0;
        }
        if (in.folders != null) {
            for (Folder f : in.folders) {
                if (folder(f.id) == null) this.data.folders.add(f);
            }
        }
        int imported = 0;
        for (Waypoint w : in.waypoints) {
            if (!exists(w)) {
                if (w.id == null || this.data.waypoints.stream().anyMatch(o -> o.id.equals(w.id))) {
                    w.id = java.util.UUID.randomUUID().toString();
                }
                if (w.folderId != null && folder(w.folderId) == null) w.folderId = null;
                this.data.waypoints.add(w);
                imported++;
            }
        }
        save();
        return imported;
    }

    /** Adds a waypoint unless an equivalent one exists. */
    public boolean addIfMissing(Waypoint waypoint) {
        if (exists(waypoint)) {
            return false;
        }
        add(waypoint);
        return true;
    }

    private boolean exists(Waypoint candidate) {
        for (Waypoint w : this.data.waypoints) {
            if (w.name.equals(candidate.name) && w.x == candidate.x && w.y == candidate.y
                    && w.z == candidate.z && w.dimension.equals(candidate.dimension)) {
                return true;
            }
        }
        return false;
    }
}
