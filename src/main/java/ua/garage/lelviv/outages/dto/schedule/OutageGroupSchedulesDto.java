package ua.garage.lelviv.outages.dto.schedule;

public record OutageGroupSchedulesDto(
        String group, DayGroupOutageDto today, DayGroupOutageDto tomorrow, GroupChangeInfoDto changeInfo) {}
