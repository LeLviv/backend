package ua.garage.lelviv.outages.service;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import ua.garage.lelviv.outages.client.LoeMenusClient;
import ua.garage.lelviv.outages.config.LoeOutagesProperties;
import ua.garage.lelviv.outages.dto.schedule.DayGroupOutageDto;
import ua.garage.lelviv.outages.dto.schedule.GroupChangeInfoDto;
import ua.garage.lelviv.outages.dto.schedule.GroupOutageDto;
import ua.garage.lelviv.outages.dto.schedule.OutageGroupSchedulesDto;
import ua.garage.lelviv.outages.dto.schedule.OutageIntervalDto;
import ua.garage.lelviv.outages.dto.schedule.OutageScheduleDto;
import ua.garage.lelviv.outages.dto.schedule.OutageSchedulesDto;
import ua.garage.lelviv.outages.exception.LoeOutagesFetchException;
import ua.garage.lelviv.outages.exception.LoeOutagesParseException;
import ua.garage.lelviv.outages.exception.OutageGroupNotFoundException;
import ua.garage.lelviv.outages.parser.LoeMenuItemRaw;
import ua.garage.lelviv.outages.parser.LoeScheduleHtmlParser;

@Slf4j
@Service
@RequiredArgsConstructor
public class LoeOutagesService {

    private static final String TODAY_ITEM_NAME = "Today";

    private final LoeMenusClient loeMenusClient;
    private final LoeOutagesProperties properties;
    private final LoeScheduleHtmlParser scheduleHtmlParser;

    private final ReentrantLock refreshLock = new ReentrantLock();
    private final Map<String, GroupChangeInfoDto> groupChanges = new ConcurrentHashMap<>();
    private final AtomicReference<CachedSchedules> cachedSchedules = new AtomicReference<>();

    public OutageScheduleDto getTodaySchedule() {
        return getSchedules().today();
    }

    public OutageSchedulesDto refreshSchedules() {
        refreshLock.lock();
        try {
            return refreshFromApi(cachedSchedules.get());
        } finally {
            refreshLock.unlock();
        }
    }

    public OutageSchedulesDto getSchedules() {
        CachedSchedules snapshot = cachedSchedules.get();
        Instant now = Instant.now();
        if (isFresh(snapshot, now)) {
            log.debug(
                    "Returning cached LOE outage schedules (age={}s)",
                    Duration.between(snapshot.fetchedAt(), now).toSeconds());
            return snapshot.schedules();
        }

        refreshLock.lock();
        try {
            CachedSchedules current = cachedSchedules.get();
            Instant refreshNow = Instant.now();
            if (isFresh(current, refreshNow)) {
                return current.schedules();
            }
            return refreshFromApi(current);
        } finally {
            refreshLock.unlock();
        }
    }

    public Optional<OutageScheduleDto> getTomorrowSchedule() {
        return Optional.ofNullable(getSchedules().tomorrow());
    }

    public OutageSchedulesDto getSchedulesForGroups(List<String> groups) {
        if (groups == null || groups.isEmpty()) {
            return getSchedules();
        }
        Set<String> targetGroups = groups.stream()
                .filter(g -> g != null && !g.isBlank())
                .map(String::trim)
                .collect(Collectors.toUnmodifiableSet());
        if (targetGroups.isEmpty()) {
            return getSchedules();
        }
        OutageSchedulesDto all = getSchedules();
        Map<String, GroupChangeInfoDto> filteredChanges = all.changes().entrySet().stream()
                .filter(entry -> targetGroups.contains(entry.getKey()))
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
        return new OutageSchedulesDto(
                filterScheduleByGroups(all.today(), targetGroups),
                filterScheduleByGroups(all.tomorrow(), targetGroups),
                filteredChanges);
    }

    public OutageGroupSchedulesDto getGroupSchedules(String group) {
        if (group == null || group.isBlank()) {
            throw new OutageGroupNotFoundException("Outage group must not be blank");
        }
        String normalizedGroup = group.trim();
        OutageSchedulesDto all = getSchedules();

        DayGroupOutageDto today = extractDayGroup(all.today(), normalizedGroup);
        DayGroupOutageDto tomorrow = extractDayGroup(all.tomorrow(), normalizedGroup);
        if (today == null && tomorrow == null) {
            throw new OutageGroupNotFoundException("Outage group not found: " + normalizedGroup);
        }
        return new OutageGroupSchedulesDto(
                normalizedGroup, today, tomorrow, all.changes().get(normalizedGroup));
    }

    public Optional<GroupOutageDto> getTodayOutagesForGroup(String group) {
        if (group == null || group.isBlank()) {
            return Optional.empty();
        }
        return findGroup(getTodaySchedule(), group.trim());
    }

    private OutageSchedulesDto refreshFromApi(CachedSchedules current) {
        long startNanos = System.nanoTime();
        log.info(
                "Refreshing outage schedules from LOE API (type={}, hasETag={})",
                properties.menuType(),
                current != null && current.eTag() != null);
        try {
            LoeMenusClient.FetchResult result = loeMenusClient.fetchMenus(current != null ? current.eTag() : null);
            OutageSchedulesDto schedules = handleFetchResult(current, result);
            long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000;
            log.info(
                    "LOE schedules refreshed in {} ms (today={}, tomorrow={})",
                    elapsedMs,
                    schedules.today().date(),
                    schedules.tomorrow() != null ? schedules.tomorrow().date() : "not published");
            return schedules;
        } catch (LoeOutagesFetchException | CallNotPermittedException ex) {
            if (current != null) {
                log.warn(
                        "Failed to refresh LOE schedules ({}), returning stale cache from {}",
                        ex.getMessage(),
                        current.fetchedAt());
                return current.schedules();
            }
            if (ex instanceof CallNotPermittedException) {
                throw new LoeOutagesFetchException("LOE outages service is temporarily unavailable", ex);
            }
            throw ex;
        }
    }

    private OutageSchedulesDto handleFetchResult(CachedSchedules current, LoeMenusClient.FetchResult result) {
        if (result.notModified()) {
            if (current == null) {
                throw new LoeOutagesFetchException("Received 304 Not Modified without cached data");
            }
            log.debug("LOE API returned 304 Not Modified (ETag={}), extending cache TTL", current.eTag());
            cachedSchedules.set(new CachedSchedules(current.eTag(), result.fetchedAt(), current.schedules()));
            return current.schedules();
        }

        if (result.raw() == null || result.raw().today() == null) {
            throw new LoeOutagesParseException("LOE response does not contain '" + TODAY_ITEM_NAME + "' schedule item");
        }
        OutageScheduleDto today = scheduleHtmlParser.parse(result.raw().today());
        OutageScheduleDto tomorrow = parseOptionalSchedule(result.raw().tomorrow());

        if (current != null) {
            recordGroupChanges(current.schedules(), today, tomorrow, result.fetchedAt());
        }

        OutageSchedulesDto schedules = new OutageSchedulesDto(today, tomorrow, Map.copyOf(groupChanges));
        cachedSchedules.set(new CachedSchedules(result.eTag(), result.fetchedAt(), schedules));
        log.debug("Updated LOE schedules cache (ETag={})", result.eTag());
        return schedules;
    }

    private void recordGroupChanges(
            OutageSchedulesDto previous, OutageScheduleDto newToday, OutageScheduleDto newTomorrow, Instant changedAt) {
        Set<String> allGroups = new HashSet<>();
        collectGroupNames(previous.today(), allGroups);
        collectGroupNames(previous.tomorrow(), allGroups);
        collectGroupNames(newToday, allGroups);
        collectGroupNames(newTomorrow, allGroups);

        for (String group : allGroups) {
            boolean todayChanged = hasDayChanged(previous.today(), newToday, group);
            boolean tomorrowChanged = hasDayChanged(previous.tomorrow(), newTomorrow, group);
            if (todayChanged || tomorrowChanged) {
                List<OutageIntervalDto> prevTodayIntervals = findGroupIntervals(previous.today(), group);
                List<OutageIntervalDto> prevTomorrowIntervals = findGroupIntervals(previous.tomorrow(), group);
                groupChanges.put(group, new GroupChangeInfoDto(changedAt, prevTodayIntervals, prevTomorrowIntervals));
                log.info(
                        "Detected outage schedule change for group {} at {} (todayChanged={}, tomorrowChanged={})",
                        group,
                        changedAt,
                        todayChanged,
                        tomorrowChanged);
            }
        }
    }

    private boolean hasDayChanged(OutageScheduleDto prev, OutageScheduleDto next, String group) {
        LocalDate prevDate = prev != null ? prev.date() : null;
        LocalDate nextDate = next != null ? next.date() : null;
        List<OutageIntervalDto> prevIntervals = findGroupIntervals(prev, group);
        List<OutageIntervalDto> nextIntervals = findGroupIntervals(next, group);
        return !Objects.equals(prevDate, nextDate) || !Objects.equals(prevIntervals, nextIntervals);
    }

    private void collectGroupNames(OutageScheduleDto schedule, Set<String> target) {
        if (schedule != null) {
            schedule.groups().forEach(g -> target.add(g.group()));
        }
    }

    private List<OutageIntervalDto> findGroupIntervals(OutageScheduleDto schedule, String group) {
        return findGroup(schedule, group).map(GroupOutageDto::intervals).orElse(null);
    }

    private Optional<GroupOutageDto> findGroup(OutageScheduleDto schedule, String group) {
        if (schedule == null) {
            return Optional.empty();
        }
        return schedule.groups().stream().filter(g -> g.group().equals(group)).findFirst();
    }

    private boolean isFresh(CachedSchedules snapshot, Instant now) {
        return snapshot != null
                && !properties.cacheTtl().isZero()
                && !properties.cacheTtl().isNegative()
                && now.isBefore(snapshot.fetchedAt().plus(properties.cacheTtl()));
    }

    private OutageScheduleDto parseOptionalSchedule(LoeMenuItemRaw item) {
        if (item == null || item.rawHtml() == null || item.rawHtml().isBlank()) {
            log.debug("Tomorrow outage schedule is not published yet");
            return null;
        }
        return scheduleHtmlParser.parse(item);
    }

    private OutageScheduleDto filterScheduleByGroups(OutageScheduleDto schedule, Set<String> targetGroups) {
        if (schedule == null) {
            return null;
        }
        List<GroupOutageDto> filtered = schedule.groups().stream()
                .filter(g -> targetGroups.contains(g.group()))
                .toList();
        return new OutageScheduleDto(schedule.date(), schedule.updatedAt(), filtered);
    }

    private DayGroupOutageDto extractDayGroup(OutageScheduleDto schedule, String group) {
        return findGroup(schedule, group)
                .map(g -> new DayGroupOutageDto(schedule.date(), schedule.updatedAt(), g.intervals()))
                .orElse(null);
    }

    private record CachedSchedules(String eTag, Instant fetchedAt, OutageSchedulesDto schedules) {}
}
