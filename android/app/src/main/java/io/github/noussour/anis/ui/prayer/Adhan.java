package io.github.noussour.anis.ui.prayer;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.net.Uri;
import android.provider.Settings;
import androidx.core.app.NotificationCompat;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.domain.CallMode;
import io.github.noussour.anis.domain.PrayerClock;
import io.github.noussour.anis.ui.Language;
import io.github.noussour.anis.ui.Words;
import java.time.Instant;

/**
 * The announcement of each prayer when it starts (FR-062): with a sound of the phone, by vibrating,
 * or not at all. Off until the person chooses.
 */
final class Adhan {
    static final String ACTION = "io.github.noussour.anis.ADHAN";
    private static final String VIBRATE = "adhan_vibrate";

    /** The sound of a channel never changes, so each sound has its own channel. */
    private static final String SOUND = "adhan_sound_";

    private static final int ID = 2;

    private Adhan() {}

    static void schedule(App app) {
        PendingIntent alarm = Alarms.intent(app, ACTION);
        app.getSystemService(AlarmManager.class).cancel(alarm);
        PrayerClock.Start next =
                Reminder.clock(app)
                        .after(
                                app.instant(),
                                start -> app.settings().callMode(start.call()) != CallMode.OFF);
        if (next != null) {
            Alarms.setExact(app, AlarmManager.RTC_WAKEUP, next.instant(), alarm);
        }
    }

    /**
     * Announces what has just started. Nothing when the alarm came too late to be useful, and never
     * during tarawih mode, which stays silent (FR-056).
     */
    static void show(App app) {
        PrayerClock.Start start = Reminder.clock(app).justStarted(app.instant());
        if (start == null || app.isPraying() || !Reminder.isAllowed(app)) {
            return;
        }
        CallMode mode = app.settings().callMode(start.call());
        if (mode == CallMode.OFF) {
            return;
        }
        Context context = Language.apply(app);
        Words words = new Words(context);
        Instant end = start.instant().plus(PrayerClock.JUST_STARTED);
        NotificationManager manager = app.getSystemService(NotificationManager.class);
        manager.notify(
                ID,
                new NotificationCompat.Builder(app, channel(app, context, mode))
                        .setSmallIcon(PrayerIcon.of(start.prayer()))
                        .setColor(app.getColor(R.color.anis_primary))
                        .setContentTitle(
                                context.getString(
                                        R.string.adhan_notification_title,
                                        words.call(start.call()),
                                        words.time(start.time())))
                        .setContentText(words.city(app.prayers().city(app.settings().city())))
                        .setCategory(NotificationCompat.CATEGORY_ALARM)
                        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                        .setContentIntent(open(app))
                        .setTimeoutAfter(end.toEpochMilli() - app.instant().toEpochMilli())
                        .setAutoCancel(true)
                        .build());
    }

    static PendingIntent open(App app) {
        return PendingIntent.getActivity(
                app,
                1,
                new Intent(app, PrayersActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static Uri sound(App app) {
        String chosen = app.settings().callSound();
        return chosen.isEmpty() ? Settings.System.DEFAULT_NOTIFICATION_URI : Uri.parse(chosen);
    }

    /** Creates the channel again, because its name follows the language. */
    private static String channel(App app, Context context, CallMode mode) {
        NotificationManager manager = app.getSystemService(NotificationManager.class);
        boolean loud = mode == CallMode.SOUND;
        Uri sound = sound(app);
        String current = SOUND + Integer.toHexString(sound.hashCode());
        for (NotificationChannel old : manager.getNotificationChannels()) {
            if (old.getId().startsWith(SOUND) && !old.getId().equals(current)) {
                manager.deleteNotificationChannel(old.getId());
            }
        }
        NotificationChannel channel =
                new NotificationChannel(
                        loud ? current : VIBRATE,
                        context.getString(
                                loud ? R.string.adhan_channel : R.string.adhan_channel_vibrate),
                        NotificationManager.IMPORTANCE_HIGH);
        // As a notification, it follows the silent mode of the phone.
        channel.setSound(
                loud ? sound : null,
                loud
                        ? new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build()
                        : null);
        channel.enableVibration(true);
        channel.setLockscreenVisibility(android.app.Notification.VISIBILITY_PUBLIC);
        manager.createNotificationChannel(channel);
        return channel.getId();
    }
}
