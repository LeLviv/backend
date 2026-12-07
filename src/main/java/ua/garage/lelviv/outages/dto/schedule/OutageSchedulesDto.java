package ua.garage.lelviv.outages.dto.schedule;

import java.util.Map;

public record OutageSchedulesDto(
        OutageScheduleDto today, OutageScheduleDto tomorrow, Map<String, GroupChangeInfoDto> changes) {}
