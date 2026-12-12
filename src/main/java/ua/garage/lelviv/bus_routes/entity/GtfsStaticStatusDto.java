package ua.garage.lelviv.bus_routes.entity;

import java.time.Instant;

public record GtfsStaticStatusDto(boolean loaded, Instant loadedAt, int routesCount, int stopsCount) {}
