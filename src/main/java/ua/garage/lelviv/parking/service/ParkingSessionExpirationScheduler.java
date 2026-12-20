package ua.garage.lelviv.parking.service;

import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ua.garage.lelviv.parking.repository.ParkingSessionRepository;

@Slf4j
@Component
@RequiredArgsConstructor
public class ParkingSessionExpirationScheduler {

    private final ParkingSessionRepository parkingSessionRepository;

    @Scheduled(fixedDelayString = "60000")
    @Transactional
    public void expireOverdueSessions() {
        int expiredCount = parkingSessionRepository.expireOverdueSessions(Instant.now());
        if (expiredCount > 0) {
            log.info("Marked {} overdue parking session(s) as EXPIRED", expiredCount);
        }
    }
}
