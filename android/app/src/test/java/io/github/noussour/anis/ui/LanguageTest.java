package io.github.noussour.anis.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Intent;
import android.view.View;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.ui.home.HomeActivity;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** QR-004: words and direction always belong to the same language. */
@RunWith(AndroidJUnit4.class)
public class LanguageTest {
    private final App app = ApplicationProvider.getApplicationContext();

    @Test
    public void aFrenchPhoneShowsArabicFromRightToLeft() {
        RuntimeEnvironment.setQualifiers("fr-rDZ");
        check("ar", View.LAYOUT_DIRECTION_RTL, View.TEXT_DIRECTION_RTL);
    }

    @Test
    public void anEnglishPhoneShowsEnglish() {
        RuntimeEnvironment.setQualifiers("en-rUS");
        check("en", View.LAYOUT_DIRECTION_LTR, View.TEXT_DIRECTION_LTR);
    }

    /** Before Android 13 the system does not know the choice made in the app. */
    @Test
    @Config(sdk = 28)
    public void anEnglishPhoneShowsArabicWhenItWasChosen() {
        RuntimeEnvironment.setQualifiers("en-rUS");
        app.settings().setLanguage(Language.ARABIC);
        check("ar", View.LAYOUT_DIRECTION_RTL, View.TEXT_DIRECTION_RTL);
        assertEquals(
                "ar",
                Language.apply(app)
                        .getResources()
                        .getConfiguration()
                        .getLocales()
                        .get(0)
                        .getLanguage());
    }

    private void check(String language, int layout, int text) {
        try (ActivityScenario<HomeActivity> screen =
                ActivityScenario.launch(new Intent(app, HomeActivity.class))) {
            screen.onActivity(activity -> {
                assertEquals(language, new Words(activity).locale().getLanguage());
                // Filled at once. The rest of the screen waits for the database.
                TextView prayer = activity.findViewById(R.id.next_prayer).findViewById(R.id.name);
                assertEquals(layout, prayer.getLayoutDirection());
                assertEquals(text, prayer.getTextDirection());
                assertTrue(prayer.getText().length() > 0);
            });
        }
    }
}
