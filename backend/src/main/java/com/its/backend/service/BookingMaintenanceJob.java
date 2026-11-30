package com.its.backend.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Background timers. Errors are logged and never stop the schedule. */
@Component
public class BookingMaintenanceJob {

    private static final Logger log = LoggerFactory.getLogger(BookingMaintenanceJob.class);

    private final BookingService bookingService;

    public BookingMaintenanceJob(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    /** Every minute: release reservations that were not paid in time. */
    @Scheduled(fixedDelayString = "${booking.expiry-check-ms:60000}", initialDelayString = "${booking.expiry-check-ms:60000}")
    public void releaseUnpaidReservations() {
        try {
            bookingService.expireStaleHolds();
        } catch (Exception e) {
            log.error("Releasing unpaid reservations failed", e);
        }
    }

    /** Daily at 00:05 and once at start-up. */
    @Scheduled(cron = "0 5 0 * * *")
    @EventListener(ApplicationReadyEvent.class)
    public void dailyMaintenance() {
        try {
            bookingService.runDailyMaintenance();
        } catch (Exception e) {
            log.error("Daily booking maintenance failed", e);
        }
    }
}
