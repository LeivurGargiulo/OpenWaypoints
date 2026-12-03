package dev.leivur.openwaypoints.api;

import dev.leivur.openwaypoints.data.Dimensions;
import dev.leivur.openwaypoints.data.Waypoint;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ApiTest {
    private final List<Waypoint> all = List.of(
            new Waypoint("Home", 100, 64, -200, Dimensions.OVERWORLD),
            new Waypoint("Fortress", 80, 70, 40, Dimensions.NETHER),
            new Waypoint("Dragon", 0, 60, 0, Dimensions.END));

    @Test
    void onlyCurrentDimension() {
        var here = OpenWaypointsApi.flyable(all, Dimensions.NETHER, false);
        assertEquals(1, here.size());
        assertEquals("Fortress", here.getFirst().name());
        assertEquals(80, here.getFirst().x());
        assertEquals(40, here.getFirst().z());
    }

    @Test
    void findIsCaseInsensitiveAndDimensionScoped() {
        assertTrue(OpenWaypointsApi.find(all, "home", Dimensions.OVERWORLD, false).isPresent());
        assertTrue(OpenWaypointsApi.find(all, "home", Dimensions.NETHER, false).isEmpty());
        assertTrue(OpenWaypointsApi.find(all, "nope", Dimensions.OVERWORLD, false).isEmpty());
    }

    @Test
    void reportsTheOtherDimension() {
        assertEquals(Dimensions.OVERWORLD, OpenWaypointsApi.dimensionOfOther(all, "Home", Dimensions.NETHER, false));
        assertNull(OpenWaypointsApi.dimensionOfOther(all, "Home", Dimensions.OVERWORLD, false));
        assertNull(OpenWaypointsApi.dimensionOfOther(all, "nope", Dimensions.OVERWORLD, false));
    }

    @Test
    void conversionOnlyWhenEnabled() {
        // Overworld (100, -200) seen from the Nether is (12, -25) with x8 conversion.
        var p = OpenWaypointsApi.find(all, "Home", Dimensions.NETHER, true).orElseThrow();
        assertEquals(12, p.x());
        assertEquals(-25, p.z());
        assertEquals(Dimensions.OVERWORLD, p.dimension());
        // The End never converts.
        assertTrue(OpenWaypointsApi.find(all, "Dragon", Dimensions.OVERWORLD, true).isEmpty());
    }
}
