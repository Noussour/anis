package io.github.noussour.anis.ui;

import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.Intent;
import android.os.Looper;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ActivityScenario.ActivityAction;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.github.takahirom.roborazzi.RoborazziKt;
import com.github.takahirom.roborazzi.RoborazziOptions;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.domain.KhatmaDraft;
import io.github.noussour.anis.domain.KhatmaForm;
import io.github.noussour.anis.domain.Mushaf;
import io.github.noussour.anis.domain.Night;
import io.github.noussour.anis.domain.Planner;
import io.github.noussour.anis.domain.PrayerDraft;
import io.github.noussour.anis.domain.Schedule;
import io.github.noussour.anis.domain.School;
import io.github.noussour.anis.ui.account.ChangePasswordActivity;
import io.github.noussour.anis.ui.account.EditProfileActivity;
import io.github.noussour.anis.ui.account.LoginActivity;
import io.github.noussour.anis.ui.account.ProfileActivity;
import io.github.noussour.anis.ui.account.SignUpActivity;
import io.github.noussour.anis.ui.group.GroupActivity;
import io.github.noussour.anis.ui.group.GroupsActivity;
import io.github.noussour.anis.ui.home.HomeActivity;
import io.github.noussour.anis.ui.khatma.KhatmaActivity;
import io.github.noussour.anis.ui.khatma.KhatmaFormActivity;
import io.github.noussour.anis.ui.khatma.KhatmaState;
import io.github.noussour.anis.ui.khatma.KhatmasActivity;
import io.github.noussour.anis.ui.khatma.NightActivity;
import io.github.noussour.anis.ui.prayer.PrayersActivity;
import io.github.noussour.anis.ui.prayer.QiblaActivity;
import io.github.noussour.anis.ui.quran.QuranActivity;
import io.github.noussour.anis.ui.quran.ReaderActivity;
import io.github.noussour.anis.ui.settings.SettingsActivity;
import io.github.noussour.anis.ui.tarawih.PrepareActivity;
import io.github.noussour.anis.ui.tarawih.SummaryActivity;
import io.github.noussour.anis.ui.tarawih.TarawihActivity;
import io.github.noussour.anis.ui.welcome.WelcomeActivity;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/**
 * Draws each screen without an emulator, in Arabic dark and in English light. `make
 * android-screens` writes the images; the other test runs only check that every screen opens.
 */
@RunWith(AndroidJUnit4.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 37)
public class ScreenshotTest {
    private static final String PHONE = "-w411dp-h891dp-420dpi";
    private static final char[] PASSWORD = "ramadan-2027".toCharArray();

    private App app;

    @Before
    public void setUp() {
        app = ApplicationProvider.getApplicationContext();
        // The evening of the fifth night of the demo khatma.
        app.setClock(
                Clock.fixed(Instant.parse("2027-02-11T17:55:00Z"), ZoneId.of("Africa/Algiers")));
    }

    @Test
    public void welcome() throws Exception {
        draw("welcome", new Intent(app, WelcomeActivity.class));
    }

    @Test
    public void homeForAGuest() throws Exception {
        draw("home_guest", new Intent(app, HomeActivity.class));
    }

    @Test
    public void plan() throws Exception {
        draw("plan", new Intent(app, KhatmaActivity.class));
    }

    @Test
    public void login() throws Exception {
        draw("login", new Intent(app, LoginActivity.class));
    }

    @Test
    public void signUp() throws Exception {
        draw("sign_up", new Intent(app, SignUpActivity.class));
    }

    @Test
    public void profileForAGuest() throws Exception {
        draw("profile_guest", new Intent(app, ProfileActivity.class));
    }

    @Test
    public void khatmasForAGuest() throws Exception {
        draw("khatmas_guest", new Intent(app, KhatmasActivity.class));
    }

    @Test
    public void profile() throws Exception {
        demoAccount();
        draw("profile", new Intent(app, ProfileActivity.class));
    }

    @Test
    public void editProfile() throws Exception {
        demoAccount();
        draw("profile_edit", new Intent(app, EditProfileActivity.class));
    }

    @Test
    public void changePassword() throws Exception {
        demoAccount();
        draw("password", new Intent(app, ChangePasswordActivity.class));
    }

    @Test
    public void homeForAMember() throws Exception {
        demoKhatma();
        draw("home", new Intent(app, HomeActivity.class));
    }

    @Test
    public void homeWithoutAKhatma() throws Exception {
        demoAccount();
        draw("home_empty", new Intent(app, HomeActivity.class));
    }

    @Test
    public void khatmas() throws Exception {
        demoKhatma();
        draw("khatmas", new Intent(app, KhatmasActivity.class));
    }

    @Test
    public void khatmasFiltered() throws Exception {
        demoKhatma();
        draw(
                "khatmas_filter",
                new Intent(app, KhatmasActivity.class),
                screen -> screen.findViewById(R.id.filter).performClick());
    }

    @Test
    public void khatmasEmpty() throws Exception {
        demoAccount();
        draw("khatmas_empty", new Intent(app, KhatmasActivity.class));
    }

    @Test
    public void khatmaForm() throws Exception {
        demoAccount();
        draw("khatma_form", new Intent(app, KhatmaFormActivity.class));
    }

    @Test
    public void khatmaEdit() throws Exception {
        long khatma = demoKhatma();
        draw("khatma_edit", new Intent(app, KhatmaFormActivity.class).putExtra("khatmaId", khatma));
    }

    @Test
    public void khatma() throws Exception {
        long khatma = demoKhatma();
        draw("khatma", new Intent(app, KhatmaActivity.class).putExtra("khatmaId", khatma));
    }

    @Test
    public void night() throws Exception {
        long khatma = demoKhatma();
        draw(
                "night",
                new Intent(app, NightActivity.class)
                        .putExtra("khatmaId", khatma)
                        .putExtra("night", 5));
    }

    @Test
    public void groups() throws Exception {
        demoGroup();
        draw("groups", new Intent(app, GroupsActivity.class));
    }

    @Test
    public void groupsEmpty() throws Exception {
        demoAccount();
        draw("groups_empty", new Intent(app, GroupsActivity.class));
    }

    @Test
    public void group() throws Exception {
        long group = demoGroup();
        draw("group", new Intent(app, GroupActivity.class).putExtra("groupId", group));
    }

    @Test
    public void groupKhatma() throws Exception {
        long group = demoGroup();
        long leader = app.accounts().current().id();
        long khatma =
                app.khatmas()
                        .create(
                                leader,
                                new KhatmaDraft(
                                        "Family khatma",
                                        group,
                                        LocalDate.of(2027, 2, 7),
                                        10,
                                        8,
                                        0,
                                        app.quran().mushaf().last(),
                                        "At home, after Isha"));
        app.khatmas().logNight(leader, khatma, 1, 1500, null, List.of());
        draw("khatma_group", new Intent(app, KhatmaActivity.class).putExtra("khatmaId", khatma));
    }

    private long demoGroup() throws Exception {
        app.accounts().signUp("Yacine Benali", "yacine@example.org", PASSWORD, "31", School.MALIKI);
        app.accounts().signUp("Amina Benali", "amina@example.org", PASSWORD, "16", School.MALIKI);
        long leader = demoAccount();
        long group = app.groups().create(leader, "Benali family");
        app.groups().add(leader, group, "yacine@example.org");
        app.groups().add(leader, group, "amina@example.org");
        return group;
    }

    @Test
    public void quran() throws Exception {
        app.settings().setReadingVerse(0, 300);
        draw("quran", new Intent(app, QuranActivity.class));
    }

    @Test
    public void quranSearch() throws Exception {
        draw(
                "quran_search",
                new Intent(app, QuranActivity.class),
                screen -> ((TextView) screen.findViewById(R.id.search)).setText("يوسف"));
    }

    @Test
    public void quranNothingFound() throws Exception {
        draw(
                "quran_nothing",
                new Intent(app, QuranActivity.class),
                screen -> ((TextView) screen.findViewById(R.id.search)).setText("xyz"));
    }

    @Test
    public void reader() throws Exception {
        draw("reader", new Intent(app, ReaderActivity.class).putExtra("verse", 8));
    }

    @Test
    public void settings() throws Exception {
        draw("settings", new Intent(app, SettingsActivity.class));
    }

    @Test
    public void prayers() throws Exception {
        draw("prayers", new Intent(app, PrayersActivity.class));
    }

    @Test
    public void qiblaWithoutACompass() throws Exception {
        draw("qibla", new Intent(app, QiblaActivity.class));
    }

    @Test
    public void prepareTarawih() throws Exception {
        long khatma = demoKhatma();
        draw("prepare", new Intent(app, PrepareActivity.class).putExtra("khatmaId", khatma));
    }

    @Test
    public void tarawih() throws Exception {
        startPrayer(demoKhatma(), 0, 0);
        draw("tarawih", new Intent(app, TarawihActivity.class).putExtra("userId", me()));
    }

    /** The end of the first rak'a, with the first lines of the next one. */
    @Test
    public void tarawihAtAMark() throws Exception {
        startPrayer(demoKhatma(), 15, 0);
        draw("tarawih_mark", new Intent(app, TarawihActivity.class).putExtra("userId", me()));
    }

    @Test
    public void summary() throws Exception {
        startPrayer(demoKhatma(), 40, 6);
        draw("summary", new Intent(app, SummaryActivity.class).putExtra("userId", me()));
        draw("home_unconfirmed", new Intent(app, HomeActivity.class));
    }

    private long me() {
        return app.accounts().current().id();
    }

    /** The prayer of the fifth night, stopped at this row of the text. */
    private void startPrayer(long khatmaId, int row, int rakaat) throws Exception {
        long user = app.accounts().current().id();
        Schedule.Entry night = KhatmaState.read(app, user, khatmaId).schedule().nextEntry();
        app.drafts()
                .save(
                        new PrayerDraft(
                                user,
                                khatmaId,
                                night.night(),
                                night.verses(),
                                row,
                                rakaat,
                                app.instant().minusSeconds(52 * 60),
                                app.instant()));
    }

    /** Four nights of a full khatma recited as planned. Returns the khatma. */
    private long demoKhatma() throws Exception {
        long user = demoAccount();
        Mushaf mushaf = app.quran().mushaf();
        KhatmaDraft draft =
                new KhatmaDraft(
                        "Ramadan 1448",
                        0,
                        LocalDate.of(2027, 2, 7),
                        KhatmaForm.DEFAULT_NIGHTS,
                        KhatmaForm.DEFAULT_RAKAAT,
                        0,
                        mushaf.last(),
                        "");
        long khatma = app.khatmas().create(user, draft);
        List<Night> plan =
                new Planner(mushaf).plan(0, mushaf.last(), draft.nights(), draft.rakaat());
        for (int night = 1; night <= 4; night++) {
            Night planned = plan.get(night - 1);
            app.khatmas().logNight(user, khatma, night, planned.end(), 45, planned.rakaaEnds());
        }
        return khatma;
    }

    private long demoAccount() throws Exception {
        return app.accounts()
                .signUp("Sara Benali", "sara@example.org", PASSWORD, "16", School.MALIKI);
    }

    private void draw(String name, Intent screen) throws Exception {
        draw(name, screen, activity -> {});
    }

    /** {@code action} does what the person does before the image is taken. */
    private void draw(String name, Intent screen, ActivityAction<Activity> action)
            throws Exception {
        draw(name + "_ar_dark", screen, action, "ar-rDZ" + PHONE, Settings.Theme.DARK);
        draw(name + "_en_light", screen, action, "en" + PHONE, Settings.Theme.LIGHT);
    }

    private void draw(
            String name,
            Intent screen,
            ActivityAction<Activity> action,
            String qualifiers,
            Settings.Theme theme)
            throws Exception {
        RuntimeEnvironment.setQualifiers(qualifiers);
        app.settings().setTheme(theme);
        app.applyTheme();
        try (ActivityScenario<Activity> scenario = ActivityScenario.launch(screen)) {
            waitForWork();
            scenario.onActivity(action);
            waitForWork();
            RoborazziKt.captureScreenRoboImage(
                    "src/test/screenshots/" + name + ".png", new RoborazziOptions());
        }
    }

    /** A screen may start new work when the first one ends, so this waits several times. */
    private void waitForWork() throws Exception {
        for (int i = 0; i < 4; i++) {
            CountDownLatch done = new CountDownLatch(1);
            app.background().execute(done::countDown); // One thread: runs after the earlier work.
            done.await();
            shadowOf(Looper.getMainLooper()).idle();
        }
    }
}
