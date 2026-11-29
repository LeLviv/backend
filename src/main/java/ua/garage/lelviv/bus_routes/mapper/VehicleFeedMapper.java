package ua.garage.lelviv.bus_routes.mapper;

import com.google.transit.realtime.GtfsRealtime;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;
import ua.garage.lelviv.bus_routes.entity.VehicleFeedDto;

@Component
public class VehicleFeedMapper {

    public VehicleFeedDto toDto(GtfsRealtime.FeedMessage feed) {
        GtfsRealtime.FeedHeader header = feed.getHeader();

        Instant feedTimestamp = header.hasTimestamp() ? Instant.ofEpochSecond(header.getTimestamp()) : null;

        String version = header.hasGtfsRealtimeVersion() ? header.getGtfsRealtimeVersion() : null;

        List<VehicleFeedDto.VehiclePositionDto> vehicles = feed.getEntityList().stream()
                .filter(GtfsRealtime.FeedEntity::hasVehicle)
                .map(entity -> toVehicleDto(entity.getId(), entity.getVehicle()))
                .toList();

        return new VehicleFeedDto(feedTimestamp, version, vehicles);
    }

    public VehicleFeedDto.VehiclePositionDto toVehicleDto(String entityId, GtfsRealtime.VehiclePosition vp) {
        Instant recordedAt = vp.hasTimestamp() ? Instant.ofEpochSecond(vp.getTimestamp()) : null;

        String currentStatus = vp.hasCurrentStatus() ? vp.getCurrentStatus().name() : null;

        String stopId = vp.hasStopId() ? vp.getStopId() : null;
        Integer stopSequence = vp.hasCurrentStopSequence() ? vp.getCurrentStopSequence() : null;

        return new VehicleFeedDto.VehiclePositionDto(
                entityId,
                toVehicleInfo(vp.getVehicle()),
                toTripInfo(vp.getTrip()),
                toGeoPosition(vp.getPosition()),
                currentStatus,
                stopId,
                stopSequence,
                recordedAt);
    }

    private VehicleFeedDto.VehicleInfo toVehicleInfo(GtfsRealtime.VehicleDescriptor vehicle) {
        return new VehicleFeedDto.VehicleInfo(
                vehicle.hasId() ? vehicle.getId() : null,
                vehicle.hasLabel() ? vehicle.getLabel() : null,
                vehicle.hasLicensePlate() ? vehicle.getLicensePlate() : null);
    }

    private VehicleFeedDto.TripInfo toTripInfo(GtfsRealtime.TripDescriptor trip) {
        return new VehicleFeedDto.TripInfo(
                trip.hasTripId() ? trip.getTripId() : null,
                trip.hasRouteId() ? trip.getRouteId() : null,
                trip.hasDirectionId() ? trip.getDirectionId() : null,
                trip.hasStartTime() ? trip.getStartTime() : null,
                trip.hasStartDate() ? trip.getStartDate() : null,
                trip.hasScheduleRelationship() ? trip.getScheduleRelationship().name() : null);
    }

    private VehicleFeedDto.GeoPosition toGeoPosition(GtfsRealtime.Position pos) {
        BigDecimal lat = pos.hasLatitude() ? roundCoord(pos.getLatitude()) : null;
        BigDecimal lon = pos.hasLongitude() ? roundCoord(pos.getLongitude()) : null;

        Double bearing = pos.hasBearing() ? Double.valueOf(Float.toString(pos.getBearing())) : null;

        Double speed = pos.hasSpeed() ? Double.valueOf(Float.toString(pos.getSpeed())) : null;

        Double odometer = pos.hasOdometer() ? Double.valueOf(Double.toString(pos.getOdometer())) : null;

        return new VehicleFeedDto.GeoPosition(lat, lon, bearing, speed, odometer);
    }

    private BigDecimal roundCoord(float value) {
        return BigDecimal.valueOf(Double.parseDouble(Float.toString(value))).setScale(6, RoundingMode.HALF_UP);
    }
}
