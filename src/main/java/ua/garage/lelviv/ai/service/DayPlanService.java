package ua.garage.lelviv.ai.service;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.function.Consumer;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ua.garage.lelviv.ai.entity.ChatResponse;
import ua.garage.lelviv.ai.entity.DayPlanRequest;
import ua.garage.lelviv.ai.entity.DayPlanResponse;
import ua.garage.lelviv.events.entities.EventResponse;
import ua.garage.lelviv.events.services.EventEmbeddingService;
import ua.garage.lelviv.events.services.EventService;
import ua.garage.lelviv.weather.WeatherService;
import ua.garage.lelviv.weather.entity.WeatherHourlyDto;

@Service
@RequiredArgsConstructor
public class DayPlanService {

    private final WeatherService weatherService;
    private final AiService aiService;
    private final EventService eventService;

    public DayPlanResponse generatePlan(DayPlanRequest dayPlanRequest) {
        String prompt = buildPromptForRequest(dayPlanRequest);
        ChatResponse chatResponse = aiService.ask(prompt);
        return new DayPlanResponse(chatResponse.reply());
    }

    public void generatePlanStream(DayPlanRequest dayPlanRequest, Consumer<String> onChunk) {
        String prompt = buildPromptForRequest(dayPlanRequest);
        aiService.askStream(prompt, onChunk);
    }

    private String buildPromptForRequest(DayPlanRequest dayPlanRequest) {
        WeatherHourlyDto forecast = weatherService.getWeatherHourly(dayPlanRequest.region());

        LocalDateTime from = dayPlanRequest.time().truncatedTo(ChronoUnit.HOURS);
        LocalDateTime to = dayPlanRequest.time().toLocalDate().atTime(LocalTime.MAX);

        List<EventResponse> events = eventService.searchSimilarEvents(dayPlanRequest.query(), from, to, false, false, 10);
        return buildPrompt(dayPlanRequest, forecast, events);
    }

    private String buildPrompt(DayPlanRequest dayPlanRequest, WeatherHourlyDto forecast, List<EventResponse> events) {
        final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");
        StringBuilder sb = new StringBuilder();

        sb.append("Create a realistic daily plan and a logical movement route in Lviv.\n");
        sb.append("District/Area: ").append(dayPlanRequest.region()).append("\n");
        sb.append("Request date/time: ").append(dayPlanRequest.time()).append("\n\n");

        sb.append("Hourly weather forecast (WMO weather codes):\n");
        for (WeatherHourlyDto.Report report : forecast.reports()) {
            sb.append("{\n");
            sb.append("- Time: ").append(report.time()).append("\n");
            sb.append("  | Temp: ").append(report.tempCelsius()).append("\n");
            sb.append("  | Precipitation prob: ")
                    .append(report.precipitationProbPercent())
                    .append("%\n");
            sb.append("  | WMO code: ").append(report.weatherCode()).append("\n");
            sb.append("}\n");
        }

        sb.append("\nPower outage schedule:\n");
        sb.append("- No outages scheduled or schedule not yet published.\n");

        sb.append("\nAvailable events:\n");
        if (events.isEmpty()) {
            sb.append(
                    "- No events in the list; suggest walks, cafes, parks, or indoor venues based on weather and other factors.\n");
        } else {
            for (EventResponse event : events) {
                sb.append("{\n");
                sb.append("- Title: ")
                        .append(event.title())
                        .append("\n")
                        .append(" | Time: from ")
                        .append(event.eventStart().format(TIME_FORMATTER))
                        .append(" to ")
                        .append(event.eventEnd().format(TIME_FORMATTER))
                        .append("\n")
                        .append(" | Location: ")
                        .append(event.location() != null ? event.location() : "Lviv")
                        .append("\n")
                        .append(" | Price: ")
                        .append(event.price() > 0 ? event.price() + " UAH" : "free")
                        .append("\n");
                if (event.host() != null && !event.host().isBlank()) {
                    sb.append(" | Host: ").append(event.host()).append("\n");
                }
                if (event.description() != null && !event.description().isBlank()) {
                    sb.append(" | Details: ").append(event.description()).append("\n");
                }
                sb.append("}\n");
            }
        }

        sb.append("""

                Requirements:
                1. Start the response directly with the plan heading—do NOT include any introductory paragraphs, greetings, or closing summaries.
                2. Structure the plan by time slots (morning, afternoon, evening), starting at the request date/time and ending at the end of that same calendar day (do not include activities on the next day). Skip time slots that have already passed relative to the request date/time.
                3. Prioritize and integrate relevant events from the "Available events" list into the schedule at their actual start/end times and locations, without inventing fake events.
                4. Use the weather forecast only as background context to choose suitable activities and route pacing; do not dwell on weather descriptions in every slot, do not recite temperatures/probabilities unless practically relevant, and never mention WMO codes or raw forecast numbers.
                5. Describe a logical sequence of movements (route) between stops without inventing non-existent facts, closed venues, or fake events.
                6. If there are long gaps without events, suggest suitable activities matching the context.
                7. Keep the response concise, actionable, and written entirely in Ukrainian, keeping location names natural in Ukrainian.
                """);

        return sb.toString();
    }
}
