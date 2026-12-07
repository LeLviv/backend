package ua.garage.lelviv.outages.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;
import ua.garage.lelviv.outages.client.LoeMenusClient;
import ua.garage.lelviv.outages.config.LoeOutagesProperties;
import ua.garage.lelviv.outages.dto.schedule.GroupOutageDto;
import ua.garage.lelviv.outages.dto.schedule.OutageScheduleDto;
import ua.garage.lelviv.outages.dto.schedule.OutageSchedulesDto;
import ua.garage.lelviv.outages.exception.LoeOutagesFetchException;
import ua.garage.lelviv.outages.exception.LoeOutagesParseException;
import ua.garage.lelviv.outages.parser.LoeMenuStreamParser;
import ua.garage.lelviv.outages.parser.LoeScheduleHtmlParser;

class LoeOutagesServiceTest {

    private static final String SAMPLE_RESPONSE = """
            {
              "hydra:member": [
                {
                  "menuItems": [
                    {
                      "name": "Today",
                      "slug": "/media/mobile.png",
                      "imageUrl": "/media/desktop.png",
                      "rawHtml": "<div><p><b>Графік погодинних відключень на 03.12.2026</b></p><p><b>Інформація станом на 20:44 02.12.2026</b></p><p>Група 1.1. Електроенергії немає з 08:00 до 11:30.</p></div>"
                    },
                    {
                      "name": "Arhiv",
                      "children": [{"id": 1}, {"id": 2}]
                    }
                  ]
                }
              ]
            }
            """;

    private MockRestServiceServer mockServer;
    private RestClient.Builder restClientBuilder;
    private LoeOutagesService service;

    @BeforeEach
    void setUp() {
        restClientBuilder = RestClient.builder()
                .baseUrl("https://api.loe.lviv.ua")
                .defaultHeader(HttpHeaders.ACCEPT_ENCODING, "gzip");
        mockServer = MockRestServiceServer.bindTo(restClientBuilder).build();

        service = createService(Duration.ZERO);
    }

    private LoeOutagesService createService(Duration cacheTtl) {
        LoeOutagesProperties properties = new LoeOutagesProperties(
                "https://api.loe.lviv.ua",
                "/api/menus",
                "photo-grafic",
                Duration.ofSeconds(3),
                Duration.ofSeconds(10),
                cacheTtl);
        LoeMenuStreamParser streamParser =
                new LoeMenuStreamParser(JsonMapper.builder().build());
        LoeScheduleHtmlParser htmlParser = new LoeScheduleHtmlParser();
        LoeMenusClient menusClient = new LoeMenusClient(restClientBuilder.build(), properties, streamParser);

        return new LoeOutagesService(menusClient, properties, htmlParser);
    }

    @Test
    void getTodayScheduleDecompressesGzipAndParsesSchedule() throws IOException {
        byte[] gzipped = gzip(SAMPLE_RESPONSE);
        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.CONTENT_ENCODING, "gzip");

        mockServer
                .expect(requestTo("https://api.loe.lviv.ua/api/menus?page=1&type=photo-grafic"))
                .andExpect(header(HttpHeaders.ACCEPT_ENCODING, "gzip"))
                .andRespond(withSuccess(gzipped, MediaType.APPLICATION_JSON).headers(headers));

        OutageScheduleDto schedule = service.getTodaySchedule();

        assertThat(schedule.date()).isEqualTo(LocalDate.of(2026, 12, 3));
        assertThat(schedule.groups()).hasSize(1);
        assertThat(schedule.groups().getFirst().group()).isEqualTo("1.1");
        mockServer.verify();
    }

    @Test
    void getSchedulesForGroupsFiltersSingleGroupAndBlankParam() {
        mockServer
                .expect(requestTo("https://api.loe.lviv.ua/api/menus?page=1&type=photo-grafic"))
                .andRespond(withSuccess(SAMPLE_RESPONSE, MediaType.APPLICATION_JSON));
        mockServer
                .expect(requestTo("https://api.loe.lviv.ua/api/menus?page=1&type=photo-grafic"))
                .andRespond(withSuccess(SAMPLE_RESPONSE, MediaType.APPLICATION_JSON));

        OutageSchedulesDto single = service.getSchedulesForGroups(java.util.List.of(" 1.1 "));
        assertThat(single.today().groups()).extracting(GroupOutageDto::group).containsExactly("1.1");

        OutageSchedulesDto all = service.getSchedulesForGroups(java.util.List.of(" "));
        assertThat(all.today().groups()).hasSize(1);
        mockServer.verify();
    }

    @Test
    void getTodayScheduleThrowsFetchExceptionOnServerError() {
        mockServer
                .expect(requestTo("https://api.loe.lviv.ua/api/menus?page=1&type=photo-grafic"))
                .andRespond(withServerError());

        assertThatThrownBy(() -> service.getTodaySchedule())
                .isInstanceOf(LoeOutagesFetchException.class)
                .hasMessageContaining("500");
        mockServer.verify();
    }

    @Test
    void getTodayScheduleThrowsParseExceptionWhenTodayMissing() {
        String withoutToday = """
                {"hydra:member": [{"menuItems": [{"name": "Tomorrow", "children": []}]}]}
                """;
        mockServer
                .expect(requestTo("https://api.loe.lviv.ua/api/menus?page=1&type=photo-grafic"))
                .andRespond(withSuccess(withoutToday, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> service.getTodaySchedule())
                .isInstanceOf(LoeOutagesParseException.class)
                .hasMessageContaining("Today");
        mockServer.verify();
    }

    @Test
    void getSchedulesReturnsTodayAndNullTomorrowWhenTomorrowIsEmpty() {
        String response = """
                [
                  {
                    "menuItems": [
                      {
                        "name": "Today",
                        "rawHtml": "<div><p><b>Графік погодинних відключень на 03.12.2026</b></p><p>Група 1.1. Електроенергії немає з 08:00 до 11:30.</p></div>"
                      },
                      {"name": "Arhiv", "children": [{"id": 1}]},
                      {"name": "Tomorrow", "rawHtml": ""}
                    ]
                  }
                ]
                """;
        mockServer
                .expect(requestTo("https://api.loe.lviv.ua/api/menus?page=1&type=photo-grafic"))
                .andRespond(withSuccess(response, MediaType.APPLICATION_JSON));

        OutageSchedulesDto schedules = service.getSchedules();

        assertThat(schedules.today().date()).isEqualTo(LocalDate.of(2026, 12, 3));
        assertThat(schedules.tomorrow()).isNull();
        mockServer.verify();
    }

    @Test
    void getTomorrowScheduleReturnsParsedScheduleWhenPublished() {
        String response = """
                [
                  {
                    "menuItems": [
                      {
                        "name": "Today",
                        "rawHtml": "<div><p><b>Графік погодинних відключень на 03.12.2026</b></p><p>Група 1.1. Електроенергії немає з 08:00 до 11:30.</p></div>"
                      },
                      {"name": "Arhiv", "children": [{"id": 1}]},
                      {
                        "name": "Tomorrow",
                        "rawHtml": "<div><p><b>Графік погодинних відключень на 04.12.2026</b></p><p>Група 1.1. Електроенергії немає з 12:00 до 15:00.</p></div>"
                      }
                    ]
                  }
                ]
                """;
        mockServer
                .expect(requestTo("https://api.loe.lviv.ua/api/menus?page=1&type=photo-grafic"))
                .andRespond(withSuccess(response, MediaType.APPLICATION_JSON));

        OutageScheduleDto tomorrow = service.getTomorrowSchedule().orElseThrow();

        assertThat(tomorrow.date()).isEqualTo(LocalDate.of(2026, 12, 4));
        assertThat(tomorrow.groups()).hasSize(1);
        mockServer.verify();
    }

    @Test
    void getSchedulesForGroupsFiltersTodayAndTomorrow() {
        String response = """
                [
                  {
                    "menuItems": [
                      {
                        "name": "Today",
                        "rawHtml": "<div><p><b>Графік погодинних відключень на 03.12.2026</b></p><p>Група 1.1. Електроенергії немає з 08:00 до 11:30.</p><p>Група 2.1. Електроенергії немає з 18:00 до 21:00.</p></div>"
                      },
                      {
                        "name": "Tomorrow",
                        "rawHtml": "<div><p><b>Графік погодинних відключень на 04.12.2026</b></p><p>Група 1.1. Електроенергії немає з 12:00 до 15:00.</p><p>Група 3.1. Електроенергії немає з 15:00 до 18:00.</p></div>"
                      }
                    ]
                  }
                ]
                """;
        mockServer
                .expect(requestTo("https://api.loe.lviv.ua/api/menus?page=1&type=photo-grafic"))
                .andRespond(withSuccess(response, MediaType.APPLICATION_JSON));

        OutageSchedulesDto filtered = service.getSchedulesForGroups(java.util.List.of("1.1", "3.1"));

        assertThat(filtered.today().groups()).extracting(GroupOutageDto::group).containsExactly("1.1");
        assertThat(filtered.tomorrow().groups())
                .extracting(GroupOutageDto::group)
                .containsExactly("1.1", "3.1");
        mockServer.verify();
    }

    @Test
    void getSchedulesUsesETagAndReturnsCachedDataOn304NotModified() {
        HttpHeaders etagHeaders = new HttpHeaders();
        etagHeaders.setETag("\"v1\"");

        mockServer
                .expect(requestTo("https://api.loe.lviv.ua/api/menus?page=1&type=photo-grafic"))
                .andRespond(
                        withSuccess(SAMPLE_RESPONSE, MediaType.APPLICATION_JSON).headers(etagHeaders));
        mockServer
                .expect(requestTo("https://api.loe.lviv.ua/api/menus?page=1&type=photo-grafic"))
                .andExpect(header(HttpHeaders.IF_NONE_MATCH, "\"v1\""))
                .andRespond(withStatus(HttpStatus.NOT_MODIFIED));

        OutageSchedulesDto first = service.getSchedules();
        OutageSchedulesDto second = service.getSchedules();

        assertThat(second).isEqualTo(first);
        mockServer.verify();
    }

    @Test
    void getSchedulesUsesInMemoryCacheWithinTtlWithoutCallingApi() {
        LoeOutagesService cachedService = createService(Duration.ofMinutes(5));
        mockServer
                .expect(requestTo("https://api.loe.lviv.ua/api/menus?page=1&type=photo-grafic"))
                .andRespond(withSuccess(SAMPLE_RESPONSE, MediaType.APPLICATION_JSON));

        OutageSchedulesDto first = cachedService.getSchedules();
        OutageSchedulesDto second = cachedService.getSchedules();

        assertThat(second).isEqualTo(first);
        mockServer.verify();
    }

    @Test
    void getSchedulesReturnsStaleCacheWhenRefreshFails() {
        mockServer
                .expect(requestTo("https://api.loe.lviv.ua/api/menus?page=1&type=photo-grafic"))
                .andRespond(withSuccess(SAMPLE_RESPONSE, MediaType.APPLICATION_JSON));
        mockServer
                .expect(requestTo("https://api.loe.lviv.ua/api/menus?page=1&type=photo-grafic"))
                .andRespond(withServerError());

        OutageSchedulesDto first = service.getSchedules();
        OutageSchedulesDto fallback = service.getSchedules();

        assertThat(fallback).isEqualTo(first);
        mockServer.verify();
    }

    @Test
    void getSchedulesReturnsStaleCacheWhenParseFails() {
        mockServer
                .expect(requestTo("https://api.loe.lviv.ua/api/menus?page=1&type=photo-grafic"))
                .andRespond(withSuccess(SAMPLE_RESPONSE, MediaType.APPLICATION_JSON));
        mockServer
                .expect(requestTo("https://api.loe.lviv.ua/api/menus?page=1&type=photo-grafic"))
                .andRespond(withSuccess("{broken-json", MediaType.APPLICATION_JSON));

        OutageSchedulesDto first = service.getSchedules();
        OutageSchedulesDto fallback = service.getSchedules();

        assertThat(fallback).isEqualTo(first);
        mockServer.verify();
    }

    @Test
    void getSchedulesThrowsWhenCircuitBreakerOpenAndNoCache() {
        io.github.resilience4j.circuitbreaker.CircuitBreaker cb =
                io.github.resilience4j.circuitbreaker.CircuitBreaker.ofDefaults("test-cb");
        cb.transitionToOpenState();
        LoeMenusClient mockClient = org.mockito.Mockito.mock(LoeMenusClient.class);
        org.mockito.Mockito.when(mockClient.fetchMenus(null))
                .thenThrow(
                        io.github.resilience4j.circuitbreaker.CallNotPermittedException.createCallNotPermittedException(
                                cb));

        LoeOutagesProperties properties = new LoeOutagesProperties(
                "https://api.loe.lviv.ua",
                "/api/menus",
                "photo-grafic",
                Duration.ofSeconds(3),
                Duration.ofSeconds(10),
                Duration.ZERO);
        LoeOutagesService cbService = new LoeOutagesService(mockClient, properties, new LoeScheduleHtmlParser());

        assertThatThrownBy(cbService::getSchedules)
                .isInstanceOf(LoeOutagesFetchException.class)
                .hasMessageContaining("temporarily unavailable");
    }

    @Test
    void getSchedulesTracksPerGroupChangesWhenScheduleUpdates() {
        String initial = """
                [
                  {
                    "menuItems": [
                      {
                        "name": "Today",
                        "rawHtml": "<div><p><b>Графік погодинних відключень на 03.12.2026</b></p><p>Група 1.1. Електроенергії немає з 08:00 до 11:30.</p><p>Група 1.2. Електроенергії немає з 11:30 до 15:00.</p></div>"
                      }
                    ]
                  }
                ]
                """;
        String updated = """
                [
                  {
                    "menuItems": [
                      {
                        "name": "Today",
                        "rawHtml": "<div><p><b>Графік погодинних відключень на 03.12.2026</b></p><p>Група 1.1. Електроенергії немає з 08:00 до 12:30.</p><p>Група 1.2. Електроенергії немає з 11:30 до 15:00.</p></div>"
                      }
                    ]
                  }
                ]
                """;
        mockServer
                .expect(requestTo("https://api.loe.lviv.ua/api/menus?page=1&type=photo-grafic"))
                .andRespond(withSuccess(initial, MediaType.APPLICATION_JSON));
        mockServer
                .expect(requestTo("https://api.loe.lviv.ua/api/menus?page=1&type=photo-grafic"))
                .andRespond(withSuccess(updated, MediaType.APPLICATION_JSON));

        LoeOutagesService trackedService = createService(Duration.ofMinutes(5));
        OutageSchedulesDto first = trackedService.getSchedules();
        assertThat(first.changes()).isEmpty();

        OutageSchedulesDto second = trackedService.refreshSchedules();
        assertThat(second.changes()).containsOnlyKeys("1.1");
        assertThat(second.changes().get("1.1").lastChangedAt()).isNotNull();
        assertThat(second.changes().get("1.1").previousTodayDate()).isEqualTo(LocalDate.of(2026, 12, 3));
        assertThat(second.changes().get("1.1").previousTomorrowDate()).isNull();
        assertThat(second.changes().get("1.1").previousTodayIntervals())
                .containsExactly(new ua.garage.lelviv.outages.dto.schedule.OutageIntervalDto(
                        java.time.LocalTime.of(8, 0), java.time.LocalTime.of(11, 30)));
        assertThat(trackedService
                        .getSchedulesForGroups(java.util.List.of("1.1"))
                        .changes())
                .containsOnlyKeys("1.1");
        assertThat(trackedService
                        .getSchedulesForGroups(java.util.List.of("1.2"))
                        .changes())
                .isEmpty();
        mockServer.verify();
    }

    @Test
    void refreshSchedulesDoesNotRecordChangesOnMidnightRolloverWhenUnchanged() {
        String beforeMidnight = """
                [
                  {
                    "menuItems": [
                      {
                        "name": "Today",
                        "rawHtml": "<div><p><b>Графік погодинних відключень на 03.12.2026</b></p><p>Група 1.1. Електроенергії немає з 08:00 до 11:30.</p></div>"
                      },
                      {
                        "name": "Tomorrow",
                        "rawHtml": "<div><p><b>Графік погодинних відключень на 04.12.2026</b></p><p>Група 1.1. Електроенергії немає з 12:00 до 15:00.</p></div>"
                      }
                    ]
                  }
                ]
                """;
        String afterMidnight = """
                [
                  {
                    "menuItems": [
                      {
                        "name": "Today",
                        "rawHtml": "<div><p><b>Графік погодинних відключень на 04.12.2026</b></p><p>Група 1.1. Електроенергії немає з 12:00 до 15:00.</p></div>"
                      },
                      {
                        "name": "Tomorrow",
                        "rawHtml": ""
                      }
                    ]
                  }
                ]
                """;
        mockServer
                .expect(requestTo("https://api.loe.lviv.ua/api/menus?page=1&type=photo-grafic"))
                .andRespond(withSuccess(beforeMidnight, MediaType.APPLICATION_JSON));
        mockServer
                .expect(requestTo("https://api.loe.lviv.ua/api/menus?page=1&type=photo-grafic"))
                .andRespond(withSuccess(afterMidnight, MediaType.APPLICATION_JSON));

        LoeOutagesService trackedService = createService(Duration.ofMinutes(5));
        trackedService.getSchedules();
        OutageSchedulesDto rolledOver = trackedService.refreshSchedules();

        assertThat(rolledOver.today().date()).isEqualTo(LocalDate.of(2026, 12, 4));
        assertThat(rolledOver.tomorrow()).isNull();
        assertThat(rolledOver.changes()).isEmpty();
        mockServer.verify();
    }

    @Test
    void refreshSchedulesRecordsChangesOnMidnightRolloverWhenIntervalsDiffer() {
        String beforeMidnight = """
                [
                  {
                    "menuItems": [
                      {
                        "name": "Today",
                        "rawHtml": "<div><p><b>Графік погодинних відключень на 03.12.2026</b></p><p>Група 1.1. Електроенергії немає з 08:00 до 11:30.</p><p>Група 1.2. Електроенергії немає з 11:30 до 15:00.</p></div>"
                      },
                      {
                        "name": "Tomorrow",
                        "rawHtml": "<div><p><b>Графік погодинних відключень на 04.12.2026</b></p><p>Група 1.1. Електроенергії немає з 12:00 до 15:00.</p><p>Група 1.2. Електроенергії немає з 15:00 до 18:00.</p></div>"
                      }
                    ]
                  }
                ]
                """;
        String afterMidnightModified = """
                [
                  {
                    "menuItems": [
                      {
                        "name": "Today",
                        "rawHtml": "<div><p><b>Графік погодинних відключень на 04.12.2026</b></p><p>Група 1.1. Електроенергії немає з 12:00 до 16:30.</p><p>Група 1.2. Електроенергії немає з 15:00 до 18:00.</p></div>"
                      },
                      {
                        "name": "Tomorrow",
                        "rawHtml": ""
                      }
                    ]
                  }
                ]
                """;
        mockServer
                .expect(requestTo("https://api.loe.lviv.ua/api/menus?page=1&type=photo-grafic"))
                .andRespond(withSuccess(beforeMidnight, MediaType.APPLICATION_JSON));
        mockServer
                .expect(requestTo("https://api.loe.lviv.ua/api/menus?page=1&type=photo-grafic"))
                .andRespond(withSuccess(afterMidnightModified, MediaType.APPLICATION_JSON));

        LoeOutagesService trackedService = createService(Duration.ofMinutes(5));
        trackedService.getSchedules();
        OutageSchedulesDto rolledOver = trackedService.refreshSchedules();

        assertThat(rolledOver.changes()).containsOnlyKeys("1.1");
        assertThat(rolledOver.changes().get("1.1").previousTodayDate()).isEqualTo(LocalDate.of(2026, 12, 4));
        assertThat(rolledOver.changes().get("1.1").previousTomorrowDate()).isNull();
        assertThat(rolledOver.changes().get("1.1").previousTodayIntervals())
                .containsExactly(new ua.garage.lelviv.outages.dto.schedule.OutageIntervalDto(
                        java.time.LocalTime.of(12, 0), java.time.LocalTime.of(15, 0)));
        mockServer.verify();
    }

    @Test
    void refreshSchedulesRecordsChangeWhenTomorrowPublishedFirstTime() {
        String withoutTomorrow = """
                [
                  {
                    "menuItems": [
                      {
                        "name": "Today",
                        "rawHtml": "<div><p><b>Графік погодинних відключень на 03.12.2026</b></p><p>Група 1.1. Електроенергії немає з 08:00 до 11:30.</p></div>"
                      },
                      {"name": "Tomorrow", "rawHtml": ""}
                    ]
                  }
                ]
                """;
        String withTomorrow = """
                [
                  {
                    "menuItems": [
                      {
                        "name": "Today",
                        "rawHtml": "<div><p><b>Графік погодинних відключень на 03.12.2026</b></p><p>Група 1.1. Електроенергії немає з 08:00 до 11:30.</p></div>"
                      },
                      {
                        "name": "Tomorrow",
                        "rawHtml": "<div><p><b>Графік погодинних відключень на 04.12.2026</b></p><p>Група 1.1. Електроенергії немає з 12:00 до 15:00.</p></div>"
                      }
                    ]
                  }
                ]
                """;
        mockServer
                .expect(requestTo("https://api.loe.lviv.ua/api/menus?page=1&type=photo-grafic"))
                .andRespond(withSuccess(withoutTomorrow, MediaType.APPLICATION_JSON));
        mockServer
                .expect(requestTo("https://api.loe.lviv.ua/api/menus?page=1&type=photo-grafic"))
                .andRespond(withSuccess(withTomorrow, MediaType.APPLICATION_JSON));

        LoeOutagesService trackedService = createService(Duration.ofMinutes(5));
        trackedService.getSchedules();
        OutageSchedulesDto updated = trackedService.refreshSchedules();

        assertThat(updated.changes()).containsOnlyKeys("1.1");
        assertThat(updated.changes().get("1.1").previousTodayDate()).isEqualTo(LocalDate.of(2026, 12, 3));
        assertThat(updated.changes().get("1.1").previousTomorrowDate()).isNull();
        assertThat(updated.changes().get("1.1").previousTomorrowIntervals()).isNull();
        mockServer.verify();
    }

    private byte[] gzip(String input) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (GZIPOutputStream gzipOut = new GZIPOutputStream(out)) {
            gzipOut.write(input.getBytes(StandardCharsets.UTF_8));
        }
        return out.toByteArray();
    }
}
