package io.github.noussour.anis.ui;

import static org.robolectric.Shadows.shadowOf;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Intent;
import android.os.Looper;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ActivityScenario.ActivityAction;
import androidx.test.core.app.ApplicationProvider;
import com.github.takahirom.roborazzi.RoborazziKt;
import com.github.takahirom.roborazzi.RoborazziOptions;
import io.github.noussour.anis.App;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.domain.KhatmaDraft;
import io.github.noussour.anis.domain.KhatmaKind;
import io.github.noussour.anis.domain.Mushaf;
import io.github.noussour.anis.domain.Night;
import io.github.noussour.anis.domain.Planner;
import io.github.noussour.anis.domain.PrayerDraft;
import io.github.noussour.anis.domain.Schedule;
import io.github.noussour.anis.ui.khatma.KhatmaState;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import org.junit.Before;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.util.ReflectionHelpers;
import org.robolectric.util.ReflectionHelpers.ClassParameter;

/** What the drawing tests share: an evening, a person with a khatma, and the camera. */
abstract class ScreenDrawing {
    private static final char[] PASSWORD = "ramadan-2027".toCharArray();

    App app;

    /** The text size that the person chose in the settings of the phone. */
    float textSize = 1;

    @Before
    public void setUp() {
        app = ApplicationProvider.getApplicationContext();
        app.settings().setNotificationsAsked(); // Its question would hide home.
        // The evening of the fifth night of the demo khatma.
        app.setClock(
                Clock.fixed(Instant.parse("2027-02-11T17:55:00Z"), ZoneId.of("Africa/Algiers")));
    }

    final long me() {
        return app.accounts().current().id();
    }

    /** The prayer of the fifth night, stopped at this row of the text. */
    final void startPrayer(long khatmaId, int row, int rakaat) throws Exception {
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
                                app.instant(),
                                null));
    }

    /** Four nights of a full khatma recited as planned. Returns the khatma. */
    final long demoKhatma() throws Exception {
        long user = demoAccount();
        Mushaf mushaf = app.quran().mushaf();
        KhatmaDraft draft =
                new KhatmaDraft(
                        "Ramadan 1448",
                        KhatmaKind.TARAWIH,
                        0,
                        LocalDate.of(2027, 2, 7),
                        KhatmaKind.TARAWIH.defaultNights(),
                        KhatmaKind.TARAWIH.defaultRakaat(),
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

    /** A khatma of a year on its 46th day, in June, with two days missed. Returns the khatma. */
    final long demoDailyKhatma() throws Exception {
        aDayInJune();
        long user = demoAccount();
        Mushaf mushaf = app.quran().mushaf();
        LocalDate start = LocalDate.of(2027, 5, 1);
        KhatmaDraft draft =
                new KhatmaDraft(
                        "My khatma", KhatmaKind.DAILY, 0, start, 365, 1, 0, mushaf.last(), "");
        long khatma = app.khatmas().create(user, draft);
        List<Night> plan = new Planner(mushaf).plan(0, mushaf.last(), 365, 1);
        for (int day = 1; day <= 45; day++) {
            if (day != 38 && day != 41) {
                app.khatmas().logNight(user, khatma, day, plan.get(day - 1).end(), 10, List.of());
            }
        }
        return khatma;
    }

    /** Far from Ramadan. */
    final void aDayInJune() {
        app.setClock(
                Clock.fixed(Instant.parse("2027-06-15T07:20:00Z"), ZoneId.of("Africa/Algiers")));
    }

    final long demoAccount() throws Exception {
        return app.accounts().signUp("Sara Benali", "sara@example.org", PASSWORD, "16");
    }

    final long demoGroup() throws Exception {
        app.accounts().signUp("Yacine Benali", "yacine@example.org", PASSWORD, "31");
        app.accounts().signUp("Amina Benali", "amina@example.org", PASSWORD, "16");
        long leader = demoAccount();
        long group = app.groups().create(leader, "Benali family");
        app.groups().add(leader, group, "yacine@example.org");
        app.groups().add(leader, group, "amina@example.org");
        return group;
    }

    final void draw(
            String name,
            Intent screen,
            ActivityAction<Activity> action,
            String qualifiers,
            Settings.Theme theme)
            throws Exception {
        draw(name, screen, action, qualifiers, theme, activity -> {});
    }

    /** {@code check} looks at the screen that was drawn, so the picture is there when it fails. */
    final void draw(
            String name,
            Intent screen,
            ActivityAction<Activity> action,
            String qualifiers,
            Settings.Theme theme,
            ActivityAction<Activity> check)
            throws Exception {
        RuntimeEnvironment.setQualifiers(qualifiers);
        RuntimeEnvironment.setFontScale(textSize);
        // A picture shows the screen at rest, not the first moment of a motion.
        ReflectionHelpers.callStaticMethod(
                ValueAnimator.class, "setDurationScale", ClassParameter.from(float.class, 0f));
        app.settings().setTheme(theme);
        app.applyTheme();
        try (ActivityScenario<Activity> scenario = ActivityScenario.launch(screen)) {
            waitForWork();
            scenario.onActivity(action);
            waitForWork();
            RoborazziKt.captureScreenRoboImage(
                    "src/test/screenshots/" + name + ".png", new RoborazziOptions());
            scenario.onActivity(check);
        }
    }

    /** A screen may start new work when the first one ends, so this waits several times. */
    final void waitForWork() throws Exception {
        for (int i = 0; i < 4; i++) {
            CountDownLatch done = new CountDownLatch(1);
            app.background().execute(done::countDown); // One thread: runs after the earlier work.
            done.await();
            shadowOf(Looper.getMainLooper()).idle();
        }
    }
}
