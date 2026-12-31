package io.github.noussour.anis.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.Intent;
import android.content.res.TypedArray;
import android.os.Looper;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.navigation.NavigationBarView;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.domain.KhatmaDraft;
import io.github.noussour.anis.domain.KhatmaKind;
import io.github.noussour.anis.ui.account.ProfileActivity;
import io.github.noussour.anis.ui.home.HomeActivity;
import io.github.noussour.anis.ui.khatma.KhatmasActivity;
import io.github.noussour.anis.ui.prayer.PrayersActivity;
import io.github.noussour.anis.ui.quran.QuranActivity;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowActivity;

/**
 * FR-080: moving between the five main screens. Robolectric has no stack of activities, so these
 * tests check what is asked from the system, then stop a screen and show it again as it would.
 */
@RunWith(AndroidJUnit4.class)
public class SectionsTest {
    private static final List<Class<? extends AppCompatActivity>> SCREENS =
            List.of(
                    HomeActivity.class,
                    KhatmasActivity.class,
                    QuranActivity.class,
                    PrayersActivity.class,
                    ProfileActivity.class);
    private static final int[] SECTIONS = {
        R.id.section_home,
        R.id.section_khatmas,
        R.id.section_quran,
        R.id.section_prayers,
        R.id.section_profile
    };

    private App app;

    @Before
    public void setUp() {
        app = ApplicationProvider.getApplicationContext();
        RuntimeEnvironment.setQualifiers("en-w411dp-h891dp");
        // A finger. With a keyboard, a list keeps the selected row on the screen instead.
        InstrumentationRegistry.getInstrumentation().setInTouchMode(true);
    }

    @Test
    public void everySectionStaysOpenAndIsNeverOpenedTwice() throws Exception {
        checkEverySection();
    }

    @Test
    @Config(sdk = 26)
    public void theOldestAndroidDoesTheSame() throws Exception {
        // AndroidX declares it for the app. A phone gives it, Robolectric does not.
        shadowOf(app)
                .grantPermissions(
                        app.getPackageName() + ".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION");
        checkEverySection();
    }

    @Test
    public void theSectionsAtTheSideDoTheSame() throws Exception {
        RuntimeEnvironment.setQualifiers("en-w1280dp-h800dp-land-mdpi");
        checkEverySection();
    }

    private void checkEverySection() throws Exception {
        for (int from = 0; from < SECTIONS.length; from++) {
            try (ActivityScenario<? extends AppCompatActivity> screen = open(SCREENS.get(from))) {
                int own = SECTIONS[from];
                screen.onActivity(activity -> {
                    NavigationBarView bar = activity.findViewById(R.id.sections);
                    for (int to = 0; to < SECTIONS.length; to++) {
                        if (SECTIONS[to] != own) {
                            bar.setSelectedItemId(SECTIONS[to]);
                            checkOpened(activity, SCREENS.get(to));
                            assertEquals(own, bar.getSelectedItemId());
                        }
                    }
                });
            }
        }
    }

    /** AC-080-1: each section has its word, and home is where the reading starts. */
    @Test
    public void theSectionsHaveWordsAndStartWhereTheReadingStarts() throws Exception {
        for (String language : new String[] {"ar-rDZ", "en", "fr"}) {
            boolean arabic = language.startsWith("ar");
            RuntimeEnvironment.setQualifiers(language + "-w411dp-h891dp");
            try (ActivityScenario<HomeActivity> home = open(HomeActivity.class)) {
                home.onActivity(activity -> {
                    checkWords(activity);
                    for (int i = 1; i < SECTIONS.length; i++) {
                        int step = left(activity, SECTIONS[i]) - left(activity, SECTIONS[i - 1]);
                        assertEquals(language, arabic, step < 0);
                    }
                });
            }
            RuntimeEnvironment.setQualifiers(language + "-w1280dp-h800dp-land-mdpi");
            try (ActivityScenario<HomeActivity> home = open(HomeActivity.class)) {
                home.onActivity(activity -> {
                    checkWords(activity);
                    int side = left(activity, R.id.sections);
                    assertEquals(language, arabic, side > left(activity, R.id.section_content));
                });
            }
        }
    }

    private static void checkWords(Activity activity) {
        NavigationBarView bar = activity.findViewById(R.id.sections);
        assertEquals(NavigationBarView.LABEL_VISIBILITY_LABELED, bar.getLabelVisibilityMode());
    }

    private static int left(Activity activity, int view) {
        int[] corner = new int[2];
        activity.findViewById(view).getLocationInWindow(corner);
        return corner[0];
    }

    /** The shortcut of Home leads to the section itself, not to a second one. */
    @Test
    public void theNextPrayerOfHomeOpensTheSection() throws Exception {
        try (ActivityScenario<HomeActivity> home = open(HomeActivity.class)) {
            home.onActivity(activity -> {
                activity.findViewById(R.id.next_prayer).performClick();
                checkOpened(activity, PrayersActivity.class);
            });
        }
    }

    /** FR-080: Back from a section returns to Home, whatever was opened before it. */
    @Test
    public void backFromASectionGoesToHome() throws Exception {
        for (Class<? extends AppCompatActivity> section : SCREENS.subList(1, SCREENS.size())) {
            try (ActivityScenario<? extends AppCompatActivity> screen = open(section)) {
                screen.onActivity(activity -> {
                    activity.getOnBackPressedDispatcher().onBackPressed();
                    checkOpened(activity, HomeActivity.class);
                });
            }
        }
    }

    /** FR-080: the sections under Home are closed with it. */
    @Test
    public void backFromHomeLeavesTheApp() throws Exception {
        try (ActivityScenario<HomeActivity> home = open(HomeActivity.class)) {
            home.moveToState(Lifecycle.State.STARTED);
            home.onActivity(activity -> shadowOf(activity).setIsTaskRoot(false));
            home.moveToState(Lifecycle.State.RESUMED);
            home.onActivity(activity -> {
                activity.getOnBackPressedDispatcher().onBackPressed();
                assertTrue(activity.isFinishing());
                assertNull(shadowOf(activity).getNextStartedActivity());
            });
        }
    }

    /** Then the system can show what is behind the app during the gesture. */
    @Test
    public void backBelongsToTheSystemWhenHomeIsAlone() throws Exception {
        try (ActivityScenario<HomeActivity> home = open(HomeActivity.class)) {
            home.onActivity(activity ->
                    assertFalse(activity.getOnBackPressedDispatcher().hasEnabledCallbacks()));
        }
    }

    /** FR-041: the search and the place in its results. */
    @Test
    public void theQuranSectionKeepsItsSearchAndItsPlace() throws Exception {
        try (ActivityScenario<QuranActivity> screen = open(QuranActivity.class)) {
            for (String search : new String[] {"", "al"}) {
                screen.onActivity(
                        activity -> activity.<TextView>findViewById(R.id.search).setText(search));
                waitForWork();
                scroll(screen, R.id.results, 9);
                leaveAndReturn(screen);
                checkQuran(screen, search);
                screen.recreate(); // Rotation, theme or language.
                waitForWork();
                checkQuran(screen, search);
            }
            screen.onActivity(
                    activity -> activity.<TextView>findViewById(R.id.search).setText("a"));
            waitForWork();
            assertPlace(screen, R.id.results, 0, 0); // Another search starts at its first answer.
        }
    }

    private void checkQuran(ActivityScenario<QuranActivity> screen, String search) {
        screen.onActivity(activity ->
                assertEquals(
                        search, activity.<TextView>findViewById(R.id.search).getText().toString()));
        assertPlace(screen, R.id.results, 9, -5);
    }

    @Test
    public void theKhatmasSectionKeepsItsFiltersAndItsPlace() throws Exception {
        logInWithKhatmas(30);
        try (ActivityScenario<KhatmasActivity> screen = open(KhatmasActivity.class)) {
            screen.onActivity(activity -> {
                activity.<MaterialButton>findViewById(R.id.filter).setChecked(true);
                activity.<TextView>findViewById(R.id.search).setText("Test 1");
                activity.<Spinner>findViewById(R.id.status).setSelection(1);
                activity.<Spinner>findViewById(R.id.sort).setSelection(1);
                activity.findViewById(R.id.direction).performClick();
            });
            waitForWork();
            scroll(screen, R.id.khatmas, 2);
            leaveAndReturn(screen);
            checkKhatmas(screen);
            app.settings().setTheme(Settings.Theme.LIGHT);
            app.applyTheme();
            screen.recreate();
            waitForWork();
            checkKhatmas(screen);
        }
    }

    private void checkKhatmas(ActivityScenario<KhatmasActivity> screen) {
        screen.onActivity(activity -> {
            assertEquals(
                    "Test 1", activity.<TextView>findViewById(R.id.search).getText().toString());
            assertEquals(View.VISIBLE, activity.findViewById(R.id.filters).getVisibility());
            assertEquals(1, activity.<Spinner>findViewById(R.id.status).getSelectedItemPosition());
            assertEquals(1, activity.<Spinner>findViewById(R.id.sort).getSelectedItemPosition());
            assertEquals(
                    activity.getString(R.string.sort_ascending),
                    activity.<TextView>findViewById(R.id.direction).getText().toString());
            // Test 1 and Test 10 to 19.
            assertEquals(11, activity.<ListView>findViewById(R.id.khatmas).getCount());
        });
        assertPlace(screen, R.id.khatmas, 2, -5);
    }

    /** FR-041: the text beside the list never takes back what was read on another screen. */
    @Test
    public void theTextBesideTheListFollowsTheReader() throws Exception {
        RuntimeEnvironment.setQualifiers("en-w1280dp-h800dp-land-mdpi");
        app.settings().setReadingVerse(0, 10);
        try (ActivityScenario<QuranActivity> screen = open(QuranActivity.class)) {
            screen.moveToState(Lifecycle.State.CREATED);
            app.settings().setReadingVerse(0, 3000);
            screen.moveToState(Lifecycle.State.RESUMED);
            waitForWork();
            screen.moveToState(Lifecycle.State.CREATED);
            assertEquals(3000, app.settings().readingVerse(0));
        }
    }

    /** AC-002-2: the sections that stayed open are closed when the person logs out. */
    @Test
    public void loggingOutClosesEverySection() throws Exception {
        logInWithKhatmas(1);
        try (ActivityScenario<ProfileActivity> screen = open(ProfileActivity.class)) {
            screen.onActivity(activity -> activity.findViewById(R.id.logout).performClick());
            waitForWork();
            screen.onActivity(activity -> {
                Intent home = shadowOf(activity).getNextStartedActivity();
                assertEquals(HomeActivity.class.getName(), home.getComponent().getClassName());
                int closesAll = Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK;
                assertEquals(closesAll, home.getFlags() & closesAll);
                assertTrue(activity.isFinishing());
            });
            assertNull(app.accounts().current());
        }
    }

    /** AC-002-2, AC-006-1: even a section that is still open shows nothing of the last account. */
    @Test
    public void anOpenSectionForgetsTheLastAccount() throws Exception {
        logInWithKhatmas(3);
        try (ActivityScenario<KhatmasActivity> screen = open(KhatmasActivity.class)) {
            screen.onActivity(activity ->
                    assertEquals(View.VISIBLE, activity.findViewById(R.id.hero).getVisibility()));
            assertEquals(2, rows(screen));
            screen.moveToState(Lifecycle.State.CREATED);
            app.accounts().logOut();
            screen.moveToState(Lifecycle.State.RESUMED);
            waitForWork();
            screen.onActivity(activity -> {
                assertEquals(View.GONE, activity.findViewById(R.id.hero).getVisibility());
                assertEquals(View.GONE, activity.findViewById(R.id.khatmas).getVisibility());
                activity.<TextView>findViewById(R.id.search).setText("Test");
            });
            waitForWork();
            assertEquals(0, rows(screen));
        }
    }

    /** FR-056: nothing moves when the prayer starts. The other screens have their motion. */
    @Test
    public void onlyTarawihModeAppearsWithoutMotion() {
        assertEquals(R.anim.screen_open_enter, openingMotion(R.style.Theme_Anis));
        assertEquals(R.anim.screen_open_enter, openingMotion(R.style.Theme_Anis_Sky));
        assertEquals(0, openingMotion(R.style.Theme_Anis_Prayer));
    }

    private int openingMotion(int theme) {
        int[] window = {android.R.attr.windowAnimationStyle};
        int[] opening = {android.R.attr.activityOpenEnterAnimation};
        ContextThemeWrapper context = new ContextThemeWrapper(app, theme);
        TypedArray style = context.obtainStyledAttributes(window);
        TypedArray motion = context.obtainStyledAttributes(style.getResourceId(0, 0), opening);
        int result = motion.getResourceId(0, 0);
        motion.recycle();
        style.recycle();
        return result;
    }

    private static void checkOpened(Activity from, Class<? extends Activity> screen) {
        ShadowActivity.IntentForResult opened = shadowOf(from).getNextStartedActivityForResult();
        assertNotNull(opened);
        assertEquals(screen.getName(), opened.intent.getComponent().getClassName());
        assertEquals(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT, opened.intent.getFlags());
        assertEquals(R.anim.section_enter, opened.options.getInt("android:activity.animEnterRes"));
        assertFalse(from.isFinishing());
    }

    private void logInWithKhatmas(int count) throws Exception {
        long user =
                app.accounts()
                        .signUp("Sara", "sara@example.org", "correct horse".toCharArray(), "16");
        LocalDate first = LocalDate.of(2027, 2, 8);
        for (int i = 1; i <= count; i++) {
            app.khatmas()
                    .create(
                            user,
                            new KhatmaDraft(
                                    "Test " + i, KhatmaKind.TARAWIH, 0, first, 29, 8, 0, 6214, ""));
        }
    }

    private <T extends Activity> ActivityScenario<T> open(Class<T> section) throws Exception {
        ActivityScenario<T> screen = ActivityScenario.launch(new Intent(app, section));
        waitForWork();
        return screen;
    }

    private void leaveAndReturn(ActivityScenario<?> screen) throws Exception {
        screen.moveToState(Lifecycle.State.CREATED);
        screen.moveToState(Lifecycle.State.RESUMED);
        waitForWork();
    }

    private static int rows(ActivityScenario<KhatmasActivity> screen) {
        int[] rows = new int[1];
        screen.onActivity(
                activity -> rows[0] = activity.<ListView>findViewById(R.id.khatmas).getCount());
        return rows[0];
    }

    /** Five pixels of the row are already above the edge. */
    private static void scroll(ActivityScenario<?> screen, int list, int row) {
        screen.onActivity(
                activity -> activity.<ListView>findViewById(list).setSelectionFromTop(row, -5));
        shadowOf(Looper.getMainLooper()).idle();
        assertPlace(screen, list, row, -5);
    }

    private static void assertPlace(ActivityScenario<?> screen, int list, int row, int top) {
        screen.onActivity(activity -> {
            ListView view = activity.findViewById(list);
            assertEquals(row, view.getFirstVisiblePosition());
            assertEquals(top, view.getChildAt(0).getTop());
        });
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
