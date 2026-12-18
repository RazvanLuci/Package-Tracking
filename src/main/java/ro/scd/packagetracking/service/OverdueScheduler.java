package ro.scd.packagetracking.service;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Active server mechanism #2: checks every minute for late parcels and pushes alerts. */
@Component
@RequiredArgsConstructor
public class OverdueScheduler {

    private final ParcelService parcelService;

    @Scheduled(initialDelay = 15_000, fixedDelayString = "${app.overdue-check-ms:60000}")
    public void check() {
        parcelService.notifyOverdueParcels();
    }
}
