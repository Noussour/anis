package io.github.noussour.anis.ui;

import android.app.Activity;
import android.content.Intent;
import android.view.View;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ActivityScenario.ActivityAction;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.ui.account.LoginActivity;
import io.github.noussour.anis.ui.account.ProfileActivity;
import io.github.noussour.anis.ui.group.GroupsActivity;
import io.github.noussour.anis.ui.home.HomeActivity;
import io.github.noussour.anis.ui.khatma.KhatmaActivity;
import io.github.noussour.anis.ui.khatma.KhatmaFormActivity;
import io.github.noussour.anis.ui.khatma.KhatmasActivity;
import io.github.noussour.anis.ui.prayer.AdhanActivity;
import io.github.noussour.anis.ui.prayer.CityActivity;
import io.github.noussour.anis.ui.prayer.PrayersActivity;
import io.github.noussour.anis.ui.prayer.QiblaActivity;
import io.github.noussour.anis.ui.quran.QuranActivity;
import io.github.noussour.anis.ui.quran.ReaderActivity;
import io.github.noussour.anis.ui.settings.SettingsActivity;
import io.github.noussour.anis.ui.tarawih.KnownSurahsActivity;
import io.github.noussour.anis.ui.tarawih.PrepareActivity;
import io.github.noussour.anis.ui.tarawih.SummaryActivity;
import io.github.noussour.anis.ui.tarawih.TarawihActivity;
import io.github.noussour.anis.ui.welcome.WelcomeActivity;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Draws the main screens in windows that are not a phone held upright. */
@RunWith(AndroidJUnit4.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 37)
public class WindowScreenshotTest extends ScreenDrawing {
    @Test
    public void phoneOnItsSide() throws Exception {
        drawAll("phone_side", "-w891dp-h411dp-land-mdpi");
    }

    @Test
    public void unfoldedPhone() throws Exception {
        drawAll("unfolded", "-w802dp-h803dp-port-mdpi");
    }

    @Test
    public void tabletUpright() throws Exception {
        drawAll("tablet_upright", "-w800dp-h1280dp-port-mdpi");
    }

    @Test
    public void tabletOnItsSide() throws Exception {
        drawAll("tablet_side", "-w1280dp-h800dp-land-mdpi");
    }

    /** A daily khatma has no rak'at to show in the first part. */
    @Test
    public void dailyKhatmaOnATablet() throws Exception {
        long khatma = demoDailyKhatma();
        String size = "-w1280dp-h800dp-land-mdpi";
        Intent plan = new Intent(app, KhatmaActivity.class).putExtra("khatmaId", khatma);
        drawIn("tablet_side", size, "daily_khatma", plan);
        startPrayer(khatma, 9, 0);
        Intent summary = new Intent(app, SummaryActivity.class).putExtra("userId", me());
        drawIn("tablet_side", size, "daily_summary", summary);
    }

    @Test
    public void listsOnATablet() throws Exception {
        demoGroup();
        String size = "-w1280dp-h800dp-land-mdpi";
        drawIn("tablet_side", size, "groups_filled", new Intent(app, GroupsActivity.class));
        drawIn("tablet_side", size, "khatmas_empty", new Intent(app, KhatmasActivity.class));
    }

    /** The khatma beside the list has views with the same ids as the list. */
    @Test
    public void turningATabletKeepsTheList() throws Exception {
        demoKhatma();
        RuntimeEnvironment.setQualifiers("en-w1280dp-h800dp-land-mdpi");
        try (ActivityScenario<Activity> scenario =
                ActivityScenario.launch(new Intent(app, KhatmasActivity.class))) {
            waitForWork();
            RuntimeEnvironment.setQualifiers("en-w800dp-h1280dp-port-mdpi");
            scenario.recreate();
            waitForWork();
        }
    }

    private void drawAll(String window, String qualifiers) throws Exception {
        drawIn(window, qualifiers, "welcome", new Intent(app, WelcomeActivity.class));
        long khatma = demoKhatma();
        app.settings().setReadingVerse(me(), 300);
        Intent[] screens = {
            new Intent(app, HomeActivity.class),
            new Intent(app, KhatmasActivity.class),
            new Intent(app, KhatmaActivity.class).putExtra("khatmaId", khatma),
            new Intent(app, QuranActivity.class),
            new Intent(app, ReaderActivity.class),
            new Intent(app, PrayersActivity.class),
            new Intent(app, QiblaActivity.class),
            new Intent(app, AdhanActivity.class),
            new Intent(app, CityActivity.class),
            new Intent(app, ProfileActivity.class),
            new Intent(app, SettingsActivity.class),
            new Intent(app, KhatmaFormActivity.class),
            new Intent(app, LoginActivity.class),
            new Intent(app, GroupsActivity.class),
            new Intent(app, KnownSurahsActivity.class),
            new Intent(app, PrepareActivity.class).putExtra("khatmaId", khatma),
        };
        for (Intent screen : screens) {
            String name = screen.getComponent().getShortClassName();
            name = name.substring(name.lastIndexOf('.') + 1).replace("Activity", "").toLowerCase();
            drawIn(window, qualifiers, name, screen);
        }
        startPrayer(khatma, 15, 1);
        Intent prayer = new Intent(app, TarawihActivity.class).putExtra("userId", me());
        drawIn(window, qualifiers, "tarawih", prayer);
        startPrayer(khatma, 40, 6);
        Intent summary = new Intent(app, SummaryActivity.class).putExtra("userId", me());
        drawIn(window, qualifiers, "summary", summary);
    }

    private void drawIn(String window, String qualifiers, String name, Intent screen)
            throws Exception {
        String file = window + "_" + name;
        ActivityAction<Activity> bars = activity -> showBars(activity, window);
        draw(file + "_ar", screen, bars, "ar-rDZ" + qualifiers, Settings.Theme.DARK);
        draw(file + "_en", screen, bars, "en" + qualifiers, Settings.Theme.LIGHT);
    }

    /** The bars of a phone held upright. */
    static void showPhoneBars(Activity activity) {
        showBars(activity, "phone");
    }

    /** Robolectric has no bars and no camera, so a covered button would not be seen. */
    private static void showBars(Activity activity, String window) {
        boolean phone = window.equals("phone_side");
        WindowInsetsCompat insets =
                new WindowInsetsCompat.Builder()
                        .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, 24, 0, 0))
                        .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, 24))
                        .setInsets(
                                WindowInsetsCompat.Type.displayCutout(),
                                Insets.of(phone ? 40 : 0, 0, 0, 0))
                        .build();
        View content = activity.findViewById(android.R.id.content);
        ViewCompat.dispatchApplyWindowInsets(content, insets);
    }
}
