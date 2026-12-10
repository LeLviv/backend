package ua.garage.lelviv.bus_routes.catalog;

import java.util.List;
import java.util.Optional;

public interface GtfsRouteFilterLookup {
    Optional<String> findRouteIdByShortName(String routeShortName);

    Optional<String> findRouteShortNameByRouteId(String routeId);

    Optional<String> findRouteIdByTripId(String tripId);

    List<String> getOrderedStopIdsForTrip(String tripId);
}
