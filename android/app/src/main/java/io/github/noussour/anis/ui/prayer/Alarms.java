package io.github.noussour.anis.ui.prayer;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import io.github.noussour.anis.App;
import java.time.Instant;

/**
 * Everything that Anis does at a chosen time. Each kind has one alarm at a time and sets the next
 * one when it rings.
 */
public final class Alarms {
    private Alarms() {}

    /** Changes the city of the prayer times, and every alarm with it. */
    public static void useCity(App app, String code) {
        app.settings().setCity(code);
        schedule(app);
    }

    /** Sets every alarm again. The system forgets them when the phone restarts. */
    public static void schedule(App app) {
        Reminder.schedule(app);
        Adhan.schedule(app);
        NextPrayer.refresh(app);
    }

    /** Stops an adhan that is still heard. */
    public static void hush(App app) {
        Adhan.stop(app);
    }

    static PendingIntent intent(App app, String action) {
        return PendingIntent.getBroadcast(
                app,
                0,
                new Intent(app, ReminderReceiver.class).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /**
     * At the minute itself, also while the phone sleeps. Only Android 12 lets the person refuse it,
     * and then the alarm may be late.
     */
    static void setExact(App app, int clock, Instant time, PendingIntent alarm) {
        AlarmManager alarms = app.getSystemService(AlarmManager.class);
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(clock, time.toEpochMilli(), alarm);
        } else {
            alarms.setAndAllowWhileIdle(clock, time.toEpochMilli(), alarm);
        }
    }
}
