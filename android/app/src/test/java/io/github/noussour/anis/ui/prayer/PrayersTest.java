package io.github.noussour.anis.ui.prayer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Dialog;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ListView;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.google.android.material.button.MaterialButton;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.domain.Call;
import io.github.noussour.anis.domain.CallMode;
import io.github.noussour.anis.domain.Prayer;
import io.github.noussour.anis.domain.PrayerClock;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.shadows.ShadowDialog;

@RunWith(AndroidJUnit4.class)
public class PrayersTest {
    private App app;

    @Before
    public void setUp() {
        RuntimeEnvironment.setQualifiers("en-w411dp-h891dp");
        app = ApplicationProvider.getApplicationContext();
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS);
        setTime(Instant.parse("2027-02-10T12:00:00Z")); // A Wednesday.
    }

    private void setTime(Instant now) {
        app.setClock(Clock.fixed(now, ZoneId.of("Africa/Algiers")));
    }

    private Instant start(Prayer prayer) {
        PrayerClock clock = Reminder.clock(app);
        return clock.after(app.instant(), one -> one.prayer() == prayer).instant();
    }

    /** AC-064-1: both ends in minutes, on each side of the start. */
    @Test
    public void bothPrayersAreNamedWithTheirMinutes() {
        Instant maghrib = start(Prayer.MAGHRIB);
        setTime(maghrib.minusSeconds(47 * 60 + 13));
        check(activity -> {
            assertEquals("Asr", text(activity, R.id.last_name));
            assertEquals("Maghrib", text(activity, R.id.next_name));
            assertEquals("In 48 min", text(activity, R.id.next_left));
        });
        setTime(maghrib.plusSeconds(5));
        check(activity -> {
            assertEquals("Maghrib", text(activity, R.id.last_name));
            assertEquals("Now", text(activity, R.id.last_since));
            assertEquals("Isha", text(activity, R.id.next_name));
        });
        setTime(maghrib.plusSeconds(28 * 60 + 59));
        check(activity -> assertEquals("28 min ago", text(activity, R.id.last_since)));
    }

    /** AC-064-2: one row says that it is its time, and none does after midnight. */
    @Test
    public void onlyThePrayerOfThisHourSaysNow() {
        setTime(start(Prayer.MAGHRIB).plusSeconds(600));
        check(activity -> checkNow(activity, Prayer.MAGHRIB));
        setTime(Instant.parse("2027-02-10T09:00:00Z")); // Between sunrise and Dhuhr.
        check(activity -> checkNow(activity, null));
        setTime(Instant.parse("2027-02-10T23:30:00Z")); // The Isha of yesterday.
        check(activity -> checkNow(activity, null));
    }

    private static void checkNow(PrayersActivity activity, Prayer expected) {
        for (Prayer prayer : Prayer.values()) {
            int shown = row(activity, prayer).findViewById(R.id.now).getVisibility();
            assertEquals(prayer.name(), prayer == expected, shown == View.VISIBLE);
        }
    }

    /** AC-066-1: a touch on a prayer opens its sound and its reminder. */
    @Test
    public void aPrayerOpensItsOwnChoices() {
        try (ActivityScenario<PrayersActivity> screen = open()) {
            screen.onActivity(activity -> {
                row(activity, Prayer.FAJR).performClick();
                Dialog sheet = ShadowDialog.getLatestDialog();
                sheet.findViewById(R.id.vibrate).performClick();
                lead(sheet, 30).performClick();
            });
            shadowOf(Looper.getMainLooper()).idle();
            screen.onActivity(activity -> {
                View fajr = row(activity, Prayer.FAJR);
                assertEquals(View.VISIBLE, fajr.findViewById(R.id.call).getVisibility());
                assertEquals("Vibrate", String.valueOf(fajr.getStateDescription()));
            });
        }
        assertEquals(CallMode.VIBRATE, app.settings().callMode(Call.FAJR));
        assertEquals(30, app.settings().reminderLead(Call.FAJR));
        assertEquals(CallMode.OFF, app.settings().callMode(Call.ISHA));
        assertEquals(0, app.settings().reminderLead(Call.ISHA));
    }

    /** AC-060-5: only Asr moves, and its alarm with it. */
    @Test
    public void asrOfTheHanafiSchoolIsLater() {
        setTime(Instant.parse("2027-02-10T13:30:00Z"));
        app.settings().setCallMode(Call.ASR, CallMode.SOUND);
        app.settings().setCallMode(Call.MAGHRIB, CallMode.SOUND);
        Instant usual = start(Prayer.ASR);
        Instant maghrib = start(Prayer.MAGHRIB);
        check(activity -> {
            assertEquals("Asr time: standard", text(activity, R.id.asr));
            activity.findViewById(R.id.asr).performClick();
            ListView schools = ((AlertDialog) ShadowDialog.getLatestDialog()).getListView();
            schools.performItemClick(null, 1, 1);
            assertEquals("Asr time: Hanafi", text(activity, R.id.asr));
        });
        Instant later = start(Prayer.ASR);
        assertTrue(later.isAfter(usual.plusSeconds(30 * 60)));
        assertEquals(maghrib, start(Prayer.MAGHRIB));
        AlarmManager alarms = app.getSystemService(AlarmManager.class);
        assertTrue(
                shadowOf(alarms).getScheduledAlarms().stream()
                        .anyMatch(alarm -> alarm.getTriggerAtMs() == later.toEpochMilli()));
        assertTrue(
                shadowOf(alarms).getScheduledAlarms().stream()
                        .noneMatch(alarm -> alarm.getTriggerAtMs() == usual.toEpochMilli()));
    }

    /** AC-066-2, AC-061-1: sunrise is not a prayer. */
    @Test
    public void sunriseHasNoReminder() {
        check(activity -> {
            row(activity, Prayer.SUNRISE).performClick();
            Dialog sheet = ShadowDialog.getLatestDialog();
            assertEquals(View.GONE, sheet.findViewById(R.id.leads).getVisibility());
            assertNotEquals(View.GONE, sheet.findViewById(R.id.modes).getVisibility());
        });
    }

    /** AC-062-3: on Friday, the row and its sheet are those of Jumu'ah. */
    @Test
    public void fridayOpensJumuah() {
        setTime(Instant.parse("2027-02-12T09:00:00Z"));
        check(activity -> {
            row(activity, Prayer.DHUHR).performClick();
            ShadowDialog.getLatestDialog().findViewById(R.id.sound).performClick();
        });
        assertEquals(CallMode.SOUND, app.settings().callMode(Call.JUMUAH));
        assertEquals(CallMode.OFF, app.settings().callMode(Call.DHUHR));
    }

    /** AC-062-7, AC-066-3: after a refusal, the sheet shows what is saved. */
    @Test
    public void aRefusalChangesNothing() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS);
        check(activity -> {
            row(activity, Prayer.FAJR).performClick();
            Dialog sheet = ShadowDialog.getLatestDialog();
            sheet.findViewById(R.id.sound).performClick();
            lead(sheet, 10).performClick();
            activity.showChoices();
            assertTrue(sheet.<MaterialButton>findViewById(R.id.off).isChecked());
        });
        assertEquals(CallMode.OFF, app.settings().callMode(Call.FAJR));
        assertEquals(0, app.settings().reminderLead(Call.FAJR));
    }

    private static View lead(Dialog sheet, int minutes) {
        return sheet.findViewById(R.id.leads).findViewWithTag(minutes);
    }

    private static View row(PrayersActivity activity, Prayer prayer) {
        return activity.<ViewGroup>findViewById(R.id.times).getChildAt(prayer.ordinal());
    }

    private static String text(PrayersActivity activity, int view) {
        return activity.<TextView>findViewById(view).getText().toString();
    }

    private static ActivityScenario<PrayersActivity> open() {
        return ActivityScenario.launch(PrayersActivity.class);
    }

    private static void check(ActivityScenario.ActivityAction<PrayersActivity> action) {
        try (ActivityScenario<PrayersActivity> screen = open()) {
            screen.onActivity(action);
        }
    }
}
