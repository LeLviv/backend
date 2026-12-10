package ua.garage.lelviv.bus_routes.catalog;

import java.util.Set;

public interface GtfsStopGroupLookup {
    Set<String> expandStopGroup(String stopId);
}
