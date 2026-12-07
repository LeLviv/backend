package ua.garage.lelviv.outages.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import ua.garage.lelviv.outages.service.LoeOutagesService;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(value = "app.outages.loe.scheduling-enabled", havingValue = "true", matchIfMissing = true)
public class LoeOutagesScheduler {

    private final LoeOutagesService outagesService;

    @Scheduled(
            fixedDelayString = "${app.outages.loe.refresh-delay:60000}",
            initialDelayString = "${app.outages.loe.refresh-initial-delay:5000}")
    public void refreshOutageSchedules() {
        try {
            outagesService.refreshSchedules();
        } catch (RuntimeException ex) {
            log.warn("Scheduled LOE outages refresh failed: {}", ex.getMessage());
        }
    }
}
