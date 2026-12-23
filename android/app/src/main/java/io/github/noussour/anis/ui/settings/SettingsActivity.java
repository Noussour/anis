package io.github.noussour.anis.ui.settings;

import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.data.Verse;
import io.github.noussour.anis.databinding.ActivitySettingsBinding;
import io.github.noussour.anis.ui.Fields;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.quran.QuranFont;

/** Choices of this phone, the same for every account. Each one applies at once. */
public class SettingsActivity extends Screen {
    private static final String ARABIC = "ar-DZ";
    private static final String ENGLISH = "en";

    private ActivitySettingsBinding views;

    private record Example(Verse verse, Typeface font) {}

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivitySettingsBinding.inflate(getLayoutInflater());
        show(views.getRoot(), views.toolbar);

        views.theme.check(
                switch (app.settings().theme()) {
                    case DARK -> R.id.theme_dark;
                    case LIGHT -> R.id.theme_light;
                    case SYSTEM -> R.id.theme_system;
                });
        views.theme.setOnCheckedChangeListener((group, id) -> chooseTheme(id));

        views.language.check(language());
        views.language.setOnCheckedChangeListener((group, id) -> chooseLanguage(id));

        Fields.slide(
                views.size,
                Settings.READING_SIZE_MIN,
                Settings.READING_SIZE_MAX,
                app.settings().readingSize(),
                size -> {
                    app.settings().setReadingSize(size);
                    views.example.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
                });
        views.example.setTextSize(TypedValue.COMPLEX_UNIT_SP, app.settings().readingSize());
        load(() -> new Example(app.quran().verse(1), QuranFont.get(this)), this::show);
    }

    private void show(Example example) {
        views.example.setTypeface(example.font());
        views.example.setText(example.verse().text());
    }

    private void chooseTheme(int id) {
        Settings.Theme theme = Settings.Theme.DARK;
        if (id == R.id.theme_light) {
            theme = Settings.Theme.LIGHT;
        } else if (id == R.id.theme_system) {
            theme = Settings.Theme.SYSTEM;
        }
        app.settings().setTheme(theme);
        app.applyTheme();
    }

    private static int language() {
        LocaleListCompat chosen = AppCompatDelegate.getApplicationLocales();
        if (chosen.isEmpty()) {
            return R.id.language_system;
        }
        return chosen.get(0).getLanguage().equals(ENGLISH)
                ? R.id.language_english
                : R.id.language_arabic;
    }

    /** AndroidX keeps the choice and recreates the screens. */
    private void chooseLanguage(int id) {
        LocaleListCompat locales = LocaleListCompat.getEmptyLocaleList();
        if (id == R.id.language_arabic) {
            locales = LocaleListCompat.forLanguageTags(ARABIC);
        } else if (id == R.id.language_english) {
            locales = LocaleListCompat.forLanguageTags(ENGLISH);
        }
        AppCompatDelegate.setApplicationLocales(locales);
    }
}
