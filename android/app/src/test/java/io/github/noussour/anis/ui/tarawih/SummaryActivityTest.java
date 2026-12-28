package io.github.noussour.anis.ui.tarawih;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Dialog;
import android.content.Intent;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.data.Surah;
import io.github.noussour.anis.domain.KhatmaDraft;
import io.github.noussour.anis.domain.KhatmaKind;
import io.github.noussour.anis.domain.Night;
import io.github.noussour.anis.domain.NightLog;
import io.github.noussour.anis.domain.PrayerDraft;
import io.github.noussour.anis.domain.Recall;
import io.github.noussour.anis.domain.School;
import io.github.noussour.anis.ui.khatma.VersePicker;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.shadows.ShadowDialog;

/** FR-057: nothing is saved before the person confirms, and the person can correct everything. */
@RunWith(AndroidJUnit4.class)
public class SummaryActivityTest {
    private static final Instant START = Instant.parse("2027-02-08T20:00:00Z");

    private App app;
    private long user;
    private long khatma;

    @Before
    public void setUp() throws Exception {
        app = ApplicationProvider.getApplicationContext();
        user =
                app.accounts()
                        .signUp(
                                "Sara",
                                "sara@example.org",
                                "correct horse".toCharArray(),
                                "16",
                                School.MALIKI);
        LocalDate first = LocalDate.of(2027, 2, 8);
        khatma =
                app.khatmas()
                        .create(
                                user,
                                new KhatmaDraft(
                                        "Test", KhatmaKind.TARAWIH, 0, first, 29, 8, 0, 6214, ""));
        Night night = new Night(0, 40, List.of(10, 20, 30, 40));
        app.drafts()
                .save(
                        new PrayerDraft(
                                user,
                                khatma,
                                1,
                                night,
                                12,
                                2,
                                START,
                                START.plusSeconds(1500),
                                null));
    }

    @Test
    public void savesTheEstimate() throws Exception {
        try (ActivityScenario<SummaryActivity> screen = open()) {
            assertTrue(app.khatmas().logs(user, khatma).isEmpty());
            screen.onActivity(activity -> activity.findViewById(R.id.submit).performClick());
            waitForWork();
        }
        NightLog log = app.khatmas().logs(user, khatma).get(0);
        assertEquals(20, log.end());
        assertEquals(Integer.valueOf(25), log.minutes());
        assertNull(app.drafts().read(user));
    }

    /** FR-058: the answer about each surah, and a surah that was recited without an answer. */
    @Test
    public void remembersHowTheSurahsWereRecited() throws Exception {
        List<Surah> all = app.quran().index().surahs();
        Night night = Night.chosen(List.of(all.get(112).part(), all.get(113).part()), 6214);
        app.drafts().save(new PrayerDraft(0, 0, 0, night, 8, 1, START, START, null));
        try (ActivityScenario<SummaryActivity> screen = openExample()) {
            screen.onActivity(activity -> activity.findViewById(R.id.by_heart).performClick());
            screen.recreate();
            waitForWork();
            screen.onActivity(activity -> activity.findViewById(R.id.submit).performClick());
            waitForWork();
        }
        Map<Integer, Recall> memory = app.recalls().all(user);
        assertEquals(1, memory.get(113).step());
        assertEquals(0, memory.get(114).step());
        assertTrue(memory.get(114).last() > 0);
        assertTrue(app.recalls().all(Settings.GUEST).isEmpty());
        assertNull(app.drafts().read(Settings.GUEST));
    }

    /** FR-058: the surahs that were recited count, and not the ones that were only proposed. */
    @Test
    public void asksAboutTheSurahsThatWereRecited() throws Exception {
        List<Surah> all = app.quran().index().surahs();
        Night night = Night.chosen(List.of(all.get(112).part(), all.get(113).part()), 6214);
        PrayerDraft draft =
                new PrayerDraft(0, 0, 0, night, 0, 0, START, START, null)
                        .at(6, 1, START) // The first surah and its mark.
                        .leftAt(all.get(102).start() + 1, 6214);
        for (int verse = all.get(102).start(); verse < all.get(102).end(); verse++) {
            draft = draft.at(verse, 0, START);
        }
        app.drafts().save(draft);
        try (ActivityScenario<SummaryActivity> screen = openExample()) {
            screen.onActivity(activity -> activity.findViewById(R.id.submit).performClick());
            waitForWork();
        }
        assertEquals(Set.of(103, 113), app.recalls().all(user).keySet());
        assertEquals("another reading does not move", 1, app.settings().startVerse());
    }

    /** FR-058: the next reading goes on where this one stopped. */
    @Test
    public void remembersWhereTheReadingStopped() throws Exception {
        assertEquals(1, app.settings().startVerse());
        Night everything = Night.chosen(List.of(), 6214);
        app.drafts().save(new PrayerDraft(0, 0, 0, everything, 254, 0, START, START, null));
        try (ActivityScenario<SummaryActivity> screen = openExample()) {
            screen.onActivity(activity -> activity.findViewById(R.id.submit).performClick());
        }
        assertEquals(255, app.settings().startVerse());
    }

    private ActivityScenario<SummaryActivity> openExample() throws Exception {
        ActivityScenario<SummaryActivity> screen =
                ActivityScenario.launch(
                        new Intent(app, SummaryActivity.class).putExtra("userId", 0L));
        waitForWork();
        return screen;
    }

    /** A day of reading has no rak'at: the verse before the first one on the screen is proposed. */
    @Test
    public void savesADayOfReading() throws Exception {
        LocalDate first = LocalDate.of(2027, 5, 1);
        long daily =
                app.khatmas()
                        .create(
                                user,
                                new KhatmaDraft(
                                        "Mine", KhatmaKind.DAILY, 0, first, 90, 1, 0, 6214, ""));
        Night day = new Night(0, 70, List.of(70));
        app.drafts()
                .save(
                        new PrayerDraft(
                                user, daily, 1, day, 33, 0, START, START.plusSeconds(600), null));
        try (ActivityScenario<SummaryActivity> screen = open()) {
            screen.onActivity(activity -> {
                assertEquals(View.GONE, activity.findViewById(R.id.arches).getVisibility());
                assertEquals(View.GONE, activity.findViewById(R.id.rakaat_count).getVisibility());
                activity.findViewById(R.id.submit).performClick();
            });
            waitForWork();
        }
        assertEquals(33, app.khatmas().logs(user, daily).get(0).end());
        assertEquals(List.of(), app.khatmas().rakaaEnds(user, daily, 1));
    }

    @Test
    public void savesACorrection() throws Exception {
        try (ActivityScenario<SummaryActivity> screen = open()) {
            screen.onActivity(activity -> {
                // The third arch, then two verses more.
                activity.<ViewGroup>findViewById(R.id.arches).getChildAt(2).performClick();
                VersePicker verse = activity.findViewById(R.id.verse);
                assertEquals(30, verse.verse());
                verse.select(32);
                activity.findViewById(R.id.submit).performClick();
            });
            waitForWork();
        }
        assertEquals(32, app.khatmas().logs(user, khatma).get(0).end());
    }

    @Test
    public void aSecondTapOnTheLastArchTakesItAway() throws Exception {
        try (ActivityScenario<SummaryActivity> screen = open()) {
            screen.onActivity(activity -> {
                ViewGroup arches = activity.findViewById(R.id.arches);
                arches.getChildAt(1).performClick();
                assertTrue(arches.getChildAt(0).isSelected());
                assertFalse(arches.getChildAt(1).isSelected());
                arches.getChildAt(0).performClick();
                assertFalse("nothing to save", activity.findViewById(R.id.submit).isEnabled());
            });
        }
    }

    /** The wheels stop at the last verse, so a verse that does not exist cannot be saved. */
    @Test
    public void refusesAWrongVerse() throws Exception {
        try (ActivityScenario<SummaryActivity> screen = open()) {
            screen.onActivity(activity -> {
                VersePicker verse = activity.findViewById(R.id.verse);
                verse.select(99999);
                assertTrue(verse.verse() <= 6214);
                verse.select(-1);
                assertEquals(1, verse.verse());
            });
        }
    }

    /** Otherwise the person could never start another prayer. */
    @Test
    public void forgetsThePrayerOfADeletedKhatma() throws Exception {
        app.khatmas().delete(user, khatma);
        try (ActivityScenario<SummaryActivity> screen = open()) {
            assertNull(app.drafts().read(user));
            Dialog message = ShadowDialog.getLatestDialog();
            assertTrue("the person is told why", message.isShowing());
            message.dismiss();
            shadowOf(Looper.getMainLooper()).idle();
            screen.onActivity(activity -> assertTrue(activity.isFinishing()));
        }
    }

    private ActivityScenario<SummaryActivity> open() throws Exception {
        ActivityScenario<SummaryActivity> screen =
                ActivityScenario.launch(
                        new Intent(app, SummaryActivity.class).putExtra("userId", user));
        waitForWork();
        return screen;
    }

    private void waitForWork() throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        app.background().execute(done::countDown); // One thread: runs after the earlier work.
        done.await();
        shadowOf(Looper.getMainLooper()).idle();
    }
}
