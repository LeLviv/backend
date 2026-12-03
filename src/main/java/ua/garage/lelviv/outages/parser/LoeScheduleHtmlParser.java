package ua.garage.lelviv.outages.parser;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import ua.garage.lelviv.outages.dto.schedule.GroupOutageDto;
import ua.garage.lelviv.outages.dto.schedule.OutageIntervalDto;
import ua.garage.lelviv.outages.dto.schedule.OutageScheduleDto;
import ua.garage.lelviv.outages.exception.LoeOutagesParseException;

/**
 * Parses the {@code rawHtml} schedule block from LOE {@code MenuItems} into structured DTOs.
 */
@Slf4j
@Component
public class LoeScheduleHtmlParser {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    private static final Pattern HTML_TAG_PATTERN = Pattern.compile("<[^>]+>");
    private static final Pattern SCHEDULE_DATE_PATTERN =
            Pattern.compile("Графік погодинних відключень на\\s+(\\d{2}\\.\\d{2}\\.\\d{4})");
    private static final Pattern UPDATED_AT_PATTERN =
            Pattern.compile("Інформація станом на\\s+(\\d{2}:\\d{2})\\s+(\\d{2}\\.\\d{2}\\.\\d{4})");
    private static final Pattern GROUP_LINE_PATTERN =
            Pattern.compile("Група\\s+(\\d+\\.\\d+)\\.\\s*(.+)", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern INTERVAL_PATTERN = Pattern.compile("з\\s+(\\d{2}:\\d{2})\\s+до\\s+(\\d{2}:\\d{2})");

    public OutageScheduleDto parse(LoeMenuItemRaw item) {
        if (item == null || item.rawHtml() == null || item.rawHtml().isBlank()) {
            throw new LoeOutagesParseException("LOE schedule HTML content is empty");
        }

        String plainText = stripHtml(item.rawHtml());
        LocalDate scheduleDate = extractScheduleDate(plainText);
        LocalDateTime updatedAt = extractUpdatedAt(plainText);
        List<GroupOutageDto> groups = extractGroups(plainText);

        if (groups.isEmpty()) {
            log.warn("Parsed LOE schedule for date={} but found 0 outage groups", scheduleDate);
        } else {
            log.debug("Parsed LOE schedule: date={}, updatedAt={}, groups={}", scheduleDate, updatedAt, groups.size());
        }

        return new OutageScheduleDto(scheduleDate, updatedAt, groups);
    }

    private String stripHtml(String html) {
        String withNewlines = html.replaceAll("(?i)</p>|<br\\s*/?>", "\n").replace("&nbsp;", " ");
        return HTML_TAG_PATTERN.matcher(withNewlines).replaceAll("");
    }

    private LocalDate extractScheduleDate(String text) {
        Matcher matcher = SCHEDULE_DATE_PATTERN.matcher(text);
        if (!matcher.find()) {
            throw new LoeOutagesParseException("Could not find schedule date in LOE HTML");
        }
        try {
            return LocalDate.parse(matcher.group(1), DATE_FORMATTER);
        } catch (DateTimeParseException ex) {
            throw new LoeOutagesParseException("Invalid schedule date format: " + matcher.group(1), ex);
        }
    }

    private LocalDateTime extractUpdatedAt(String text) {
        Matcher matcher = UPDATED_AT_PATTERN.matcher(text);
        if (!matcher.find()) {
            log.debug("Updated-at timestamp not found in LOE schedule HTML");
            return null;
        }
        try {
            LocalTime time = parseTime(matcher.group(1));
            LocalDate date = LocalDate.parse(matcher.group(2), DATE_FORMATTER);
            return LocalDateTime.of(date, time);
        } catch (DateTimeParseException ex) {
            log.warn(
                    "Failed to parse updated-at timestamp '{} {}': {}",
                    matcher.group(1),
                    matcher.group(2),
                    ex.getMessage());
            return null;
        }
    }

    private List<GroupOutageDto> extractGroups(String text) {
        List<GroupOutageDto> groups = new ArrayList<>();
        for (String line :
                text.lines().map(String::trim).filter(l -> !l.isEmpty()).toList()) {
            Matcher groupMatcher = GROUP_LINE_PATTERN.matcher(line);
            if (!groupMatcher.find()) {
                continue;
            }
            String groupNumber = groupMatcher.group(1);
            String details = groupMatcher.group(2);
            List<OutageIntervalDto> intervals = extractIntervals(groupNumber, details);
            groups.add(new GroupOutageDto(groupNumber, intervals));
        }
        return List.copyOf(groups);
    }

    private List<OutageIntervalDto> extractIntervals(String groupNumber, String details) {
        List<OutageIntervalDto> intervals = new ArrayList<>();
        Matcher intervalMatcher = INTERVAL_PATTERN.matcher(details);
        while (intervalMatcher.find()) {
            try {
                LocalTime from = parseTime(intervalMatcher.group(1));
                LocalTime to = parseTime(intervalMatcher.group(2));
                intervals.add(new OutageIntervalDto(from, to));
            } catch (DateTimeParseException _) {
                log.warn("Skipping invalid outage interval for group {}: {}", groupNumber, intervalMatcher.group(0));
            }
        }
        return List.copyOf(intervals);
    }

    private LocalTime parseTime(String rawTime) {
        if ("24:00".equals(rawTime)) {
            return LocalTime.MIDNIGHT;
        }
        return LocalTime.parse(rawTime, TIME_FORMATTER);
    }
}
