package io.github.noussour.anis.ui.prayer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.robolectric.Shadows.shadowOf;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationManager;
import android.content.Intent;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.App;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.shadows.ShadowAlarmManager;

/** FR-061, and FR-056 for the silence during tarawih mode. */
@RunWith(AndroidJUnit4.class)
public class ReminderTest {
    private App app;
    private ShadowAlarmManager alarms;
    private NotificationManager notifications;

    @Before
    public void setUp() {
        app = ApplicationProvider.getApplicationContext();
        app.setClock(
                Clock.fixed(Instant.parse("2027-02-11T12:00:00Z"), ZoneId.of("Africa/Algiers")));
        alarms = shadowOf(app.getSystemService(AlarmManager.class));
        notifications = app.getSystemService(NotificationManager.class);
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS);
        app.settings().setReminderLead(15);
    }

    @Test
    public void setsOneAlarmAndRemovesIt() {
        app.settings().setReminder(true);
        Reminder.schedule(app);
        Reminder.schedule(app);
        assertEquals(1, alarms.getScheduledAlarms().size());
        assertEquals(
                Reminder.clock(app).nextReminder(app.instant(), 15).toEpochMilli(),
                alarms.peekNextScheduledAlarm().getTriggerAtMs());
        app.settings().setReminder(false);
        Reminder.schedule(app);
        assertNull(alarms.peekNextScheduledAlarm());
    }

    @Test
    public void comesBackAfterARestart() {
        app.settings().setReminder(true);
        new ReminderReceiver().onReceive(app, new Intent(Intent.ACTION_BOOT_COMPLETED));
        assertEquals(1, alarms.getScheduledAlarms().size());
        assertEquals(0, shadowOf(notifications).size());
    }

    @Test
    public void ringsOnceAndPreparesTheNextEvening() {
        app.settings().setReminder(true);
        new ReminderReceiver().onReceive(app, new Intent(Reminder.ACTION));
        assertEquals(1, shadowOf(notifications).size());
        assertEquals(1, alarms.getScheduledAlarms().size());
    }

    @Test
    public void staysSilentDuringTarawih() {
        app.settings().setReminder(true);
        app.setPraying(true);
        new ReminderReceiver().onReceive(app, new Intent(Reminder.ACTION));
        assertEquals(0, shadowOf(notifications).size());
    }
}
