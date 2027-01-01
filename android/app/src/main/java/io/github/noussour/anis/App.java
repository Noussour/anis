package io.github.noussour.anis;

import android.app.Application;
import android.app.UiModeManager;
import android.content.Context;
import android.graphics.Rect;
import android.os.Build;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.appcompat.app.AppCompatDelegate;
import io.github.noussour.anis.data.AccountRepository;
import io.github.noussour.anis.data.AdhanVoices;
import io.github.noussour.anis.data.GroupRepository;
import io.github.noussour.anis.data.KhatmaRepository;
import io.github.noussour.anis.data.PrayerDraftStore;
import io.github.noussour.anis.data.PrayerSpec;
import io.github.noussour.anis.data.QuranDatabase;
import io.github.noussour.anis.data.RecallRepository;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.data.UserDatabase;
import io.github.noussour.anis.ui.prayer.Alarms;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Holds the objects that live as long as the app. */
public class App extends Application {
    private final ExecutorService background = Executors.newSingleThreadExecutor();

    /** Null for the clock of the phone. */
    @Nullable private Clock clock;

    private boolean praying;
    private Rect fold;
    private Settings settings;
    private QuranDatabase quran;
    private PrayerSpec prayers;
    private AdhanVoices voices;
    private AccountRepository accounts;
    private GroupRepository groups;
    private KhatmaRepository khatmas;
    private RecallRepository recalls;
    private PrayerDraftStore drafts;

    public static App of(Context context) {
        return (App) context.getApplicationContext();
    }

    @Override
    public void onCreate() {
        super.onCreate();
        UserDatabase users = new UserDatabase(this);
        settings = new Settings(this);
        quran = new QuranDatabase(this);
        prayers = new PrayerSpec(this);
        background.execute(prayers::prepare);
        voices = new AdhanVoices(this);
        accounts = new AccountRepository(users);
        groups = new GroupRepository(users);
        khatmas = new KhatmaRepository(users);
        recalls = new RecallRepository(users);
        drafts = new PrayerDraftStore(this);
        applyTheme();
    }

    public Settings settings() {
        return settings;
    }

    public QuranDatabase quran() {
        return quran;
    }

    public PrayerSpec prayers() {
        return prayers;
    }

    public AdhanVoices voices() {
        return voices;
    }

    public AccountRepository accounts() {
        return accounts;
    }

    public GroupRepository groups() {
        return groups;
    }

    public KhatmaRepository khatmas() {
        return khatmas;
    }

    public RecallRepository recalls() {
        return recalls;
    }

    public PrayerDraftStore drafts() {
        return drafts;
    }

    /** Every database call and password hash runs here, never on the main thread. */
    public Executor background() {
        return background;
    }

    /** The only source of "now", so that a test can choose the evening. */
    public LocalDateTime now() {
        return LocalDateTime.now(clock());
    }

    public Instant instant() {
        return clock().instant();
    }

    /** Asked each time, because a person may travel to another time zone while the app is open. */
    private Clock clock() {
        return clock == null ? Clock.systemDefaultZone() : clock;
    }

    /** True while the tarawih screen is open: nothing may make a sound or appear then. */
    public boolean isPraying() {
        return praying;
    }

    public void setPraying(boolean praying) {
        this.praying = praying;
        if (praying) {
            Alarms.hush(this); // An adhan lasts minutes, and may have started just before.
        }
    }

    /** Where the last screen was folded, so the next one starts in the right places. */
    @Nullable
    public Rect fold() {
        return fold;
    }

    public void setFold(@Nullable Rect fold) {
        this.fold = fold;
    }

    @VisibleForTesting
    public void setClock(Clock clock) {
        this.clock = clock;
    }

    /** Dark unless the person chose otherwise. */
    public void applyTheme() {
        Settings.Theme theme = settings.theme();
        AppCompatDelegate.setDefaultNightMode(
                switch (theme) {
                    case DARK -> AppCompatDelegate.MODE_NIGHT_YES;
                    case LIGHT -> AppCompatDelegate.MODE_NIGHT_NO;
                    case SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
                });
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Also tells the system, so the start screen has the same theme.
            getSystemService(UiModeManager.class)
                    .setApplicationNightMode(
                            switch (theme) {
                                case DARK -> UiModeManager.MODE_NIGHT_YES;
                                case LIGHT -> UiModeManager.MODE_NIGHT_NO;
                                case SYSTEM -> UiModeManager.MODE_NIGHT_AUTO;
                            });
        }
    }
}
