package ua.garage.lelviv.bus_routes.catalog;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import ua.garage.lelviv.bus_routes.entity.*;
import ua.garage.lelviv.bus_routes.exception.RouteNotFoundException;
import ua.garage.lelviv.bus_routes.exception.StopNotFoundException;

@Service
@RequiredArgsConstructor
public class GtfsStaticCatalogService implements GtfsRouteFilterLookup, GtfsCatalogDirectory, GtfsStopGroupLookup {

    private final AtomicReference<CatalogSnapshot> snapshotRef = new AtomicReference<>(CatalogSnapshot.empty());
    private final Clock clock;

    public void loadFromZip(Resource resource) throws IOException {
        if (resource == null || !resource.exists()) {
            String desc = resource != null ? resource.getDescription() : "null";
            throw new IOException("GTFS static archive does not exist: " + desc);
        }

        Map<String, String> nextRouteIdByShort = new HashMap<>();
        Map<String, String> nextShortByRouteId = new HashMap<>();
        Map<String, RouteDto> nextRoutesById = new HashMap<>();
        Map<String, StopDto> nextStopsById = new HashMap<>();
        Map<String, String> nextGroupKeyByStopId = new HashMap<>();
        Map<String, List<String>> nextStopIdsByGroupKey = new HashMap<>();
        Map<String, StopDto> representativeStopByGroupKey = new LinkedHashMap<>();
        Map<String, String> nextTripToRoute = new HashMap<>();
        Map<String, TripMeta> nextTripMetaById = new HashMap<>();
        Map<String, List<String>> nextTripIdsByRouteId = new HashMap<>();
        Map<String, List<StopTimeEntry>> rawStopTimesByTrip = new HashMap<>();
        Map<String, List<ShapePointEntry>> rawPointsByShapeId = new HashMap<>();

        try (InputStream resourceIn = resource.getInputStream();
                ZipInputStream zipIn = new ZipInputStream(resourceIn, StandardCharsets.UTF_8)) {

            ZipEntry entry;
            while ((entry = zipIn.getNextEntry()) != null) {
                if (entry.isDirectory()) {
                    continue;
                }
                String fileName = extractFileName(entry.getName());
                switch (fileName) {
                    case "routes.txt" -> parseRoutes(zipIn, nextRouteIdByShort, nextShortByRouteId, nextRoutesById);
                    case "stops.txt" ->
                        parseStops(
                                zipIn,
                                nextStopsById,
                                nextGroupKeyByStopId,
                                nextStopIdsByGroupKey,
                                representativeStopByGroupKey);
                    case "trips.txt" -> parseTrips(zipIn, nextTripToRoute, nextTripMetaById, nextTripIdsByRouteId);
                    case "stop_times.txt" -> parseStopTimes(zipIn, rawStopTimesByTrip);
                    case "shapes.txt" -> parseShapes(zipIn, rawPointsByShapeId);
                    default -> {}
                }
                zipIn.closeEntry();
            }
        }

        Map<String, List<String>> nextOrderedStopsByTrip = new HashMap<>(rawStopTimesByTrip.size());
        for (var entry : rawStopTimesByTrip.entrySet()) {
            List<String> sortedStops = entry.getValue().stream()
                    .sorted(Comparator.comparingInt(StopTimeEntry::stopSequence))
                    .map(StopTimeEntry::stopId)
                    .toList();
            nextOrderedStopsByTrip.put(entry.getKey(), sortedStops);
        }

        Map<String, List<GeoPointDto>> nextPointsByShapeId = new HashMap<>(rawPointsByShapeId.size());
        for (var entry : rawPointsByShapeId.entrySet()) {
            List<GeoPointDto> sortedPoints = entry.getValue().stream()
                    .sorted(Comparator.comparingInt(ShapePointEntry::sequence))
                    .map(ShapePointEntry::point)
                    .toList();
            nextPointsByShapeId.put(entry.getKey(), sortedPoints);
        }

        List<RouteDto> sortedRoutes = nextRoutesById.values().stream()
                .sorted(Comparator.comparing(r -> nonNullOrEmpty(r.routeShortName()), String.CASE_INSENSITIVE_ORDER))
                .toList();

        List<StopDto> sortedStops = nextStopsById.values().stream()
                .sorted(Comparator.comparing(s -> nonNullOrEmpty(s.stopName()), String.CASE_INSENSITIVE_ORDER))
                .toList();

        List<StopDto> sortedDeduplicatedStops = representativeStopByGroupKey.values().stream()
                .sorted(Comparator.comparing(s -> nonNullOrEmpty(s.stopName()), String.CASE_INSENSITIVE_ORDER))
                .toList();

        Map<String, List<String>> immutableStopIdsByGroupKey = nextStopIdsByGroupKey.entrySet().stream()
                .collect(java.util.stream.Collectors.toUnmodifiableMap(
                        Map.Entry::getKey, e -> List.copyOf(e.getValue())));

        Map<String, List<String>> immutableTripIdsByRoute = nextTripIdsByRouteId.entrySet().stream()
                .collect(java.util.stream.Collectors.toUnmodifiableMap(
                        Map.Entry::getKey, e -> List.copyOf(e.getValue())));

        Instant loadedAt = clock.instant();

        CatalogSnapshot nextSnapshot = new CatalogSnapshot(
                loadedAt,
                Map.copyOf(nextRouteIdByShort),
                Map.copyOf(nextShortByRouteId),
                Map.copyOf(nextRoutesById),
                Map.copyOf(nextStopsById),
                sortedRoutes,
                sortedStops,
                sortedDeduplicatedStops,
                Map.copyOf(nextGroupKeyByStopId),
                immutableStopIdsByGroupKey,
                Map.copyOf(nextTripToRoute),
                Map.copyOf(nextTripMetaById),
                immutableTripIdsByRoute,
                Map.copyOf(nextOrderedStopsByTrip),
                Map.copyOf(nextPointsByShapeId));

        snapshotRef.set(nextSnapshot);
    }

    public GtfsStaticStatusDto getStaticStatus() {
        CatalogSnapshot snap = snapshotRef.get();
        return new GtfsStaticStatusDto(
                snap.loadedAt() != null,
                snap.loadedAt(),
                snap.routes().size(),
                snap.stops().size());
    }

    @Override
    public RouteGeometryDto getRouteGeometry(String routeIdOrShortName) {
        if (routeIdOrShortName == null || routeIdOrShortName.isBlank()) {
            throw new RouteNotFoundException("Відсутній або некоректний ідентифікатор маршруту");
        }
        String trimmed = routeIdOrShortName.trim();
        CatalogSnapshot snap = snapshotRef.get();

        RouteDto route = snap.routesById().get(trimmed);
        if (route == null) {
            String resolvedId = snap.routeIdByShortName().get(normalizeKey(trimmed));
            if (resolvedId != null) {
                route = snap.routesById().get(resolvedId);
            }
        }
        if (route == null) {
            throw new RouteNotFoundException("Не було знайдено маршруту: " + trimmed);
        }

        List<String> routeTrips = snap.tripIdsByRouteId().getOrDefault(route.routeId(), List.of());
        if (routeTrips.isEmpty()) {
            return new RouteGeometryDto(route.routeId(), route.routeShortName(), route.routeLongName(), List.of());
        }

        Map<String, List<String>> tripsByDirection = new LinkedHashMap<>();
        for (String tripId : routeTrips) {
            TripMeta meta = snap.tripMetaById().get(tripId);
            String dir = (meta != null
                            && meta.directionId() != null
                            && !meta.directionId().isBlank())
                    ? meta.directionId()
                    : "DEFAULT";
            tripsByDirection.computeIfAbsent(dir, _ -> new ArrayList<>()).add(tripId);
        }

        List<RouteVariantGeometryDto> variants = new ArrayList<>(tripsByDirection.size());
        for (var entry : tripsByDirection.entrySet()) {
            String bestTripId = entry.getValue().stream()
                    .max(Comparator.comparingInt(t -> snap.orderedStopIdsByTripId()
                            .getOrDefault(t, List.of())
                            .size()))
                    .orElseThrow();

            List<StopDto> stops = snap.orderedStopIdsByTripId().getOrDefault(bestTripId, List.of()).stream()
                    .map(snap.stopsById()::get)
                    .filter(Objects::nonNull)
                    .toList();

            TripMeta meta = snap.tripMetaById().get(bestTripId);
            String shapeId = meta != null ? meta.shapeId() : null;

            List<GeoPointDto> shapePoints =
                    (shapeId != null) ? snap.pointsByShapeId().getOrDefault(shapeId, List.of()) : List.of();

            List<GeoPointDto> polyline = !shapePoints.isEmpty()
                    ? shapePoints
                    : stops.stream()
                            .filter(s -> s.lat() != null && s.lon() != null)
                            .map(s -> new GeoPointDto(s.lat(), s.lon()))
                            .toList();

            variants.add(new RouteVariantGeometryDto(entry.getKey(), bestTripId, shapeId, stops, polyline));
        }

        return new RouteGeometryDto(route.routeId(), route.routeShortName(), route.routeLongName(), variants);
    }

    @Override
    public List<RouteDto> findRoutes(String query) {
        List<RouteDto> routes = snapshotRef.get().routes();
        if (query == null || query.isBlank()) {
            return routes;
        }
        String normalized = query.trim().toLowerCase(Locale.ROOT);
        return routes.stream()
                .filter(r -> containsIgnoreCase(r.routeShortName(), normalized)
                        || containsIgnoreCase(r.routeLongName(), normalized)
                        || containsIgnoreCase(r.routeId(), normalized))
                .toList();
    }

    @Override
    public List<StopDto> findStops(String query) {
        return findStops(query, true);
    }

    @Override
    public List<StopDto> findStops(String query, boolean deduplicateByName) {
        CatalogSnapshot snapshot = snapshotRef.get();
        List<StopDto> stops = deduplicateByName ? snapshot.deduplicatedStops() : snapshot.stops();
        if (query == null || query.isBlank()) {
            return stops;
        }
        String normalized = query.trim().toLowerCase(Locale.ROOT);
        return stops.stream()
                .filter(s -> containsIgnoreCase(s.stopName(), normalized) || containsIgnoreCase(s.stopId(), normalized))
                .toList();
    }

    @Override
    public Set<String> expandStopGroup(String stopId) {
        if (stopId == null || stopId.isBlank()) {
            return Set.of();
        }
        String cleanId = stopId.trim();
        CatalogSnapshot snapshot = snapshotRef.get();
        if (!snapshot.stopsById().containsKey(cleanId)
                && !snapshot.groupKeyByStopId().containsKey(cleanId)) {
            throw new StopNotFoundException("Не було знайдено зупинки з id: " + cleanId);
        }
        String groupKey = snapshot.groupKeyByStopId().get(cleanId);
        if (groupKey == null || groupKey.isBlank()) {
            return Set.of(cleanId);
        }
        List<String> members = snapshot.stopIdsByGroupKey().get(groupKey);
        if (members == null || members.isEmpty()) {
            return Set.of(cleanId);
        }
        Set<String> expanded = new LinkedHashSet<>(members);
        expanded.add(cleanId);
        return Set.copyOf(expanded);
    }

    @Override
    public String findRouteIdByShortName(String routeShortName) {
        if (routeShortName == null || routeShortName.isBlank()) {
            throw new RouteNotFoundException("Відсутній або некоректний короткий номер маршруту");
        }
        String clean = routeShortName.trim();
        String routeId = snapshotRef.get().routeIdByShortName().get(normalizeKey(clean));
        if (routeId == null) {
            throw new RouteNotFoundException("Не було знайдено маршруту з номером: " + clean);
        }
        return routeId;
    }

    @Override
    public String findRouteShortNameByRouteId(String routeId) {
        if (routeId == null || routeId.isBlank()) {
            throw new RouteNotFoundException("Відсутній або некоректний id маршруту");
        }
        String clean = routeId.trim();
        String shortName = snapshotRef.get().shortNameByRouteId().get(clean);
        if (shortName == null) {
            throw new RouteNotFoundException("Не було знайдено маршруту з id: " + clean);
        }
        return shortName;
    }

    @Override
    public String findRouteIdByTripId(String tripId) {
        if (tripId == null || tripId.isBlank()) {
            throw new RouteNotFoundException("Відсутній або некоректний id рейсу");
        }
        String clean = tripId.trim();
        String routeId = snapshotRef.get().routeIdByTripId().get(clean);
        if (routeId == null) {
            throw new RouteNotFoundException("Не було знайдено маршруту для рейсу: " + clean);
        }
        return routeId;
    }

    @Override
    public List<String> getOrderedStopIdsForTrip(String tripId) {
        if (tripId == null || tripId.isBlank()) {
            return List.of();
        }
        return snapshotRef.get().orderedStopIdsByTripId().getOrDefault(tripId.trim(), List.of());
    }

    private void parseRoutes(
            InputStream in,
            Map<String, String> routeIdByShort,
            Map<String, String> shortByRouteId,
            Map<String, RouteDto> routesById)
            throws IOException {
        BufferedReader reader = utf8Reader(in);
        String headerLine = reader.readLine();
        if (headerLine == null) {
            return;
        }
        Map<String, Integer> cols = indexColumns(headerLine);
        int routeIdIdx = requireCol(cols, "route_id", "routes.txt");
        int shortNameIdx = cols.getOrDefault("route_short_name", -1);
        int longNameIdx = cols.getOrDefault("route_long_name", -1);
        int routeTypeIdx = cols.getOrDefault("route_type", -1);

        String line;
        while ((line = reader.readLine()) != null) {
            if (line.isBlank()) {
                continue;
            }
            List<String> row = splitCsvLine(line);
            String routeId = blankToNull(getCol(row, routeIdIdx));
            if (routeId == null) {
                continue;
            }
            String shortName = blankToNull(getCol(row, shortNameIdx));
            String longName = blankToNull(getCol(row, longNameIdx));
            Integer routeType = parseNullableInt(getCol(row, routeTypeIdx));

            routesById.putIfAbsent(routeId, new RouteDto(routeId, shortName, longName, routeType));
            if (shortName != null) {
                shortByRouteId.putIfAbsent(routeId, shortName);
                routeIdByShort.putIfAbsent(normalizeKey(shortName), routeId);
            }
        }
    }

    private void parseStops(
            InputStream in,
            Map<String, StopDto> stopsById,
            Map<String, String> groupKeyByStopId,
            Map<String, List<String>> stopIdsByGroupKey,
            Map<String, StopDto> representativeStopByGroupKey)
            throws IOException {
        BufferedReader reader = utf8Reader(in);
        String headerLine = reader.readLine();
        if (headerLine == null) {
            return;
        }
        Map<String, Integer> cols = indexColumns(headerLine);
        int stopIdIdx = requireCol(cols, "stop_id", "stops.txt");
        int stopNameIdx = cols.getOrDefault("stop_name", -1);
        int latIdx = cols.getOrDefault("stop_lat", -1);
        int lonIdx = cols.getOrDefault("stop_lon", -1);
        int parentStationIdx = cols.getOrDefault("parent_station", -1);

        String line;
        while ((line = reader.readLine()) != null) {
            if (line.isBlank()) {
                continue;
            }
            List<String> row = splitCsvLine(line);
            String stopId = blankToNull(getCol(row, stopIdIdx));
            if (stopId == null) {
                continue;
            }
            String stopName = blankToNull(getCol(row, stopNameIdx));
            Double lat = parseNullableDouble(getCol(row, latIdx));
            Double lon = parseNullableDouble(getCol(row, lonIdx));
            String parentStation = blankToNull(getCol(row, parentStationIdx));

            StopDto stopDto = new StopDto(stopId, stopName, lat, lon);
            if (stopsById.putIfAbsent(stopId, stopDto) == null) {
                String groupKey = toStopGroupKey(stopId, stopName, parentStation);
                groupKeyByStopId.put(stopId, groupKey);

                List<String> members = stopIdsByGroupKey.computeIfAbsent(groupKey, _ -> new ArrayList<>());
                if (!members.contains(stopId)) {
                    members.add(stopId);
                }

                String cleanName = stripTrailingParentheses(stopName);
                StopDto displayDto = (cleanName != null && !cleanName.equals(stopName))
                        ? new StopDto(stopId, cleanName, lat, lon)
                        : stopDto;
                representativeStopByGroupKey.putIfAbsent(groupKey, displayDto);
            }
        }
    }

    private void parseTrips(
            InputStream in,
            Map<String, String> tripToRoute,
            Map<String, TripMeta> tripMetaById,
            Map<String, List<String>> tripIdsByRouteId)
            throws IOException {
        BufferedReader reader = utf8Reader(in);
        String headerLine = reader.readLine();
        if (headerLine == null) {
            return;
        }
        Map<String, Integer> cols = indexColumns(headerLine);
        int routeIdIdx = requireCol(cols, "route_id", "trips.txt");
        int tripIdIdx = requireCol(cols, "trip_id", "trips.txt");
        int directionIdx = cols.getOrDefault("direction_id", -1);
        int shapeIdx = cols.getOrDefault("shape_id", -1);

        String line;
        while ((line = reader.readLine()) != null) {
            if (line.isBlank()) {
                continue;
            }
            List<String> row = splitCsvLine(line);
            String tripId = blankToNull(getCol(row, tripIdIdx));
            String routeId = blankToNull(getCol(row, routeIdIdx));
            if (tripId != null && routeId != null) {
                String directionId = blankToNull(getCol(row, directionIdx));
                String shapeId = blankToNull(getCol(row, shapeIdx));

                tripToRoute.put(tripId, routeId);
                tripMetaById.put(tripId, new TripMeta(routeId, directionId, shapeId));
                tripIdsByRouteId.computeIfAbsent(routeId, _ -> new ArrayList<>());
                List<String> routeTrips = tripIdsByRouteId.get(routeId);
                if (!routeTrips.contains(tripId)) {
                    routeTrips.add(tripId);
                }
            }
        }
    }

    private void parseStopTimes(InputStream in, Map<String, List<StopTimeEntry>> rawByTrip) throws IOException {
        BufferedReader reader = utf8Reader(in);
        String headerLine = reader.readLine();
        if (headerLine == null) {
            return;
        }
        Map<String, Integer> cols = indexColumns(headerLine);
        int tripIdIdx = requireCol(cols, "trip_id", "stop_times.txt");
        int stopIdIdx = requireCol(cols, "stop_id", "stop_times.txt");
        int seqIdx = requireCol(cols, "stop_sequence", "stop_times.txt");

        String line;
        while ((line = reader.readLine()) != null) {
            if (line.isBlank()) {
                continue;
            }
            List<String> row = splitCsvLine(line);
            String tripId = blankToNull(getCol(row, tripIdIdx));
            String stopId = blankToNull(getCol(row, stopIdIdx));
            String seqRaw = blankToNull(getCol(row, seqIdx));
            if (tripId != null && stopId != null && seqRaw != null) {
                int seq = Integer.parseInt(seqRaw);
                rawByTrip.computeIfAbsent(tripId, _ -> new ArrayList<>()).add(new StopTimeEntry(stopId, seq));
            }
        }
    }

    private void parseShapes(InputStream in, Map<String, List<ShapePointEntry>> rawByShapeId) throws IOException {
        BufferedReader reader = utf8Reader(in);
        String headerLine = reader.readLine();
        if (headerLine == null) {
            return;
        }
        Map<String, Integer> cols = indexColumns(headerLine);
        int shapeIdIdx = requireCol(cols, "shape_id", "shapes.txt");
        int latIdx = requireCol(cols, "shape_pt_lat", "shapes.txt");
        int lonIdx = requireCol(cols, "shape_pt_lon", "shapes.txt");
        int seqIdx = requireCol(cols, "shape_pt_sequence", "shapes.txt");

        String line;
        while ((line = reader.readLine()) != null) {
            if (line.isBlank()) {
                continue;
            }
            List<String> row = splitCsvLine(line);
            String shapeId = blankToNull(getCol(row, shapeIdIdx));
            Double lat = parseNullableDouble(getCol(row, latIdx));
            Double lon = parseNullableDouble(getCol(row, lonIdx));
            Integer seq = parseNullableInt(getCol(row, seqIdx));
            if (shapeId != null && lat != null && lon != null && seq != null) {
                rawByShapeId
                        .computeIfAbsent(shapeId, _ -> new ArrayList<>())
                        .add(new ShapePointEntry(new GeoPointDto(lat, lon), seq));
            }
        }
    }

    private String toStopGroupKey(String stopId, String stopName, String parentStation) {
        if (parentStation != null) {
            return "PARENT:" + parentStation;
        }
        String baseName = stripTrailingParentheses(stopName);
        if (baseName != null && !baseName.isBlank()) {
            return "NAME:" + baseName.toLowerCase(Locale.ROOT);
        }
        return "STOP:" + stopId;
    }

    private String stripTrailingParentheses(String stopName) {
        if (stopName == null) {
            return null;
        }

        String trimmed = stopName.trim();
        if (!trimmed.endsWith(")")) {
            return trimmed.isEmpty() ? stopName : trimmed;
        }

        int openIdx = trimmed.lastIndexOf('(');
        if (openIdx < 0) {
            return stopName;
        }

        String beforeOpen = trimmed.substring(0, openIdx).trim();
        return beforeOpen.isEmpty() ? stopName : beforeOpen;
    }

    private BufferedReader utf8Reader(InputStream in) {
        return new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
    }

    private Map<String, Integer> indexColumns(String headerLine) {
        List<String> headers = splitCsvLine(headerLine);
        Map<String, Integer> map = new HashMap<>(headers.size());
        for (int i = 0; i < headers.size(); i++) {
            String name = headers.get(i).replace("\uFEFF", "").trim();
            map.put(name, i);
        }
        return map;
    }

    private int requireCol(Map<String, Integer> cols, String name, String file) throws IOException {
        Integer idx = cols.get(name);
        if (idx == null) {
            throw new IOException("Missing required column '" + name + "' in " + file);
        }
        return idx;
    }

    private String getCol(List<String> row, int index) {
        return index >= 0 && index < row.size() ? row.get(index) : null;
    }

    private String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private Integer parseNullableInt(String raw) {
        String clean = blankToNull(raw);
        return clean != null ? Integer.parseInt(clean) : null;
    }

    private Double parseNullableDouble(String raw) {
        String clean = blankToNull(raw);
        return clean != null ? Double.parseDouble(clean) : null;
    }

    private String nonNullOrEmpty(String value) {
        return value != null ? value : "";
    }

    private boolean containsIgnoreCase(String value, String lowerQuery) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(lowerQuery);
    }

    private String extractFileName(String entryName) {
        String normalized = entryName.replace('\\', '/');
        int slashIdx = normalized.lastIndexOf('/');
        return slashIdx >= 0 ? normalized.substring(slashIdx + 1) : normalized;
    }

    private String normalizeKey(String value) {
        return value.trim().toUpperCase(Locale.ROOT);
    }

    private List<String> splitCsvLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (ch == ',' && !inQuotes) {
                fields.add(current.toString());
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }
        fields.add(current.toString());
        return fields;
    }

    private record TripMeta(String routeId, String directionId, String shapeId) {}

    private record StopTimeEntry(String stopId, int stopSequence) {}

    private record ShapePointEntry(GeoPointDto point, int sequence) {}

    private record CatalogSnapshot(
            Instant loadedAt,
            Map<String, String> routeIdByShortName,
            Map<String, String> shortNameByRouteId,
            Map<String, RouteDto> routesById,
            Map<String, StopDto> stopsById,
            List<RouteDto> routes,
            List<StopDto> stops,
            List<StopDto> deduplicatedStops,
            Map<String, String> groupKeyByStopId,
            Map<String, List<String>> stopIdsByGroupKey,
            Map<String, String> routeIdByTripId,
            Map<String, TripMeta> tripMetaById,
            Map<String, List<String>> tripIdsByRouteId,
            Map<String, List<String>> orderedStopIdsByTripId,
            Map<String, List<GeoPointDto>> pointsByShapeId) {
        static CatalogSnapshot empty() {
            return new CatalogSnapshot(
                    null, Map.of(), Map.of(), Map.of(), Map.of(), List.of(), List.of(), List.of(), Map.of(), Map.of(),
                    Map.of(), Map.of(), Map.of(), Map.of(), Map.of());
        }
    }
}
