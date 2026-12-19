package ua.garage.lelviv.fine.entity;

public enum FineType {
    PARKING,
    TRAFFIC_RULES,
    PUBLIC_TRANSPORT,
    OTHER;

    public boolean requiresLicensePlate() {
        return this == PARKING || this == TRAFFIC_RULES;
    }
}
