package io.github.noussour.anis.ui;

import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;
import io.github.noussour.anis.App;
import java.util.Locale;
import java.util.Set;

/**
 * The language of the interface: the one chosen in the settings, or the one of the phone when Anis
 * speaks it, or Arabic. Without this, a German phone would show Arabic words laid out from left to
 * right. The size of the words comes with it, on top of the one of the phone (FR-084).
 */
public final class Language {
    public static final String ARABIC = "ar-DZ";
    public static final String ENGLISH = "en";
    public static final String FRENCH = "fr";

    private static final Set<String> SPOKEN = Set.of("ar", ENGLISH, FRENCH);

    /** The largest text that the screens were drawn with, see LargeTextTest. */
    private static final float LARGEST = 2;

    private Language() {}

    /** The same context, in the language of the interface and with its size of text. */
    public static Context apply(Context context) {
        Configuration phone = context.getResources().getConfiguration();
        Locale current = phone.getLocales().get(0);
        String wanted = current.toLanguageTag();
        // From Android 13 the system itself gives the app its chosen language.
        String chosen = App.of(context).settings().language();
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU && !chosen.isEmpty()) {
            wanted = chosen;
        }
        String language = Locale.forLanguageTag(wanted).getLanguage();
        if (!SPOKEN.contains(language)) {
            wanted = ARABIC;
        }
        float size = size(phone.fontScale, App.of(context).settings().textSize());
        boolean sameLanguage = wanted.equals(current.toLanguageTag());
        if (sameLanguage && size == phone.fontScale) {
            return context;
        }
        Configuration change = new Configuration();
        change.fontScale = size;
        if (!sameLanguage) {
            change.setLocale(Locale.forLanguageTag(wanted));
        }
        return context.createConfigurationContext(change);
    }

    /** Never less than what the phone asks for when that is already very large. */
    private static float size(float phone, int percent) {
        return percent == 100 ? phone : Math.min(phone * percent / 100, Math.max(phone, LARGEST));
    }
}
