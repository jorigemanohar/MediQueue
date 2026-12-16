package com.mediqueue.mediqueue.service;

import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

class NotificationReminderJobTest {

    @Test
    void run_whenDisabled_doesNotTouchNotificationService() {
        NotificationService notificationService = mock(NotificationService.class);
        NotificationReminderJob job = new NotificationReminderJob(notificationService, false);

        job.sendAppointmentReminders();

        verifyNoInteractions(notificationService);
    }

    @Test
    void run_whenEnabled_delegatesToNotificationService() {
        NotificationService notificationService = mock(NotificationService.class);
        when(notificationService.sendAppointmentReminders()).thenReturn(2);
        NotificationReminderJob job = new NotificationReminderJob(notificationService, true);

        job.sendAppointmentReminders();

        verify(notificationService).sendAppointmentReminders();
    }

    @Test
    void run_swallowsFailuresSoTheSchedulerKeepsRunning() {
        NotificationService notificationService = mock(NotificationService.class);
        when(notificationService.sendAppointmentReminders()).thenThrow(new RuntimeException("database down"));
        NotificationReminderJob job = new NotificationReminderJob(notificationService, true);

        assertThatNoException().isThrownBy(job::sendAppointmentReminders);

        verify(notificationService).sendAppointmentReminders();
    }
}
