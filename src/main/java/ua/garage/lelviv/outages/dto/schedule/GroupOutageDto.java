package ua.garage.lelviv.outages.dto.schedule;

import java.util.List;

public record GroupOutageDto(String group, List<OutageIntervalDto> intervals) {}
