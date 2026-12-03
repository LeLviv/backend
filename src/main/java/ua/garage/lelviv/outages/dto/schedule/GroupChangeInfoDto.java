package ua.garage.lelviv.outages.dto.schedule;

import java.time.Instant;
import java.util.List;

public record GroupChangeInfoDto(
        Instant lastChangedAt,
        List<OutageIntervalDto> previousTodayIntervals,
        List<OutageIntervalDto> previousTomorrowIntervals) {}
