package com.mediqueue.mediqueue.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Rule-based day-before appointment reminder job. It only writes in-app notifications; it never
 * calls an external SMS/WhatsApp provider. Disable with NOTIFICATION_REMINDER_ENABLED=false.
 */
@Service
public class NotificationReminderJob {

    private static final Logger log = LoggerFactory.getLogger(NotificationReminderJob.class);

    private final NotificationService notificationService;
    private final boolean enabled;

    public NotificationReminderJob(NotificationService notificationService,
                                   @Value("${app.notifications.reminder-enabled:true}") boolean enabled) {
        this.notificationService = notificationService;
        this.enabled = enabled;
    }

    @Scheduled(initialDelayString = "${app.notifications.reminder-initial-delay-ms:60000}",
               fixedDelayString = "${app.notifications.reminder-interval-ms:1800000}")
    public void sendAppointmentReminders() {
        if (!enabled) {
            return;
        }
        try {
            int created = notificationService.sendAppointmentReminders();
            if (created > 0) {
                log.info("Appointment reminder job created {} notification(s).", created);
            }
        } catch (Exception ex) {
            log.warn("Appointment reminder job failed: {}", ex.getMessage());
        }
    }
}
