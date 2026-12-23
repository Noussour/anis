package io.github.noussour.anis.ui;

import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;
import io.github.noussour.anis.App;
import java.util.Locale;

/**
 * The language of the interface: the one chosen in the settings, or the one of the phone when Anis
 * speaks it, or Arabic. Without this, a French phone would show Arabic words laid out from left to
 * right.
 */
public final class Language {
    public static final String ARABIC = "ar-DZ";
    public static final String ENGLISH = "en";

    private Language() {}

    /** The same context, in the language of the interface. */
    public static Context apply(Context context) {
        Locale current = context.getResources().getConfiguration().getLocales().get(0);
        String wanted = current.toLanguageTag();
        // From Android 13 the system itself gives the app its chosen language.
        String chosen = App.of(context).settings().language();
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU && !chosen.isEmpty()) {
            wanted = chosen;
        }
        String language = Locale.forLanguageTag(wanted).getLanguage();
        if (!language.equals("ar") && !language.equals("en")) {
            wanted = ARABIC;
        }
        if (wanted.equals(current.toLanguageTag())) {
            return context;
        }
        Configuration change = new Configuration();
        change.fontScale = 0; // Means "not set", so the choice of the phone stays.
        change.setLocale(Locale.forLanguageTag(wanted));
        return context.createConfigurationContext(change);
    }
}
