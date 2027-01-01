package io.github.noussour.anis.ui.prayer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.view.View;
import android.widget.ListView;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.data.SoundFiles;
import io.github.noussour.anis.domain.AdhanVoice;
import io.github.noussour.anis.domain.Call;
import io.github.noussour.anis.domain.CallMode;
import io.github.noussour.anis.domain.OwnAdhan;
import io.github.noussour.anis.domain.PrayerClock;
import io.github.noussour.anis.ui.home.HomeActivity;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.shadows.ShadowAlarmManager;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowMediaMetadataRetriever;
import org.robolectric.shadows.util.DataSource;

/** FR-062, and FR-056 for the silence during tarawih mode. */
@RunWith(AndroidJUnit4.class)
public class AdhanTest {
    private App app;
    private ShadowAlarmManager alarms;
    private NotificationManager notifications;

    @Before
    public void setUp() {
        app = ApplicationProvider.getApplicationContext();
        setTime(Instant.parse("2027-02-11T13:00:00Z")); // Thursday, between Dhuhr and Asr.
        alarms = shadowOf(app.getSystemService(AlarmManager.class));
        notifications = app.getSystemService(NotificationManager.class);
        ShadowAlarmManager.setCanScheduleExactAlarms(true);
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS);
        app.settings().setNextPrayerShown(false);
    }

    private void setTime(Instant now) {
        app.setClock(Clock.fixed(now, ZoneId.of("Africa/Algiers")));
    }

    private Instant start(Call call) {
        PrayerClock clock = Reminder.clock(app);
        return clock.after(app.instant(), start -> start.call() == call).instant();
    }

    private void ring() {
        new ReminderReceiver().onReceive(app, new Intent(Adhan.ACTION));
    }

    private Notification shown() {
        return shadowOf(notifications).getAllNotifications().get(0);
    }

    /** AC-062-1. */
    @Test
    public void nothingRingsUntilThePersonAsks() {
        Alarms.schedule(app);
        assertNull(alarms.peekNextScheduledAlarm());
    }

    /** AC-062-2: one exact alarm, for the first prayer that is not muted. */
    @Test
    public void waitsForTheNextPrayerThatIsNotMuted() {
        app.settings().setCallMode(Call.MAGHRIB, CallMode.SOUND);
        app.settings().setCallMode(Call.ISHA, CallMode.VIBRATE);
        Adhan.schedule(app);
        Adhan.schedule(app);
        assertEquals(1, alarms.getScheduledAlarms().size());
        ShadowAlarmManager.ScheduledAlarm alarm = alarms.peekNextScheduledAlarm();
        assertEquals(start(Call.MAGHRIB).toEpochMilli(), alarm.getTriggerAtMs());
        assertTrue(alarm.isAllowWhileIdle());
        assertEquals(0, alarm.getWindowLengthMs());
    }

    /** AC-062-2. */
    @Test
    public void announcesByVibratingThenWaitsForTheNextOne() {
        app.settings().setCallMode(Call.MAGHRIB, CallMode.VIBRATE);
        app.settings().setCallMode(Call.ISHA, CallMode.SOUND);
        Instant isha = start(Call.ISHA);
        setTime(start(Call.MAGHRIB));
        ring();
        NotificationChannel channel = notifications.getNotificationChannel(shown().getChannelId());
        assertNull(channel.getSound());
        assertTrue(channel.shouldVibrate());
        assertEquals(isha.toEpochMilli(), alarms.peekNextScheduledAlarm().getTriggerAtMs());
    }

    /** AC-062-4: the sound of a channel is fixed, so another sound replaces the channel. */
    @Test
    public void playsTheSoundThatWasChosen() {
        app.settings().setCallMode(Call.MAGHRIB, CallMode.SOUND);
        setTime(start(Call.MAGHRIB));
        for (String sound : new String[] {"content://media/1", "content://media/2"}) {
            app.settings().setCallSound(sound);
            ring();
            NotificationChannel channel =
                    notifications.getNotificationChannel(shown().getChannelId());
            assertEquals(Uri.parse(sound), channel.getSound());
            assertEquals(1, notifications.getNotificationChannels().size());
        }
    }

    private String heard(Call call) {
        app.settings().setCallMode(call, CallMode.SOUND);
        setTime(start(call));
        ring();
        return notifications
                .getNotificationChannel(shown().getChannelId())
                .getSound()
                .getLastPathSegment();
    }

    /** AC-067-1 and AC-067-2: no voice of the app has the words of Fajr, and sunrise has none. */
    @Test
    public void everyPrayerHasTheAdhanMadeForIt() {
        assertEquals("adhan_minshawi", heard(Call.MAGHRIB));
        assertEquals("notification_sound", heard(Call.FAJR));
        assertEquals("notification_sound", heard(Call.SUNRISE));
        assertEquals(2, notifications.getNotificationChannels().size());
        app.settings().setCallVoice("ismail");
        assertEquals("adhan_ismail", heard(Call.ASR));
        assertEquals("notification_sound", heard(Call.FAJR));
    }

    private FakeMedia media() {
        return Robolectric.setupContentProvider(FakeMedia.class, MediaStore.AUTHORITY);
    }

    /** A file that the person could choose. */
    private Uri file(FakeMedia media, String name, String content) throws IOException {
        ContentValues values = new ContentValues();
        values.put(OpenableColumns.DISPLAY_NAME, name);
        Uri file = media.insert(Uri.parse("content://media/downloads"), values);
        Files.write(media.file(file).toPath(), content.getBytes(StandardCharsets.UTF_8));
        return file;
    }

    private Uri sound(FakeMedia media, String name) throws IOException {
        Uri file = file(media, name, name);
        ShadowMediaMetadataRetriever.addMetadata(
                DataSource.toDataSource(app, file),
                MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO,
                "yes");
        return file;
    }

    /** AC-067-7: one for the prayers and one for Fajr, copied where the system can play them. */
    @Test
    public void playsTheAdhansThatThePersonAdded() throws Exception {
        FakeMedia media = media();
        OwnAdhan own = SoundFiles.add(app, sound(media, "Makkah 1.2.mp3"));
        OwnAdhan fajr = SoundFiles.add(app, sound(media, "Dawn.mp3"));
        assertEquals("Makkah 1.2", own.name());
        assertEquals(
                "Makkah 1.2.mp3",
                new String(Files.readAllBytes(media.file(Uri.parse(own.address())).toPath())));
        app.settings().setOwnAdhan(false, own);
        app.settings().setOwnAdhan(true, fajr);
        assertEquals("adhan_minshawi", heard(Call.ASR)); // Added is not yet chosen.
        app.settings().setCallVoice(Settings.OWN);
        assertEquals(own.address(), Adhan.sound(app, Call.ASR).toString());
        assertEquals(fajr.address(), Adhan.sound(app, Call.FAJR).toString());
        assertEquals("notification_sound", heard(Call.SUNRISE));
        // Deleted with another app: the prayers are still announced.
        SoundFiles.remove(app, own);
        SoundFiles.remove(app, fajr);
        assertEquals("adhan_minshawi", heard(Call.ASR));
        assertEquals("notification_sound", heard(Call.FAJR));
    }

    /** AC-067-7: a refused file leaves nothing behind. */
    @Test
    public void refusesAFileWithoutSound() throws Exception {
        FakeMedia media = media();
        Uri text = file(media, "notes.mp3", "no sound");
        assertThrows(IOException.class, () -> SoundFiles.add(app, text));
        assertEquals(1, media.sounds.size());
    }

    /** AC-067-7: what was added is in the list, chosen, and the one of Fajr can be taken out. */
    @Test
    public void showsTheAdhansThatThePersonAdded() throws Exception {
        FakeMedia media = media();
        app.settings().setOwnAdhan(false, SoundFiles.add(app, sound(media, "Makkah.mp3")));
        app.settings().setOwnAdhan(true, SoundFiles.add(app, sound(media, "Dawn.mp3")));
        app.settings().setCallVoice(Settings.OWN);
        try (ActivityScenario<AdhanSoundActivity> screen =
                ActivityScenario.launch(AdhanSoundActivity.class)) {
            screen.onActivity(activity -> {
                ListView voices = activity.findViewById(R.id.voices);
                int chosen = voices.getCheckedItemPosition();
                TextView row = (TextView) voices.getAdapter().getView(chosen, null, voices);
                assertEquals("Makkah", row.getText().toString());
                activity.findViewById(R.id.remove_fajr).performClick();
                assertEquals(View.VISIBLE, activity.findViewById(R.id.add_fajr).getVisibility());
            });
        }
        assertNull(app.settings().ownAdhan(true));
        assertNotNull(app.settings().ownAdhan(false));
    }

    /** AC-067-1: every voice of the list is really in the app. */
    @Test
    public void bringsARecordingForEachVoice() throws Exception {
        for (AdhanVoice voice : app.voices().all()) {
            try (InputStream in =
                    app.getContentResolver().openInputStream(Adhan.recording(app, voice))) {
                assertTrue(voice.id(), in.read() >= 0);
            }
        }
    }

    /** AC-067-4: a sound of the phone that was chosen before the voices existed stays. */
    @Test
    public void keepsASoundOfThePhone() {
        app.settings().setCallSound("");
        assertNull(app.settings().callVoice());
        assertEquals("notification_sound", heard(Call.FAJR));
        app.settings().setCallVoice("ismail");
        assertEquals("adhan_ismail", heard(Call.ISHA));
    }

    /** AC-067-5: an adhan lasts minutes, and tarawih mode must be silent from its start. */
    @Test
    public void tarawihStopsAnAdhanThatHasStarted() {
        app.settings().setCallMode(Call.ISHA, CallMode.SOUND);
        setTime(start(Call.ISHA));
        ring();
        assertEquals(1, shadowOf(notifications).size());
        app.setPraying(true);
        assertEquals(0, shadowOf(notifications).size());
    }

    /** AC-062-3. */
    @Test
    public void fridayHasItsOwnChoice() {
        app.settings().setCallMode(Call.DHUHR, CallMode.SOUND);
        setTime(start(Call.JUMUAH));
        ring();
        assertEquals(0, shadowOf(notifications).size());
        app.settings().setCallMode(Call.JUMUAH, CallMode.SOUND);
        ring();
        assertEquals(1, shadowOf(notifications).size());
    }

    /** AC-062-5. */
    @Test
    public void staysSilentDuringTarawihAndWhenItIsTooLate() {
        app.settings().setCallMode(Call.MAGHRIB, CallMode.SOUND);
        Instant maghrib = start(Call.MAGHRIB);
        setTime(maghrib);
        app.setPraying(true);
        ring();
        app.setPraying(false);
        setTime(maghrib.plusSeconds(31 * 60));
        ring();
        assertEquals(0, shadowOf(notifications).size());
        assertEquals(1, alarms.getScheduledAlarms().size());
    }

    /** AC-062-6. */
    @Test
    public void comesBackAfterARestart() {
        app.settings().setCallMode(Call.ASR, CallMode.SOUND);
        new ReminderReceiver().onReceive(app, new Intent(Intent.ACTION_BOOT_COMPLETED));
        assertEquals(1, alarms.getScheduledAlarms().size());
        assertEquals(0, shadowOf(notifications).size());
    }

    /** AC-063-1: it stays, makes no sound and counts by itself. */
    @Test
    public void theNextPrayerStaysAmongTheNotifications() {
        app.settings().setNextPrayerShown(true);
        NextPrayer.refresh(app);
        Notification shown = shown();
        assertTrue((shown.flags & Notification.FLAG_ONGOING_EVENT) != 0);
        assertEquals(
                NotificationManager.IMPORTANCE_LOW,
                notifications.getNotificationChannel(shown.getChannelId()).getImportance());
        View drawn = shown.contentView.apply(app, null);
        assertNotNull(drawn.findViewById(R.id.left));
        assertEquals(
                Reminder.clock(app).nextChange(app.instant()).toEpochMilli(),
                alarms.peekNextScheduledAlarm().getTriggerAtMs());
        app.settings().setNextPrayerShown(false);
        NextPrayer.refresh(app);
        assertEquals(0, shadowOf(notifications).size());
        assertNull(alarms.peekNextScheduledAlarm());
    }

    /** AC-063-4: it is there from the start, and home asks once for the permission. */
    @Test
    public void theNextPrayerIsShownByDefault() {
        app.getSharedPreferences("app", Context.MODE_PRIVATE).edit().clear().commit();
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS);
        assertTrue(NextPrayer.hasToAsk(app));
        try (ActivityScenario<HomeActivity> home = ActivityScenario.launch(HomeActivity.class)) {
            assertEquals(0, shadowOf(notifications).size());
            ShadowDialog.getLatestDialog().dismiss();
            shadowOf(Looper.getMainLooper()).idle();
        }
        assertFalse(NextPrayer.hasToAsk(app));
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS);
        try (ActivityScenario<HomeActivity> home = ActivityScenario.launch(HomeActivity.class)) {
            assertEquals(1, shadowOf(notifications).size());
        }
    }

    /** AC-063-3. */
    @Test
    public void theNextPrayerWaitsForTheEndOfTarawih() {
        app.settings().setNextPrayerShown(true);
        app.setPraying(true);
        NextPrayer.refresh(app);
        assertEquals(0, shadowOf(notifications).size());
        app.setPraying(false);
        NextPrayer.refresh(app);
        assertEquals(1, shadowOf(notifications).size());
    }

    /** AC-062-1: one tap for all, and sunrise keeps its own choice. */
    @Test
    public void oneTapChangesEveryPrayer() {
        try (ActivityScenario<AdhanActivity> screen =
                ActivityScenario.launch(AdhanActivity.class)) {
            screen.onActivity(activity -> {
                View first =
                        activity.<android.view.ViewGroup>findViewById(R.id.calls).getChildAt(0);
                first.findViewById(R.id.vibrate).performClick();
            });
            shadowOf(Looper.getMainLooper()).idle();
        }
        for (Call call : Call.values()) {
            assertEquals(
                    call == Call.SUNRISE ? CallMode.OFF : CallMode.VIBRATE,
                    app.settings().callMode(call));
        }
        assertEquals(1, alarms.getScheduledAlarms().size());
    }

    /** AC-062-7: a refusal changes nothing. */
    @Test
    public void nothingIsTurnedOnWithoutThePermission() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS);
        try (ActivityScenario<AdhanActivity> screen =
                ActivityScenario.launch(AdhanActivity.class)) {
            screen.onActivity(activity ->
                    activity.<android.view.ViewGroup>findViewById(R.id.calls)
                            .getChildAt(1)
                            .findViewById(R.id.sound)
                            .performClick());
        }
        assertEquals(CallMode.OFF, app.settings().callMode(Call.FAJR));
    }
}
