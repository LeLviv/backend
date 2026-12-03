package ua.garage.lelviv.outages.scheduler;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ua.garage.lelviv.outages.exception.LoeOutagesFetchException;
import ua.garage.lelviv.outages.service.LoeOutagesService;

@ExtendWith(MockitoExtension.class)
class LoeOutagesSchedulerTest {

    @Mock
    private LoeOutagesService outagesService;

    @Test
    void refreshOutageSchedulesCallsServiceAndSwallowsErrors() {
        LoeOutagesScheduler scheduler = new LoeOutagesScheduler(outagesService);
        when(outagesService.refreshSchedules()).thenThrow(new LoeOutagesFetchException("LOE down"));

        scheduler.refreshOutageSchedules();

        verify(outagesService).refreshSchedules();
    }
}
