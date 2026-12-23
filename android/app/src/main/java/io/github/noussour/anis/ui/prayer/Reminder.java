package io.github.noussour.anis.ui.prayer;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.domain.PrayerClock;
import io.github.noussour.anis.ui.Language;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.home.HomeActivity;
import java.time.Instant;

/**
 * The notification before Isha (FR-061). One inexact alarm is set at a time, which needs no special
 * permission: the phone may delay it to save battery, and the screen says so.
 */
public final class Reminder {
    static final String ACTION = "io.github.noussour.anis.REMINDER";
    private static final String CHANNEL = "reminder";
    private static final int ID = 1;

    private Reminder() {}

    /** Changes the city of the prayer times, and the hour of the reminder with it. */
    public static void useCity(App app, String code) {
        app.settings().setCity(code);
        schedule(app);
    }

    /** Sets the next alarm, or removes it when the reminder is off. */
    public static void schedule(App app) {
        AlarmManager alarms = app.getSystemService(AlarmManager.class);
        Intent intent = new Intent(app, ReminderReceiver.class).setAction(ACTION);
        PendingIntent alarm =
                PendingIntent.getBroadcast(
                        app,
                        0,
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        alarms.cancel(alarm);
        if (!app.settings().reminder()) {
            return;
        }
        Instant next = clock(app).nextReminder(app.instant(), app.settings().reminderLead());
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toEpochMilli(), alarm);
    }

    public static PrayerClock clock(App app) {
        Settings settings = app.settings();
        return new PrayerClock(app.prayers().city(settings.city()), app.prayers().method());
    }

    /** Before Android 13 the person allows notifications by installing the app. */
    static boolean isAllowed(Context context) {
        boolean granted =
                Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                        || ContextCompat.checkSelfPermission(
                                        context, Manifest.permission.POST_NOTIFICATIONS)
                                == PackageManager.PERMISSION_GRANTED;
        return granted && NotificationManagerCompat.from(context).areNotificationsEnabled();
    }

    /** Shows the notification, except during tarawih mode, which stays silent (FR-056). */
    static void show(App app) {
        Context words = Language.apply(app);
        if (!isAllowed(app) || app.isPraying()) {
            return;
        }
        NotificationManager manager = app.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(
                new NotificationChannel(
                        CHANNEL,
                        words.getString(R.string.reminder_channel),
                        NotificationManager.IMPORTANCE_DEFAULT));
        PrayerClock clock = clock(app);
        String isha = new Words(words).time(clock.times(clock.today(app.instant())).isha());
        PendingIntent open =
                PendingIntent.getActivity(
                        app,
                        0,
                        new Intent(app, HomeActivity.class)
                                .addFlags(
                                        Intent.FLAG_ACTIVITY_NEW_TASK
                                                | Intent.FLAG_ACTIVITY_CLEAR_TOP),
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification notification =
                new NotificationCompat.Builder(app, CHANNEL)
                        .setSmallIcon(R.drawable.ic_moon)
                        .setColor(app.getColor(R.color.anis_primary))
                        .setContentTitle(
                                words.getString(R.string.reminder_notification_title, isha))
                        .setContentText(words.getString(R.string.reminder_notification_body))
                        .setCategory(NotificationCompat.CATEGORY_REMINDER)
                        .setContentIntent(open)
                        .setAutoCancel(true)
                        .build();
        manager.notify(ID, notification);
    }
}
