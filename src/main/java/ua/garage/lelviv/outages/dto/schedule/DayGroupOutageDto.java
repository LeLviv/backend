package ua.garage.lelviv.outages.dto.schedule;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record DayGroupOutageDto(LocalDate date, LocalDateTime updatedAt, List<OutageIntervalDto> intervals) {}
