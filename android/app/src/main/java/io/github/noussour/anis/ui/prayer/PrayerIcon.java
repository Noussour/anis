package io.github.noussour.anis.ui.prayer;

import androidx.annotation.DrawableRes;
import io.github.noussour.anis.R;
import io.github.noussour.anis.domain.Call;
import io.github.noussour.anis.domain.Prayer;

/** Where the sun is, or the moon, when each prayer starts. */
public final class PrayerIcon {
    private PrayerIcon() {}

    @DrawableRes
    public static int of(Prayer prayer) {
        return switch (prayer) {
            case FAJR -> R.drawable.ic_fajr;
            case SUNRISE -> R.drawable.ic_sunrise;
            case DHUHR -> R.drawable.ic_sun;
            case ASR -> R.drawable.ic_asr;
            case MAGHRIB -> R.drawable.ic_sunset;
            case ISHA -> R.drawable.ic_isha;
        };
    }

    /** Friday has its own picture. */
    @DrawableRes
    static int of(Call call) {
        return switch (call) {
            case FAJR -> R.drawable.ic_fajr;
            case SUNRISE -> R.drawable.ic_sunrise;
            case DHUHR -> R.drawable.ic_sun;
            case JUMUAH -> R.drawable.ic_arch;
            case ASR -> R.drawable.ic_asr;
            case MAGHRIB -> R.drawable.ic_sunset;
            case ISHA -> R.drawable.ic_isha;
        };
    }
}
