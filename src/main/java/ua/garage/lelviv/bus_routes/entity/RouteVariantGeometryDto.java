package ua.garage.lelviv.bus_routes.entity;

import java.util.List;

public record RouteVariantGeometryDto(
        String directionId,
        String representativeTripId,
        String shapeId,
        List<StopDto> stops,
        List<GeoPointDto> polyline) {}
