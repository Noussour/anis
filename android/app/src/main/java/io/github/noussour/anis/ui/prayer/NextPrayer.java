package io.github.noussour.anis.ui.prayer;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Build;
import android.os.SystemClock;
import android.widget.RemoteViews;
import androidx.annotation.ColorRes;
import androidx.core.app.NotificationCompat;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.domain.PrayerClock;
import io.github.noussour.anis.ui.Language;
import io.github.noussour.anis.ui.Words;
import java.time.Instant;
import java.time.LocalDate;

/**
 * The next prayer among the notifications, with its timer (FR-063). The system counts the seconds
 * itself, so nothing of Anis runs between two prayers.
 */
public final class NextPrayer {
    static final String ACTION = "io.github.noussour.anis.NEXT_PRAYER";
    private static final String CHANNEL = "next_prayer";
    private static final int ID = 3;

    private NextPrayer() {}

    /** It is wanted, but this phone needs a permission that the person was never asked for. */
    public static boolean hasToAsk(App app) {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && app.settings().nextPrayerShown()
                && !app.settings().notificationsAsked()
                && !Reminder.isAllowed(app);
    }

    /**
     * Shows it as the settings ask, or removes it. During tarawih mode nothing may appear (FR-056),
     * so the screen calls this again when the prayer is over.
     */
    public static void refresh(App app) {
        PendingIntent alarm = Alarms.intent(app, ACTION);
        app.getSystemService(AlarmManager.class).cancel(alarm);
        NotificationManager manager = app.getSystemService(NotificationManager.class);
        if (!app.settings().nextPrayerShown() || !Reminder.isAllowed(app)) {
            manager.cancel(ID);
            return;
        }
        PrayerClock clock = Reminder.clock(app);
        Instant now = app.instant();
        // Not a reason to wake the phone: nobody looks at it while it sleeps.
        Alarms.setExact(app, AlarmManager.RTC, clock.nextChange(now), alarm);
        if (!app.isPraying()) {
            show(app, manager, clock.countdown(now), clock.today(now));
        }
    }

    private static void show(
            App app, NotificationManager manager, PrayerClock.Countdown countdown, LocalDate day) {
        Context context = Language.apply(app);
        Words words = new Words(context);
        NotificationChannel channel =
                new NotificationChannel(
                        CHANNEL,
                        context.getString(R.string.next_prayer_title),
                        NotificationManager.IMPORTANCE_LOW); // Never a sound.
        channel.setShowBadge(false);
        manager.createNotificationChannel(channel);

        PrayerClock.Start start = countdown.start();
        String prayer =
                context.getString(
                        R.string.next_prayer_name,
                        words.call(start.call()),
                        words.time(start.time()));
        String place =
                context.getString(
                        R.string.two_facts,
                        words.city(app.prayers().city(app.settings().city())),
                        words.hijri(day));
        RemoteViews views = new RemoteViews(app.getPackageName(), R.layout.notification_next);
        int direction = context.getResources().getConfiguration().getLayoutDirection();
        views.setInt(R.id.next, "setLayoutDirection", direction);
        views.setTextViewText(R.id.place, place);
        views.setTextViewText(R.id.name, prayer);
        views.setChronometer(
                R.id.left,
                SystemClock.elapsedRealtime() + countdown.left().toMillis(),
                countdown.isAhead() ? "\u2212%s" : "+%s",
                true);
        views.setChronometerCountDown(R.id.left, countdown.isAhead());
        colour(app, views, countdown.isAhead() ? R.color.anis_ahead : R.color.anis_elapsed);
        manager.notify(
                ID,
                new NotificationCompat.Builder(app, CHANNEL)
                        .setSmallIcon(PrayerIcon.of(start.prayer()))
                        .setColor(app.getColor(R.color.anis_primary))
                        .setStyle(new NotificationCompat.DecoratedCustomViewStyle())
                        .setCustomContentView(views)
                        .setContentTitle(prayer) // For a watch, which has no room for the views.
                        .setContentText(place)
                        .setCategory(NotificationCompat.CATEGORY_STATUS)
                        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                        .setContentIntent(Adhan.open(app))
                        .setOngoing(true)
                        .setOnlyAlertOnce(true)
                        .setShowWhen(false)
                        .setSilent(true)
                        .build());
    }

    /** The notifications follow the theme of the phone, not the one of Anis. */
    private static void colour(App app, RemoteViews views, @ColorRes int colour) {
        int day = colour(app, colour, Configuration.UI_MODE_NIGHT_NO);
        int night = colour(app, colour, Configuration.UI_MODE_NIGHT_YES);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            views.setColorInt(R.id.left, "setTextColor", day, night);
        } else {
            int mode = Resources.getSystem().getConfiguration().uiMode;
            boolean dark =
                    (mode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
            views.setTextColor(R.id.left, dark ? night : day);
        }
    }

    private static int colour(App app, @ColorRes int colour, int mode) {
        Configuration change = new Configuration();
        change.fontScale = 0; // Means "not set".
        change.uiMode = mode;
        return app.createConfigurationContext(change).getColor(colour);
    }
}
