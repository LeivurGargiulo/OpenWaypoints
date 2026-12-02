package dev.leivur.openwaypoints;

import dev.leivur.openwaypoints.data.Dimensions;
import dev.leivur.openwaypoints.data.Folder;
import dev.leivur.openwaypoints.data.Waypoint;
import dev.leivur.openwaypoints.data.WaypointStore;
import dev.leivur.openwaypoints.share.ChatShare;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CoreTest {
    @Test
    void chatTokenRoundTrip() {
        Waypoint w = new Waypoint("Base | [home]", 123, -64, -4567, Dimensions.NETHER);
        w.color = 0x55FF55;
        w.icon = "★";
        String token = ChatShare.encode(w);
        assertEquals(token, ChatShare.findToken("hey look " + token + " cool"));
        Waypoint back = ChatShare.decode(token);
        assertNotNull(back);
        assertEquals("Base _ _home_", back.name);
        assertEquals(123, back.x);
        assertEquals(-64, back.y);
        assertEquals(-4567, back.z);
        assertEquals(Dimensions.NETHER, back.dimension);
        assertEquals(0x55FF55, back.color);
        assertEquals("★", back.icon);
    }

    @Test
    void garbageIsRejected() {
        assertNull(ChatShare.decode("[wp:x|a|b|c|d|e|f]"));
        assertNull(ChatShare.findToken("hello"));
    }

    @Test
    void netherConversion() {
        Waypoint w = new Waypoint("a", 80, 64, -17, Dimensions.OVERWORLD);
        assertArrayEquals(new int[]{10, -3}, Dimensions.project(w, Dimensions.NETHER));
        Waypoint n = new Waypoint("b", 10, 64, -3, Dimensions.NETHER);
        assertArrayEquals(new int[]{80, -24}, Dimensions.project(n, Dimensions.OVERWORLD));
        assertArrayEquals(new int[]{80, -17}, Dimensions.project(w, Dimensions.OVERWORLD));
        assertNull(Dimensions.project(w, Dimensions.END));
    }

    @Test
    void exportImportRoundTrip(@TempDir Path dir) throws Exception {
        WaypointStore store = WaypointStore.get();
        store.unload();
        Folder f = store.addFolder("Bases");
        Waypoint w = new Waypoint("Home", 1, 2, 3, Dimensions.OVERWORLD);
        w.folderId = f.id;
        store.add(w);
        Path file = dir.resolve("out.json");
        store.export(List.copyOf(store.waypoints()), file);

        store.unload();
        assertEquals(1, store.importFrom(file));
        assertEquals(0, store.importFrom(file), "second import must skip duplicates");
        assertEquals("Home", store.waypoints().getFirst().name);
        assertNotNull(store.folder(store.waypoints().getFirst().folderId));
    }
}
