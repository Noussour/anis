package io.github.noussour.anis.ui.prayer;

import static android.provider.Settings.System.DEFAULT_NOTIFICATION_URI;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.net.Uri;
import androidx.core.app.NotificationCompat;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.data.SoundFiles;
import io.github.noussour.anis.domain.AdhanVoice;
import io.github.noussour.anis.domain.Call;
import io.github.noussour.anis.domain.CallMode;
import io.github.noussour.anis.domain.OwnAdhan;
import io.github.noussour.anis.domain.PrayerClock;
import io.github.noussour.anis.ui.Language;
import io.github.noussour.anis.ui.Words;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

/**
 * The announcement of each prayer when it starts (FR-062): with the adhan or a sound of the phone,
 * by vibrating, or not at all. Off until the person chooses.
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
                new NotificationCompat.Builder(app, channel(app, context, mode, start.call()))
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

    /** An adhan stops with its notification. */
    static void stop(App app) {
        app.getSystemService(NotificationManager.class).cancel(ID);
    }

    static PendingIntent open(App app) {
        return PendingIntent.getActivity(
                app,
                1,
                new Intent(app, PrayersActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /**
     * The adhan of Fajr has two more phrases, so only the recording that the person added for it
     * can announce it. Sunrise is not a prayer, so it never has an adhan.
     */
    static Uri sound(App app, Call call) {
        Settings settings = app.settings();
        String voice = settings.callVoice();
        boolean fajr = call == Call.FAJR;
        if (fajr || (Settings.OWN.equals(voice) && call != Call.SUNRISE)) {
            OwnAdhan own = settings.ownAdhan(fajr);
            if (own != null && SoundFiles.exists(app, own)) {
                return Uri.parse(own.address());
            }
        }
        if (voice != null && !fajr && call != Call.SUNRISE) {
            return recording(app, app.voices().voice(voice));
        }
        String chosen = settings.callSound();
        return chosen.isEmpty() ? DEFAULT_NOTIFICATION_URI : Uri.parse(chosen);
    }

    /** The voice of every prayer but Fajr, when the person did not choose a sound of the phone. */
    static String voiceName(App app, Words words) {
        String voice = app.settings().callVoice();
        OwnAdhan own = app.settings().ownAdhan(false);
        return own != null && Settings.OWN.equals(voice)
                ? own.name()
                : words.voice(app.voices().voice(voice));
    }

    /** By its name, because its number changes from one version of the app to the next. */
    static Uri recording(App app, AdhanVoice voice) {
        return new Uri.Builder()
                .scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
                .authority(app.getPackageName())
                .appendPath("raw")
                .appendPath("adhan_" + voice.id())
                .build();
    }

    private static String channelId(Uri sound) {
        return SOUND + Integer.toHexString(sound.hashCode());
    }

    /** Fajr and sunrise are named in the settings of the phone when they sound different. */
    private static String name(App app, Context context, Call call) {
        String name = context.getString(R.string.adhan_channel);
        return sound(app, call).equals(sound(app, Call.ASR))
                ? name
                : context.getString(R.string.adhan_state, name, new Words(context).call(call));
    }

    /** Creates the channel again, because its name follows the language. */
    private static String channel(App app, Context context, CallMode mode, Call call) {
        NotificationManager manager = app.getSystemService(NotificationManager.class);
        boolean loud = mode == CallMode.SOUND;
        Uri sound = sound(app, call);
        Set<String> used = new HashSet<>();
        for (Call other : Call.values()) {
            used.add(channelId(sound(app, other)));
        }
        for (NotificationChannel old : manager.getNotificationChannels()) {
            if (old.getId().startsWith(SOUND) && !used.contains(old.getId())) {
                manager.deleteNotificationChannel(old.getId());
            }
        }
        NotificationChannel channel =
                new NotificationChannel(
                        loud ? channelId(sound) : VIBRATE,
                        loud
                                ? name(app, context, call)
                                : context.getString(R.string.adhan_channel_vibrate),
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
