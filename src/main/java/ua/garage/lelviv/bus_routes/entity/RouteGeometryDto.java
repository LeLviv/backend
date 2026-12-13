package ua.garage.lelviv.bus_routes.entity;

import java.util.List;

public record RouteGeometryDto(
        String routeId, String routeShortName, String routeLongName, List<RouteVariantGeometryDto> variants) {}
