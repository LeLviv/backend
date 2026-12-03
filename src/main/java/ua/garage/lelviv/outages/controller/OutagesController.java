package ua.garage.lelviv.outages.controller;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ua.garage.lelviv.outages.dto.schedule.OutageGroupSchedulesDto;
import ua.garage.lelviv.outages.dto.schedule.OutageSchedulesDto;
import ua.garage.lelviv.outages.service.LoeOutagesService;

@Validated
@RestController
@RequestMapping("/api/v1/outages")
@RequiredArgsConstructor
public class OutagesController {

    private static final CacheControl SCHEDULE_CACHE_CONTROL =
            CacheControl.maxAge(Duration.ofSeconds(60)).cachePublic();

    private final LoeOutagesService outagesService;

    @GetMapping
    public ResponseEntity<OutageSchedulesDto> getAllGroupOutages() {
        return okCached(outagesService.getSchedules());
    }

    @GetMapping("/groups")
    public ResponseEntity<OutageSchedulesDto> getSelectedGroupOutages(
            @RequestParam @NotEmpty List<@NotBlank String> groups) {
        return okCached(outagesService.getSchedulesForGroups(groups));
    }

    @GetMapping("/groups/{group}")
    public ResponseEntity<OutageGroupSchedulesDto> getGroupOutages(@PathVariable @NotBlank String group) {
        return okCached(outagesService.getGroupSchedules(group));
    }

    private <T> ResponseEntity<T> okCached(T body) {
        return ResponseEntity.ok().cacheControl(SCHEDULE_CACHE_CONTROL).body(body);
    }
}
