package ua.garage.lelviv.outages.dto.schedule;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record OutageScheduleDto(LocalDate date, LocalDateTime updatedAt, List<GroupOutageDto> groups) {}
