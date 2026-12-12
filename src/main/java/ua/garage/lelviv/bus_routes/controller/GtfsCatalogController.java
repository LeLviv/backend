package ua.garage.lelviv.bus_routes.controller;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ua.garage.lelviv.bus_routes.catalog.GtfsCatalogDirectory;
import ua.garage.lelviv.bus_routes.entity.GtfsStaticStatusDto;
import ua.garage.lelviv.bus_routes.entity.RouteDto;
import ua.garage.lelviv.bus_routes.entity.RouteGeometryDto;
import ua.garage.lelviv.bus_routes.entity.StopDto;

@RestController
@RequestMapping("/api/v1/gtfs-catalog")
@RequiredArgsConstructor
public class GtfsCatalogController {

    private final GtfsCatalogDirectory catalogDirectory;

    @GetMapping("/routes")
    public ResponseEntity<List<RouteDto>> getRoutes(@RequestParam(required = false) String query) {
        return ResponseEntity.ok(catalogDirectory.findRoutes(query));
    }

    @GetMapping("/routes/{routeId}/geometry")
    public ResponseEntity<RouteGeometryDto> getRouteGeometry(@PathVariable String routeId) {
        return ResponseEntity.ok(catalogDirectory.getRouteGeometry(routeId));
    }

    @GetMapping("/stops")
    public ResponseEntity<List<StopDto>> getStops(
            @RequestParam(required = false) String query, @RequestParam(defaultValue = "true") boolean deduplicate) {
        return ResponseEntity.ok(catalogDirectory.findStops(query, deduplicate));
    }

    @GetMapping("/static/status")
    public ResponseEntity<GtfsStaticStatusDto> getStaticStatus() {
        return ResponseEntity.ok(catalogDirectory.getStaticStatus());
    }
}
