package ua.garage.lelviv.bus_routes.catalog;

import java.util.List;

public interface GtfsRouteFilterLookup {
    String findRouteIdByShortName(String routeShortName);

    String findRouteShortNameByRouteId(String routeId);

    String findRouteIdByTripId(String tripId);

    List<String> getOrderedStopIdsForTrip(String tripId);
}
