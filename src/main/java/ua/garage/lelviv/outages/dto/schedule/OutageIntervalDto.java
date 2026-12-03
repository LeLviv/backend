package ua.garage.lelviv.outages.dto.schedule;

import java.time.LocalTime;

public record OutageIntervalDto(LocalTime from, LocalTime to) {}
