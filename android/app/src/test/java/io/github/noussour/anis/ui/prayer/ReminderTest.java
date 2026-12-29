package io.github.noussour.anis.ui.prayer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.robolectric.Shadows.shadowOf;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.os.Looper;
import android.view.ViewGroup;
import androidx.appcompat.app.AlertDialog;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.domain.Call;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.shadows.ShadowAlarmManager;
import org.robolectric.shadows.ShadowDialog;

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
        app.settings().setNextPrayerShown(false);
    }

    /** The alarm of the reminder rings at its minute. */
    private void ring() {
        Instant due = Reminder.clock(app).nextReminder(app.instant(), app.settings()::reminderLead);
        app.setClock(Clock.fixed(due, ZoneId.of("Africa/Algiers")));
        new ReminderReceiver().onReceive(app, new Intent(Reminder.ACTION));
    }

    @Test
    public void setsOneAlarmAndRemovesIt() {
        app.settings().setReminderLead(Call.MAGHRIB, 15);
        app.settings().setReminderLead(Call.ISHA, 15);
        Reminder.schedule(app);
        Reminder.schedule(app);
        assertEquals(1, alarms.getScheduledAlarms().size());
        Instant maghrib =
                Reminder.clock(app)
                        .after(app.instant(), start -> start.call() == Call.MAGHRIB)
                        .instant();
        assertEquals(
                maghrib.minusSeconds(15 * 60).toEpochMilli(),
                alarms.peekNextScheduledAlarm().getTriggerAtMs());
        app.settings().setReminderLead(Call.MAGHRIB, 0);
        app.settings().setReminderLead(Call.ISHA, 0);
        Reminder.schedule(app);
        assertNull(alarms.peekNextScheduledAlarm());
    }

    @Test
    public void comesBackAfterARestart() {
        app.settings().setReminderLead(Call.ASR, 10);
        new ReminderReceiver().onReceive(app, new Intent(Intent.ACTION_BOOT_COMPLETED));
        assertEquals(1, alarms.getScheduledAlarms().size());
        assertEquals(0, shadowOf(notifications).size());
    }

    /** AC-061-1. */
    @Test
    public void ringsOnceAndPreparesTheNextOne() {
        app.settings().setReminderLead(Call.ASR, 10);
        ring();
        assertEquals(1, shadowOf(notifications).size());
        assertEquals(1, alarms.getScheduledAlarms().size());
    }

    /** AC-061-2: an alarm that comes after the start says nothing. */
    @Test
    public void saysNothingWhenThePrayerHasStarted() {
        app.settings().setReminderLead(Call.ASR, 10);
        Instant asr =
                Reminder.clock(app)
                        .after(app.instant(), start -> start.call() == Call.ASR)
                        .instant();
        app.setClock(Clock.fixed(asr, ZoneId.of("Africa/Algiers")));
        new ReminderReceiver().onReceive(app, new Intent(Reminder.ACTION));
        assertEquals(0, shadowOf(notifications).size());
    }

    @Test
    public void staysSilentDuringTarawih() {
        app.settings().setReminderLead(Call.ISHA, 15);
        app.setPraying(true);
        ring();
        assertEquals(0, shadowOf(notifications).size());
    }

    /** AC-061-3: the reminder of the first versions was before Isha only. */
    @Test
    public void keepsTheReminderOfAnOlderVersion() {
        app.getSharedPreferences("app", Context.MODE_PRIVATE)
                .edit()
                .putBoolean("reminder", true)
                .putInt("reminderLead", 30)
                .commit();
        assertEquals(30, app.settings().reminderLead(Call.ISHA));
        assertEquals(0, app.settings().reminderLead(Call.MAGHRIB));
        app.settings().setReminderLead(Call.ISHA, 0);
        assertEquals(0, app.settings().reminderLead(Call.ISHA));
    }

    /** AC-061-1: one choice for all the prayers, or for one. */
    @Test
    public void eachPrayerHasItsOwnChoice() {
        try (ActivityScenario<RemindersActivity> screen =
                ActivityScenario.launch(RemindersActivity.class)) {
            choose(screen, 0, 3); // All, 15 minutes.
            choose(screen, 1, 0); // Fajr, none.
        }
        assertEquals(0, app.settings().reminderLead(Call.FAJR));
        assertEquals(0, app.settings().reminderLead(Call.SUNRISE));
        assertEquals(15, app.settings().reminderLead(Call.JUMUAH));
        assertEquals(15, app.settings().reminderLead(Call.ISHA));
        assertEquals(1, alarms.getScheduledAlarms().size());
    }

    private static void choose(ActivityScenario<RemindersActivity> screen, int row, int position) {
        screen.onActivity(activity -> {
            ViewGroup rows = activity.findViewById(R.id.rows);
            rows.getChildAt(row).findViewById(R.id.row).performClick();
            AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();
            shadowOf(dialog.getListView()).performItemClick(position);
        });
        shadowOf(Looper.getMainLooper()).idle();
    }
}
