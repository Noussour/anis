package io.github.noussour.anis.ui;

import static org.junit.Assert.assertEquals;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.text.Layout;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import androidx.appcompat.widget.Toolbar;
import androidx.test.core.app.ActivityScenario.ActivityAction;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.data.Surah;
import io.github.noussour.anis.domain.Night;
import io.github.noussour.anis.domain.Prayer;
import io.github.noussour.anis.domain.PrayerDraft;
import io.github.noussour.anis.ui.account.ChangePasswordActivity;
import io.github.noussour.anis.ui.account.ProfileActivity;
import io.github.noussour.anis.ui.group.GroupActivity;
import io.github.noussour.anis.ui.group.GroupsActivity;
import io.github.noussour.anis.ui.home.HomeActivity;
import io.github.noussour.anis.ui.khatma.KhatmaActivity;
import io.github.noussour.anis.ui.khatma.KhatmaFormActivity;
import io.github.noussour.anis.ui.khatma.KhatmasActivity;
import io.github.noussour.anis.ui.khatma.NightActivity;
import io.github.noussour.anis.ui.prayer.AdhanActivity;
import io.github.noussour.anis.ui.prayer.CityActivity;
import io.github.noussour.anis.ui.prayer.FakeCompass;
import io.github.noussour.anis.ui.prayer.PrayersActivity;
import io.github.noussour.anis.ui.prayer.QiblaActivity;
import io.github.noussour.anis.ui.prayer.RemindersActivity;
import io.github.noussour.anis.ui.quran.QuranActivity;
import io.github.noussour.anis.ui.quran.QuranTextView;
import io.github.noussour.anis.ui.quran.ReaderActivity;
import io.github.noussour.anis.ui.settings.SettingsActivity;
import io.github.noussour.anis.ui.tarawih.KnownSurahsActivity;
import io.github.noussour.anis.ui.tarawih.PrepareActivity;
import io.github.noussour.anis.ui.tarawih.SummaryActivity;
import io.github.noussour.anis.ui.welcome.WelcomeActivity;
import java.util.ArrayList;
import java.util.List;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDialog;

/** QR-004: with text at 200%, no word is cut in two and none ends with dots. */
@RunWith(AndroidJUnit4.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 37)
public class LargeTextTest extends ScreenDrawing {
    private static final String PHONE = "-w411dp-h891dp-420dpi";

    @Before
    public void enlarge() {
        textSize = 2;
    }

    @Test
    public void sections() throws Exception {
        demoKhatma();
        draw("home", new Intent(app, HomeActivity.class));
        draw("khatmas", new Intent(app, KhatmasActivity.class));
        draw("quran", new Intent(app, QuranActivity.class));
        draw("prayers", new Intent(app, PrayersActivity.class));
        draw(
                "prayer_sheet",
                new Intent(app, PrayersActivity.class),
                screen -> ScreenshotTest.touchRow(screen, Prayer.FAJR));
        draw("profile", new Intent(app, ProfileActivity.class));
    }

    @Test
    public void welcome() throws Exception {
        Intent welcome = new Intent(app, WelcomeActivity.class);
        for (int page = 1; page <= 5; page++) {
            int taps = page - 1;
            draw(
                    "welcome_" + page,
                    welcome,
                    screen -> {
                        for (int i = 0; i < taps; i++) {
                            screen.findViewById(R.id.start).performClick();
                        }
                    });
        }
    }

    @Test
    public void adhanAndCity() throws Exception {
        draw("adhan", new Intent(app, AdhanActivity.class));
        draw("reminders", new Intent(app, RemindersActivity.class));
        draw("city", new Intent(app, CityActivity.class));
    }

    @Test
    public void khatma() throws Exception {
        long khatma = demoKhatma();
        draw("khatma", new Intent(app, KhatmaActivity.class).putExtra("khatmaId", khatma));
        draw("khatma_form", new Intent(app, KhatmaFormActivity.class));
    }

    @Test
    public void night() throws Exception {
        long khatma = demoKhatma();
        draw(
                "night",
                new Intent(app, NightActivity.class)
                        .putExtra("khatmaId", khatma)
                        .putExtra("night", 4));
    }

    @Test
    public void groups() throws Exception {
        long group = demoGroup();
        draw("groups", new Intent(app, GroupsActivity.class));
        draw("group", new Intent(app, GroupActivity.class).putExtra("groupId", group));
    }

    @Test
    public void whatThePersonChooses() throws Exception {
        demoAccount();
        draw("known_surahs", new Intent(app, KnownSurahsActivity.class));
        draw("settings", new Intent(app, SettingsActivity.class));
        draw("password", new Intent(app, ChangePasswordActivity.class));
        draw("qibla", new Intent(app, QiblaActivity.class));
    }

    @Test
    public void qiblaWithACompass() throws Exception {
        FakeCompass compass = new FakeCompass(app);
        Intent qibla = new Intent(app, QiblaActivity.class);
        draw("qibla_rough", qibla, screen -> compass.read(30));
        draw("qibla_poor", qibla, screen -> compass.read(60, 103));
    }

    @Test
    public void prepare() throws Exception {
        draw("prepare", new Intent(app, PrepareActivity.class).putExtra("khatmaId", -1L));
    }

    @Test
    public void summaryOfAnEverydayPrayer() throws Exception {
        List<Surah> surahs = app.quran().index().surahs();
        Night night = Night.chosen(List.of(surahs.get(112).part(), surahs.get(113).part()), 6214);
        app.drafts()
                .save(new PrayerDraft(0, 0, 0, night, 0, 0, app.instant(), app.instant(), null));
        draw("summary", new Intent(app, SummaryActivity.class).putExtra("userId", 0L));
    }

    @Test
    public void readerWithAVerseTouched() throws Exception {
        app.settings().setReadingVerse(0, 9);
        draw(
                "reader",
                new Intent(app, ReaderActivity.class),
                screen -> {
                    ListView list = screen.findViewById(R.id.verses);
                    int row = list.getFirstVisiblePosition() + 1;
                    list.performItemClick(list.getChildAt(1), row, 0);
                });
    }

    private void draw(String name, Intent screen) throws Exception {
        draw(name, screen, activity -> {});
    }

    private void draw(String name, Intent screen, ActivityAction<Activity> action)
            throws Exception {
        ActivityAction<Activity> check = LargeTextTest::seesWholeWords;
        String file = "large_" + name;
        draw(file + "_ar", screen, action, "ar-rDZ" + PHONE, Settings.Theme.DARK, check);
        draw(file + "_en", screen, action, "en" + PHONE, Settings.Theme.LIGHT, check);
        draw(file + "_fr", screen, action, "fr" + PHONE, Settings.Theme.LIGHT, check);
    }

    private static void seesWholeWords(Activity activity) {
        List<String> cut = new ArrayList<>();
        findCutWords(activity.findViewById(android.R.id.content), cut);
        Dialog dialog = ShadowDialog.getLatestDialog();
        if (dialog != null && dialog.isShowing()) {
            findCutWords(dialog.getWindow().getDecorView(), cut);
        }
        assertEquals(List.of(), cut);
    }

    private static void findCutWords(View view, List<String> cut) {
        // A field scrolls under the finger, and the Quran text has a size of its own (FR-042).
        // The bar at the top says again what the person tapped.
        if (view.getVisibility() != View.VISIBLE
                || view instanceof EditText
                || view instanceof QuranTextView
                || view instanceof Toolbar) {
            return;
        }
        if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                findCutWords(group.getChildAt(i), cut);
            }
        } else if (view instanceof TextView text && text.getLayout() != null) {
            Layout lines = text.getLayout();
            CharSequence words = lines.getText();
            for (int line = 0; line < lines.getLineCount(); line++) {
                int end = lines.getLineEnd(line);
                boolean isWhole =
                        end == words.length()
                                || !Character.isLetterOrDigit(words.charAt(end - 1))
                                || !Character.isLetterOrDigit(words.charAt(end));
                if (!isWhole || lines.getEllipsisCount(line) > 0) {
                    cut.add(words.toString());
                }
            }
        }
    }
}
