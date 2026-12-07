package ua.garage.lelviv.outages.dto.schedule;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalTime;

public record OutageIntervalDto(
        @JsonFormat(pattern = "HH:mm") LocalTime from,
        @JsonFormat(pattern = "HH:mm") LocalTime to) {}
