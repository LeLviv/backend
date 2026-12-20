package ua.garage.lelviv.ai.service;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ua.garage.lelviv.ai.entity.AiPrompts;
import ua.garage.lelviv.ai.entity.ChatResponse;
import ua.garage.lelviv.ai.entity.DayPlanRequest;
import ua.garage.lelviv.ai.entity.DayPlanResponse;
import ua.garage.lelviv.air_raid.entities.AlertStatus;
import ua.garage.lelviv.air_raid.entities.AlertType;
import ua.garage.lelviv.air_raid.services.AirRaidService;
import ua.garage.lelviv.events.entities.EventResponse;
import ua.garage.lelviv.events.services.EventService;
import ua.garage.lelviv.weather.WeatherService;
import ua.garage.lelviv.weather.entity.WeatherHourlyDto;

@Service
@RequiredArgsConstructor
public class DayPlanService {

    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private final WeatherService weatherService;
    private final AiService aiService;
    private final EventService eventService;
    private final AirRaidService airRaidService;
    private final AiPrompts aiPrompts;

    public DayPlanResponse generatePlan(DayPlanRequest dayPlanRequest) {
        String systemPrompt = aiPrompts.dayPlanSystem();
        String userPrompt = buildPromptForRequest(dayPlanRequest);
        ChatResponse chatResponse = aiService.ask(systemPrompt, userPrompt);
        return new DayPlanResponse(chatResponse.reply());
    }

    public void generatePlanStream(DayPlanRequest dayPlanRequest, Consumer<String> onChunk) {
        String systemPrompt = aiPrompts.dayPlanSystem();
        String userPrompt = buildPromptForRequest(dayPlanRequest);
        aiService.askStream(systemPrompt, userPrompt, onChunk);
    }

    private String buildPromptForRequest(DayPlanRequest dayPlanRequest) {
        WeatherHourlyDto forecast = weatherService.getWeatherHourly(dayPlanRequest.region());

        LocalDateTime from = dayPlanRequest.time().truncatedTo(ChronoUnit.HOURS);
        LocalDateTime to = dayPlanRequest.time().toLocalDate().atTime(LocalTime.MAX);

        List<EventResponse> events =
                eventService.searchSimilarEvents(dayPlanRequest.query(), from, to, false, false, 10);

        String alertSummary = buildAlertSummary();
        return buildUserPrompt(dayPlanRequest, forecast, alertSummary, events);
    }

    private String buildAlertSummary() {
        List<String> activeAlerts = Arrays.stream(AlertType.values())
                .map(type -> Map.entry(type, airRaidService.getStatus(type)))
                .filter(entry -> entry.getValue() == AlertStatus.RED || entry.getValue() == AlertStatus.YELLOW)
                .map(entry -> "    - %s: %s".formatted(entry.getKey().name(), describeAlertLevel(entry.getValue())))
                .toList();

        if (activeAlerts.isEmpty()) {
            return "    Активних тривог немає (статус: NONE).";
        }
        return "    УВАГА! Є активні загрози:\n" + String.join("\n", activeAlerts);
    }

    private String describeAlertLevel(AlertStatus status) {
        return switch (status) {
            case RED -> "RED (критична загроза / повітряна тривога — обов'язково перебувати в укритті)";
            case YELLOW -> "YELLOW (підвищена загроза / можлива тривога — триматися поблизу укриттів)";
            case UNKNOWN -> "UNKNOWN (статус невідомий — рекомендувати перевірити офіційні сповіщення)";
            case NONE -> "NONE (відбій)";
        };
    }

    private String buildUserPrompt(
            DayPlanRequest request, WeatherHourlyDto forecast, String alertSummary, List<EventResponse> events) {
        return """
                <context>
                  <request_meta>
                    Район / локація старту: %s
                    Дата та час початку плану: %s (плануй до кінця цієї календарної доби, пропущені години не включай)
                  </request_meta>

                  <safety_alerts>
                %s
                  </safety_alerts>

                  <hourly_weather>
                %s
                  </hourly_weather>

                  <power_outages>
                    Графік відключень: відключень не заплановано або графік ще не опубліковано.
                  </power_outages>

                  <relevant_events>
                %s
                  </relevant_events>
                </context>

                <user_preferences>
                %s
                </user_preferences>
               \s""".formatted(
                        request.region(),
                        request.time().format(DATE_TIME_FMT),
                        alertSummary,
                        formatWeather(forecast),
                        formatEvents(events),
                        sanitizeUserQuery(request.query()));
    }

    private String formatWeather(WeatherHourlyDto forecast) {
        if (forecast == null || forecast.reports() == null || forecast.reports().isEmpty()) {
            return "    Прогноз погоди тимчасово недоступний.";
        }
        return forecast.reports().stream()
                .map(r -> "    - %s | Темп: %s°C | Опади: %s%% | WMO: %s"
                        .formatted(r.time(), r.tempCelsius(), r.precipitationProbPercent(), r.weatherCode()))
                .collect(Collectors.joining("\n"));
    }

    private String formatEvents(List<EventResponse> events) {
        if (events == null || events.isEmpty()) {
            return "    Релевантних подій не знайдено — підбери прогулянки, кав'ярні, парки або заклади Львова відповідно до погоди, безпеки та побажань.";
        }
        return events.stream()
                .map(event -> {
                    StringBuilder item = new StringBuilder();
                    item.append("    - Назва: ")
                            .append(event.title())
                            .append(" | Час: ")
                            .append(event.eventStart().format(TIME_FMT));
                    if (event.eventEnd() != null) {
                        item.append("–").append(event.eventEnd().format(TIME_FMT));
                    }
                    item.append(" | Локація: ")
                            .append(event.location() != null ? event.location() : "Львів")
                            .append(" | Ціна: ")
                            .append(
                                    event.price() != null && event.price() > 0
                                            ? event.price() + " грн"
                                            : "безкоштовно");
                    if (event.host() != null && !event.host().isBlank()) {
                        item.append(" | Організатор: ").append(event.host());
                    }
                    if (event.description() != null && !event.description().isBlank()) {
                        item.append(" | Опис: ").append(event.description());
                    }
                    return item.toString();
                })
                .collect(Collectors.joining("\n"));
    }

    private String sanitizeUserQuery(String query) {
        if (query == null || query.isBlank()) {
            return "Особливих побажань немає — склади збалансований маршрут Львовом.";
        }
        return query.replace("</", "<\\/");
    }
}
