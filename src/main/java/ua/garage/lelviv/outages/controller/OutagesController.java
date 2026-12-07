package ua.garage.lelviv.outages.controller;

import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ua.garage.lelviv.outages.dto.schedule.OutageSchedulesDto;
import ua.garage.lelviv.outages.service.LoeOutagesService;

@RestController
@RequestMapping("/api/v1/outages")
@RequiredArgsConstructor
public class OutagesController {

    private static final CacheControl SCHEDULE_CACHE_CONTROL =
            CacheControl.maxAge(Duration.ofSeconds(60)).cachePrivate();

    private final LoeOutagesService outagesService;

    @GetMapping
    public ResponseEntity<OutageSchedulesDto> getOutages(@RequestParam(required = false) List<String> groups) {
        return ResponseEntity.ok()
                .cacheControl(SCHEDULE_CACHE_CONTROL)
                .body(outagesService.getSchedulesForGroups(groups));
    }
}
