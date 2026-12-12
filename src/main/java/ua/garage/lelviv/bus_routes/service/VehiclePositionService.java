package ua.garage.lelviv.bus_routes.service;

import com.github.benmanes.caffeine.cache.Cache;
import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ua.garage.lelviv.bus_routes.catalog.GtfsRouteFilterLookup;
import ua.garage.lelviv.bus_routes.catalog.GtfsStopGroupLookup;
import ua.garage.lelviv.bus_routes.config.VehicleBaseProperties;
import ua.garage.lelviv.bus_routes.config.VehicleCacheConfig;
import ua.garage.lelviv.bus_routes.entity.VehicleFeedDto;
import ua.garage.lelviv.bus_routes.entity.VehicleFilterRequest;
import ua.garage.lelviv.bus_routes.exception.RouteNotFoundException;
import ua.garage.lelviv.bus_routes.exception.VehicleNotFoundException;
import ua.garage.lelviv.bus_routes.provider.VehicleProvider;

@Service
@RequiredArgsConstructor
public class VehiclePositionService {

    private final VehicleProvider feedClient;
    private final GtfsRouteFilterLookup routeFilterLookup;
    private final GtfsStopGroupLookup stopGroupLookup;
    private final Cache<String, List<VehicleFeedDto.VehiclePositionDto>> vehiclePositionsCache;
    private final Clock clock;
    private final VehicleBaseProperties properties;

    public List<VehicleFeedDto.VehiclePositionDto> getVehicles(VehicleFilterRequest filter) {
        List<VehicleFeedDto.VehiclePositionDto> baseList = currentSnapshot();
        if (filter == null) {
            return baseList;
        }

        Predicate<VehicleFeedDto.VehiclePositionDto> predicate = buildPredicate(filter);
        return baseList.stream()
                .filter(predicate)
                .map(this::enrichWithResolvedRouteId)
                .toList();
    }

    public VehicleFeedDto.VehiclePositionDto getVehicleById(String vehicleId) {
        if (vehicleId == null || vehicleId.isBlank()) {
            throw new VehicleNotFoundException("Відсутній або некоректний id транспорту");
        }
        return currentSnapshot().stream()
                .filter(vp ->
                        vp.vehicle() != null && vehicleId.equals(vp.vehicle().id()))
                .findFirst()
                .map(this::enrichWithResolvedRouteId)
                .orElseThrow(() -> new VehicleNotFoundException("Не було знайдено транспорту з id: " + vehicleId));
    }

    private Predicate<VehicleFeedDto.VehiclePositionDto> buildPredicate(VehicleFilterRequest filter) {
        Predicate<VehicleFeedDto.VehiclePositionDto> p = _ -> true;

        if (hasText(filter.vehicleId())) {
            p = p.and(vp -> vp.vehicle() != null
                    && filter.vehicleId().equals(vp.vehicle().id()));
        }

        String targetRouteId = resolveTargetRouteId(filter);
        if (hasText(targetRouteId)) {
            p = p.and(vp -> targetRouteId.equals(resolveRouteId(vp)));
        } else if (hasText(filter.routeShortName())) {
            return _ -> false;
        }

        if (hasText(filter.currentStatus())) {
            String expectedStatus = filter.currentStatus().trim().toUpperCase(Locale.ROOT);
            p = p.and(vp -> expectedStatus.equalsIgnoreCase(vp.currentStatus()));
        }

        if (filter.minRecordedAt() != null) {
            p = p.and(vp -> vp.recordedAt() != null && !vp.recordedAt().isBefore(filter.minRecordedAt()));
        }

        Set<String> fromGroup = expandStop(filter.fromStopId());
        Set<String> toGroup = expandStop(filter.toStopId());
        if (!fromGroup.isEmpty() || !toGroup.isEmpty()) {
            p = p.and(vp -> matchesTwoStops(vp, fromGroup, toGroup, filter.requireStopOrder()));
        }

        if (filter.stopIds() != null && !filter.stopIds().isEmpty()) {
            List<Set<String>> requiredStopGroups = filter.stopIds().stream()
                    .filter(this::hasText)
                    .map(this::expandStop)
                    .filter(group -> !group.isEmpty())
                    .toList();
            if (!requiredStopGroups.isEmpty()) {
                p = p.and(vp -> passesAllStops(vp, requiredStopGroups));
            }
        }

        return p;
    }

    private Set<String> expandStop(String stopId) {
        if (!hasText(stopId)) {
            return Set.of();
        }
        String cleanId = stopId.trim();
        if (stopGroupLookup == null) {
            return Set.of(cleanId);
        }
        Set<String> expanded = stopGroupLookup.expandStopGroup(cleanId);
        return (expanded == null || expanded.isEmpty()) ? Set.of(cleanId) : expanded;
    }

    private String resolveTargetRouteId(VehicleFilterRequest filter) {
        if (hasText(filter.routeId())) {
            return filter.routeId().trim();
        }
        if (hasText(filter.routeShortName()) && routeFilterLookup != null) {
            try {
                return routeFilterLookup.findRouteIdByShortName(
                        filter.routeShortName().trim());
            } catch (RouteNotFoundException ex) {
                return null;
            }
        }
        return null;
    }

    private boolean matchesTwoStops(
            VehicleFeedDto.VehiclePositionDto vp,
            Set<String> fromGroup,
            Set<String> toGroup,
            boolean requireStopOrder) {
        if (routeFilterLookup == null || vp.trip() == null || !hasText(vp.trip().tripId())) {
            return false;
        }
        List<String> tripStops =
                routeFilterLookup.getOrderedStopIdsForTrip(vp.trip().tripId());
        if (tripStops.isEmpty()) {
            return false;
        }

        int firstFromIdx = -1;
        if (!fromGroup.isEmpty()) {
            for (int i = 0; i < tripStops.size(); i++) {
                if (fromGroup.contains(tripStops.get(i))) {
                    firstFromIdx = i;
                    break;
                }
            }
            if (firstFromIdx < 0) {
                return false;
            }
        }

        if (!toGroup.isEmpty()) {
            for (int j = 0; j < tripStops.size(); j++) {
                if (toGroup.contains(tripStops.get(j))) {
                    if (!requireStopOrder || fromGroup.isEmpty() || j > firstFromIdx) {
                        return true;
                    }
                }
            }
            return false;
        }

        return true;
    }

    private boolean passesAllStops(VehicleFeedDto.VehiclePositionDto vp, List<Set<String>> requiredStopGroups) {
        if (routeFilterLookup == null || vp.trip() == null || !hasText(vp.trip().tripId())) {
            return false;
        }
        HashSet<String> tripStops = new HashSet<>(
                routeFilterLookup.getOrderedStopIdsForTrip(vp.trip().tripId()));
        for (Set<String> group : requiredStopGroups) {
            boolean matchesAnyInGroup = false;
            for (String stopId : group) {
                if (tripStops.contains(stopId)) {
                    matchesAnyInGroup = true;
                    break;
                }
            }
            if (!matchesAnyInGroup) {
                return false;
            }
        }
        return true;
    }

    private List<VehicleFeedDto.VehiclePositionDto> currentSnapshot() {
        List<VehicleFeedDto.VehiclePositionDto> vehicles =
                vehiclePositionsCache.get(VehicleCacheConfig.VEHICLES_CACHE_KEY, _ -> fetchAndMapVehicles());
        return vehicles != null ? vehicles : List.of();
    }

    private List<VehicleFeedDto.VehiclePositionDto> fetchAndMapVehicles() {
        Instant now = clock.instant();
        try {
            VehicleFeedDto dto = feedClient.fetchTransport();
            return filterFresh(dto.vehicles(), now);
        } catch (RuntimeException ex) {
            List<VehicleFeedDto.VehiclePositionDto> previous =
                    vehiclePositionsCache.getIfPresent(VehicleCacheConfig.VEHICLES_CACHE_KEY);
            if (previous != null && !previous.isEmpty()) {
                return previous;
            }
            throw ex;
        }
    }

    private List<VehicleFeedDto.VehiclePositionDto> filterFresh(
            List<VehicleFeedDto.VehiclePositionDto> vehicles, Instant now) {
        if (properties.maxStaleAge() == null
                || properties.maxStaleAge().isZero()
                || properties.maxStaleAge().isNegative()) {
            return vehicles;
        }
        Instant cutoff = now.minus(properties.maxStaleAge());
        return vehicles.stream()
                .filter(vp -> vp.recordedAt() == null || !vp.recordedAt().isBefore(cutoff))
                .toList();
    }

    private String resolveRouteId(VehicleFeedDto.VehiclePositionDto vp) {
        if (vp.trip() == null) {
            return null;
        } else if (hasText(vp.trip().routeId())) {
            return vp.trip().routeId();
        } else if (hasText(vp.trip().tripId()) && routeFilterLookup != null) {
            try {
                return routeFilterLookup.findRouteIdByTripId(vp.trip().tripId());
            } catch (RouteNotFoundException ex) {
                return null;
            }
        }
        return null;
    }

    private VehicleFeedDto.VehiclePositionDto enrichWithResolvedRouteId(VehicleFeedDto.VehiclePositionDto vp) {
        String resolvedRouteId = resolveRouteId(vp);
        if (resolvedRouteId == null
                || vp.trip() == null
                || resolvedRouteId.equals(vp.trip().routeId())) {
            return vp;
        }
        var updatedTrip = new VehicleFeedDto.TripInfo(
                vp.trip().tripId(),
                resolvedRouteId,
                vp.trip().directionId(),
                vp.trip().startTime(),
                vp.trip().startDate(),
                vp.trip().scheduleRelationship());
        return new VehicleFeedDto.VehiclePositionDto(
                vp.entityId(),
                vp.vehicle(),
                updatedTrip,
                vp.position(),
                vp.currentStatus(),
                vp.stopId(),
                vp.currentStopSequence(),
                vp.recordedAt());
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
