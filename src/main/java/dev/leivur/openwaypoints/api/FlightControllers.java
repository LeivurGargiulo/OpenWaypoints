package dev.leivur.openwaypoints.api;

import net.fabricmc.loader.api.FabricLoader;

import java.util.List;
import java.util.Optional;

/** Looks up the installed {@link FlightController} (entrypoint {@code openwaypoints:flight}), if any. */
public final class FlightControllers {
    public static final String ENTRYPOINT = "openwaypoints:flight";
    private static Optional<FlightController> cached;

    private FlightControllers() {
    }

    public static synchronized Optional<FlightController> get() {
        if (cached == null) {
            List<FlightController> all = FabricLoader.getInstance().getEntrypoints(ENTRYPOINT, FlightController.class);
            cached = all.stream().findFirst();
        }
        return cached;
    }
}
