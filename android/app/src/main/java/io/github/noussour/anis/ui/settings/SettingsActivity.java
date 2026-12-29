package io.github.noussour.anis.ui.settings;

import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import com.google.android.material.slider.Slider;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.data.Verse;
import io.github.noussour.anis.databinding.ActivitySettingsBinding;
import io.github.noussour.anis.ui.Fields;
import io.github.noussour.anis.ui.Language;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.prayer.NextPrayer;
import io.github.noussour.anis.ui.quran.QuranFont;
import io.github.noussour.anis.ui.welcome.WelcomeActivity;
import java.time.LocalTime;

/** Choices of this phone, the same for every account. Each one applies at once. */
public class SettingsActivity extends Screen {
    private static final LocalTime EXAMPLE = LocalTime.of(18, 30);

    private ActivitySettingsBinding views;
    private boolean isSliding;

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

        setUpHours();
        setUpTextSize();

        Fields.slide(
                views.size,
                Settings.READING_SIZE_MIN,
                Settings.READING_SIZE_MAX,
                app.settings().readingSize(),
                size -> {
                    app.settings().setReadingSize(size);
                    showReadingSize(size);
                });
        showReadingSize(app.settings().readingSize());
        views.tour.setOnClickListener(view -> WelcomeActivity.showAgain(this));
        load(() -> new Example(app.quran().verse(1), QuranFont.get(this)), this::show);
    }

    private void showReadingSize(int size) {
        views.example.setTextSize(TypedValue.COMPLEX_UNIT_PX, QuranFont.pixels(this, size));
    }

    /**
     * The example follows the finger. The screens change when the finger leaves, because a line
     * that grows would push the slider away.
     */
    private void setUpTextSize() {
        int step = Settings.TEXT_SIZE_STEP;
        int current = app.settings().textSize();
        float pixels = views.textExample.getTextSize();
        views.textSize.setLabelFormatter(value -> new Words(this).percent((int) value * step));
        Fields.slide(
                views.textSize,
                Settings.TEXT_SIZE_MIN / step,
                Settings.TEXT_SIZE_MAX / step,
                current / step,
                value -> {
                    app.settings().setTextSize(value * step);
                    views.textExample.setTextSize(
                            TypedValue.COMPLEX_UNIT_PX, pixels * value * step / current);
                    if (!isSliding) { // By a keyboard or a screen reader.
                        applyTextSize(current);
                    }
                });
        views.textSize.addOnSliderTouchListener(
                new Slider.OnSliderTouchListener() {
                    @Override
                    public void onStartTrackingTouch(@NonNull Slider slider) {
                        isSliding = true;
                    }

                    @Override
                    public void onStopTrackingTouch(@NonNull Slider slider) {
                        isSliding = false;
                        applyTextSize(current);
                    }
                });
    }

    /** The screens below do the same when the person comes back to them. */
    private void applyTextSize(int current) {
        if (app.settings().textSize() != current) {
            views.textSize.post(this::recreate);
        }
    }

    private void show(Example example) {
        views.example.setTypeface(example.font());
        views.example.setVerse(example.verse().drawable());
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

    /** Each choice shows the same evening hour, so nobody has to know the words "24 hours". */
    private void setUpHours() {
        Words words = new Words(this);
        views.hours24.setText(example(words, R.string.hours_24, Settings.Hours.TWENTY_FOUR));
        views.hours12.setText(example(words, R.string.hours_12, Settings.Hours.TWELVE));
        views.hoursSystem.setText(example(words, R.string.theme_system, Settings.Hours.SYSTEM));
        views.hours.check(
                switch (app.settings().hours()) {
                    case TWENTY_FOUR -> R.id.hours_24;
                    case TWELVE -> R.id.hours_12;
                    case SYSTEM -> R.id.hours_system;
                });
        views.hours.setOnCheckedChangeListener((group, id) -> chooseHours(id));
    }

    private String example(Words words, @StringRes int name, Settings.Hours hours) {
        return getString(R.string.two_facts, getString(name), words.time(EXAMPLE, hours));
    }

    private void chooseHours(int id) {
        Settings.Hours hours = Settings.Hours.SYSTEM;
        if (id == R.id.hours_24) {
            hours = Settings.Hours.TWENTY_FOUR;
        } else if (id == R.id.hours_12) {
            hours = Settings.Hours.TWELVE;
        }
        app.settings().setHours(hours);
        NextPrayer.refresh(app); // It shows an hour. The screens read it again when they open.
    }

    private static int language() {
        LocaleListCompat chosen = AppCompatDelegate.getApplicationLocales();
        if (chosen.isEmpty()) {
            return R.id.language_system;
        }
        return switch (chosen.get(0).getLanguage()) {
            case Language.ENGLISH -> R.id.language_english;
            case Language.FRENCH -> R.id.language_french;
            default -> R.id.language_arabic;
        };
    }

    /** AndroidX keeps the choice and recreates the screens. */
    private void chooseLanguage(int id) {
        String tag = "";
        if (id == R.id.language_arabic) {
            tag = Language.ARABIC;
        } else if (id == R.id.language_english) {
            tag = Language.ENGLISH;
        } else if (id == R.id.language_french) {
            tag = Language.FRENCH;
        }
        app.settings().setLanguage(tag); // The reminder reads it when no screen is open.
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag));
    }
}
