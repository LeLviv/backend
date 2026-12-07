package ua.garage.lelviv.outages.dto.schedule;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record GroupChangeInfoDto(
        Instant lastChangedAt,
        LocalDate previousTodayDate,
        List<OutageIntervalDto> previousTodayIntervals,
        LocalDate previousTomorrowDate,
        List<OutageIntervalDto> previousTomorrowIntervals) {}
