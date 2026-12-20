package ua.garage.lelviv.parking.dto;

public record ParkingLotResponse(
        Long id,
        String displayName,
        String street,
        String locator,
        Short zone,
        Long hourlyRateKopiyok,
        String openingHours,
        Double lat,
        Double lon) {}
