package ua.garage.lelviv.outages.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import ua.garage.lelviv.common.exception.ExceptionProperties;
import ua.garage.lelviv.common.exception.ProblemDetailFactory;
import ua.garage.lelviv.outages.dto.schedule.DayGroupOutageDto;
import ua.garage.lelviv.outages.dto.schedule.GroupChangeInfoDto;
import ua.garage.lelviv.outages.dto.schedule.GroupOutageDto;
import ua.garage.lelviv.outages.dto.schedule.OutageGroupSchedulesDto;
import ua.garage.lelviv.outages.dto.schedule.OutageIntervalDto;
import ua.garage.lelviv.outages.dto.schedule.OutageScheduleDto;
import ua.garage.lelviv.outages.dto.schedule.OutageSchedulesDto;
import ua.garage.lelviv.outages.exception.LoeOutagesExceptionHandler;
import ua.garage.lelviv.outages.exception.OutageGroupNotFoundException;
import ua.garage.lelviv.outages.service.LoeOutagesService;

@ExtendWith(MockitoExtension.class)
class OutagesControllerTest {

    @Mock
    private LoeOutagesService outagesService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        OutagesController controller = new OutagesController(outagesService);
        LoeOutagesExceptionHandler exceptionHandler = new LoeOutagesExceptionHandler(
                new ProblemDetailFactory(new ExceptionProperties("https://lelviv.pp.ua/errors")));
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(exceptionHandler)
                .build();
    }

    @Test
    void getAllGroupOutagesReturnsAllGroups() throws Exception {
        OutageScheduleDto today = new OutageScheduleDto(
                LocalDate.of(2026, 12, 3),
                LocalDateTime.of(2026, 12, 2, 20, 44),
                List.of(
                        new GroupOutageDto(
                                "1.1", List.of(new OutageIntervalDto(LocalTime.of(8, 0), LocalTime.of(11, 30)))),
                        new GroupOutageDto(
                                "2.1", List.of(new OutageIntervalDto(LocalTime.of(18, 0), LocalTime.of(21, 0))))));
        when(outagesService.getSchedules()).thenReturn(new OutageSchedulesDto(today, null, Map.of()));

        mockMvc.perform(get("/api/v1/outages"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "max-age=60, public"))
                .andExpect(jsonPath("$.today.groups.length()").value(2))
                .andExpect(jsonPath("$.today.groups[0].group").value("1.1"))
                .andExpect(jsonPath("$.tomorrow").doesNotExist());
    }

    @Test
    void getSelectedGroupOutagesReturnsFilteredGroups() throws Exception {
        OutageScheduleDto filtered = new OutageScheduleDto(
                LocalDate.of(2026, 12, 3),
                LocalDateTime.of(2026, 12, 2, 20, 44),
                List.of(new GroupOutageDto(
                        "1.1", List.of(new OutageIntervalDto(LocalTime.of(8, 0), LocalTime.of(11, 30))))));
        when(outagesService.getSchedulesForGroups(List.of("1.1", "2.1")))
                .thenReturn(new OutageSchedulesDto(filtered, null, Map.of()));

        mockMvc.perform(get("/api/v1/outages/groups").param("groups", "1.1", "2.1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.today.groups.length()").value(1))
                .andExpect(jsonPath("$.today.groups[0].group").value("1.1"));
    }

    @Test
    void getGroupOutagesReturnsSingleGroup() throws Exception {
        DayGroupOutageDto today = new DayGroupOutageDto(
                LocalDate.of(2026, 12, 3),
                LocalDateTime.of(2026, 12, 2, 20, 44),
                List.of(new OutageIntervalDto(LocalTime.of(8, 0), LocalTime.of(11, 30))));
        GroupChangeInfoDto changeInfo = new GroupChangeInfoDto(
                Instant.parse("2026-12-03T01:00:00Z"),
                List.of(new OutageIntervalDto(LocalTime.of(8, 0), LocalTime.of(10, 0))),
                null);
        when(outagesService.getGroupSchedules("1.1"))
                .thenReturn(new OutageGroupSchedulesDto("1.1", today, null, changeInfo));

        mockMvc.perform(get("/api/v1/outages/groups/1.1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.group").value("1.1"))
                .andExpect(jsonPath("$.today.intervals[0].from").value("08:00:00"))
                .andExpect(jsonPath("$.changeInfo.previousTodayIntervals[0].to").value("10:00:00"));
    }

    @Test
    void getGroupOutagesReturnsNotFoundWhenGroupMissing() throws Exception {
        when(outagesService.getGroupSchedules("9.9"))
                .thenThrow(new OutageGroupNotFoundException("Outage group not found: 9.9"));

        mockMvc.perform(get("/api/v1/outages/groups/9.9"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Outage Group Not Found"));
    }
}
