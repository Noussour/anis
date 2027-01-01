package io.github.noussour.anis.ui.prayer;

import android.Manifest;
import android.app.AlarmManager;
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
import io.github.noussour.anis.domain.City;
import io.github.noussour.anis.domain.PrayerClock;
import io.github.noussour.anis.ui.Language;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.home.HomeActivity;
import java.time.Duration;
import java.time.Instant;

/** The notification some minutes before each prayer that the person chose (FR-061). */
public final class Reminder {
    static final String ACTION = "io.github.noussour.anis.REMINDER";
    private static final String CHANNEL = "reminder";
    private static final int ID = 1;

    /** The minutes before a prayer that can be chosen, 0 for no reminder. */
    static final int[] LEADS = {0, 5, 10, 15, 20, 30, 45, 60};

    private Reminder() {}

    /** Sets the next alarm, or removes it when no prayer has a reminder. */
    public static void schedule(App app) {
        PendingIntent alarm = Alarms.intent(app, ACTION);
        app.getSystemService(AlarmManager.class).cancel(alarm);
        Instant next = clock(app).nextReminder(app.instant(), app.settings()::reminderLead);
        if (next != null) {
            Alarms.setExact(app, AlarmManager.RTC_WAKEUP, next, alarm);
        }
    }

    public static PrayerClock clock(App app) {
        Settings settings = app.settings();
        City city = app.prayers().city(settings.city());
        return new PrayerClock(
                city,
                settings.hanafiAsr()
                        ? app.prayers().hanafiMethod(city)
                        : app.prayers().method(city));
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

    /**
     * Nothing when the prayer has started meanwhile, and never during tarawih mode, which stays
     * silent (FR-056).
     */
    static void show(App app) {
        PrayerClock.Start start = clock(app).toRemind(app.instant(), app.settings()::reminderLead);
        if (start == null || app.isPraying() || !isAllowed(app)) {
            return;
        }
        Context context = Language.apply(app);
        Words words = new Words(context);
        NotificationManager manager = app.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(
                new NotificationChannel(
                        CHANNEL,
                        context.getString(R.string.reminders_title),
                        NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent open =
                PendingIntent.getActivity(
                        app,
                        0,
                        new Intent(app, HomeActivity.class)
                                .addFlags(
                                        Intent.FLAG_ACTIVITY_NEW_TASK
                                                | Intent.FLAG_ACTIVITY_CLEAR_TOP),
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        String prayer = words.call(start.call());
        Duration lead = Duration.ofMinutes(app.settings().reminderLead(start.call()));
        manager.notify(
                ID,
                new NotificationCompat.Builder(app, CHANNEL)
                        .setSmallIcon(PrayerIcon.of(start.prayer()))
                        .setColor(app.getColor(R.color.anis_primary))
                        .setContentTitle(
                                context.getString(
                                        R.string.adhan_notification_title,
                                        prayer,
                                        words.time(start.time())))
                        .setContentText(
                                context.getString(
                                        R.string.reminders_before, words.duration(lead), prayer))
                        .setCategory(NotificationCompat.CATEGORY_REMINDER)
                        .setContentIntent(open)
                        .setTimeoutAfter(
                                Duration.between(app.instant(), start.instant()).toMillis())
                        .setAutoCancel(true)
                        .build());
    }
}
