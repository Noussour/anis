package io.github.noussour.anis.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.window.layout.FoldingFeature;
import androidx.window.layout.WindowLayoutInfo;
import androidx.window.testing.layout.DisplayFeatureTesting;
import androidx.window.testing.layout.WindowLayoutInfoPublisherRule;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.navigation.NavigationBarView;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.ui.home.HomeActivity;
import io.github.noussour.anis.ui.khatma.KhatmaActivity;
import io.github.noussour.anis.ui.khatma.KhatmasActivity;
import io.github.noussour.anis.ui.prayer.PrayersActivity;
import io.github.noussour.anis.ui.prayer.QiblaActivity;
import io.github.noussour.anis.ui.quran.QuranActivity;
import io.github.noussour.anis.ui.quran.ReaderActivity;
import io.github.noussour.anis.ui.tarawih.PrepareActivity;
import io.github.noussour.anis.ui.tarawih.SummaryActivity;
import io.github.noussour.anis.ui.tarawih.TarawihActivity;
import io.github.noussour.anis.ui.welcome.WelcomeActivity;
import java.util.List;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** On a half folded phone, nothing to read or to touch is on the hinge. */
@RunWith(AndroidJUnit4.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 37)
public class FoldTest extends ScreenDrawing {
    /** Thicker than a real one, so that a line which only touches the middle is also found. */
    private static final int THICKNESS = 16;

    private static final String BOOK = "-w802dp-h803dp-port-mdpi";
    private static final String TABLETOP = "-w411dp-h891dp-port-mdpi";

    @Rule public final WindowLayoutInfoPublisherRule windows = new WindowLayoutInfoPublisherRule();

    @Test
    public void nothingIsOnTheHingeOfABook() throws Exception {
        long khatma = demoKhatma();
        for (Class<?> screen : new Class<?>[] {KhatmasActivity.class, QuranActivity.class}) {
            check("book", BOOK, upright(), new Intent(app, screen));
        }
        checkPairs("book", BOOK, upright(), khatma);
        check("book", BOOK, upright(), new Intent(app, ReaderActivity.class));
    }

    @Test
    public void nothingIsOnTheHingeOfATabletop() throws Exception {
        checkPairs("tabletop", TABLETOP, lying(), demoKhatma());
    }

    /** The hinge is flat again: the screens are as before. */
    @Test
    public void openingThePhoneFlatBringsTheScreenBack() throws Exception {
        demoKhatma();
        RuntimeEnvironment.setQualifiers("en" + BOOK);
        try (ActivityScenario<Activity> scenario = open(new Intent(app, HomeActivity.class))) {
            scenario.onActivity(activity -> assertFalse(panes(activity).isBeside()));
            fold(upright());
            scenario.onActivity(activity -> assertTrue(panes(activity).isBeside()));
            fold(null);
            scenario.onActivity(activity -> {
                assertFalse(panes(activity).isBeside());
                assertEquals(
                        panes(activity).getWidth(),
                        activity.<View>findViewById(R.id.first_pane).getWidth());
            });
        }
    }

    /** Folding the phone during the prayer must not lose the place in the text. */
    @Test
    public void foldingKeepsThePlaceInThePrayer() throws Exception {
        startPrayer(demoKhatma(), 15, 1);
        RuntimeEnvironment.setQualifiers("ar-rDZ" + TABLETOP);
        Intent prayer = new Intent(app, TarawihActivity.class).putExtra("userId", me());
        try (ActivityScenario<Activity> scenario = open(prayer)) {
            for (FoldingFeature fold : new FoldingFeature[] {lying(), null}) {
                fold(fold);
                scenario.onActivity(activity -> {
                    View text = activity.findViewById(R.id.text);
                    assertTrue("the page is drawn", text.getHeight() > 0);
                    assertEquals(15, app.drafts().read(me()).row());
                });
            }
        }
    }

    /** The screens with two parts, and the prayer. */
    private void checkPairs(String name, String window, FoldingFeature fold, long khatma)
            throws Exception {
        for (Class<?> screen :
                new Class<?>[] {
                    WelcomeActivity.class,
                    HomeActivity.class,
                    PrayersActivity.class,
                    QiblaActivity.class,
                    KhatmaActivity.class,
                    PrepareActivity.class
                }) {
            check(name, window, fold, new Intent(app, screen).putExtra("khatmaId", khatma));
        }
        startPrayer(khatma, 15, 1);
        check(name, window, fold, new Intent(app, TarawihActivity.class).putExtra("userId", me()));
        startPrayer(khatma, 40, 6);
        check(name, window, fold, new Intent(app, SummaryActivity.class).putExtra("userId", me()));
    }

    private void check(String name, String window, FoldingFeature fold, Intent screen)
            throws Exception {
        String shown = screen.getComponent().getShortClassName();
        shown = shown.substring(shown.lastIndexOf('.') + 1).replace("Activity", "").toLowerCase();
        for (String language : new String[] {"ar-rDZ", "en"}) {
            Rect line = fold.getBounds();
            draw(
                    name + "_" + shown + "_" + language.substring(0, 2),
                    screen,
                    activity -> publish(fold),
                    language + window,
                    language.equals("en") ? Settings.Theme.LIGHT : Settings.Theme.DARK,
                    activity -> assertClear(activity.findViewById(android.R.id.content), line));
        }
    }

    private static void assertClear(View view, Rect fold) {
        // A title bar and the sections go from side to side, as the system bars do.
        if (view.getVisibility() != View.VISIBLE
                || view instanceof MaterialToolbar
                || view instanceof NavigationBarView) {
            return;
        }
        if (view instanceof ViewGroup group && !view.isClickable()) {
            for (int i = 0; i < group.getChildCount(); i++) {
                assertClear(group.getChildAt(i), fold);
            }
            return;
        }
        Rect place = new Rect();
        if (view.getGlobalVisibleRect(place)) {
            assertFalse(view + " at " + place, Rect.intersects(place, fold));
        }
    }

    private ActivityScenario<Activity> open(Intent screen) throws Exception {
        ActivityScenario<Activity> scenario = ActivityScenario.launch(screen);
        waitForWork();
        return scenario;
    }

    private void fold(FoldingFeature fold) throws Exception {
        publish(fold);
        waitForWork();
    }

    /** Only the screens that are already open hear it. */
    private void publish(FoldingFeature fold) {
        windows.overrideWindowLayoutInfo(
                new WindowLayoutInfo(fold == null ? List.of() : List.of(fold)));
    }

    private static TwoPanes panes(Activity activity) {
        TwoPanes panes = activity.findViewById(R.id.panes);
        assertNotNull(panes);
        return panes;
    }

    private static FoldingFeature upright() {
        return feature(new Rect(0, 0, 802, 803), 401, FoldingFeature.Orientation.VERTICAL);
    }

    private static FoldingFeature lying() {
        return feature(new Rect(0, 0, 411, 891), 445, FoldingFeature.Orientation.HORIZONTAL);
    }

    private static FoldingFeature feature(
            Rect window, int center, FoldingFeature.Orientation orientation) {
        return DisplayFeatureTesting.createFoldingFeature(
                window, center, THICKNESS, FoldingFeature.State.HALF_OPENED, orientation);
    }
}
