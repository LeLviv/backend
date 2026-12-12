package ua.garage.lelviv.bus_routes.catalog;

import java.util.List;
import ua.garage.lelviv.bus_routes.entity.GtfsStaticStatusDto;
import ua.garage.lelviv.bus_routes.entity.RouteDto;
import ua.garage.lelviv.bus_routes.entity.RouteGeometryDto;
import ua.garage.lelviv.bus_routes.entity.StopDto;

public interface GtfsCatalogDirectory {

    List<RouteDto> findRoutes(String query);

    List<StopDto> findStops(String query);

    List<StopDto> findStops(String query, boolean deduplicateByName);

    RouteGeometryDto getRouteGeometry(String routeIdOrShortName);

    GtfsStaticStatusDto getStaticStatus();
}
