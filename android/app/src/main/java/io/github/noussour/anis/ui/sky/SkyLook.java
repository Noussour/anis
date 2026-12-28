package io.github.noussour.anis.ui.sky;

import androidx.annotation.ColorRes;
import io.github.noussour.anis.R;
import io.github.noussour.anis.domain.SkyHour;

/**
 * The colours of one sky. {@code glow} is the light over the hills, 0 when there is none. {@code
 * line} is the dark part of the moon. {@code stars} goes from 0 to 1.
 */
record SkyLook(
        @ColorRes int sky,
        @ColorRes int shape,
        @ColorRes int glow,
        @ColorRes int line,
        float stars,
        boolean isLit,
        boolean hasSun) {
    static final SkyLook NIGHT =
            new SkyLook(
                    R.color.anis_sky,
                    R.color.anis_sky_shape,
                    0,
                    R.color.anis_sky_line,
                    1,
                    true,
                    false);

    private static final SkyLook DAWN =
            new SkyLook(
                    R.color.anis_sky_dawn,
                    R.color.anis_sky_dawn_shape,
                    R.color.anis_sky_dawn_glow,
                    R.color.anis_sky_dawn_line,
                    0.45f,
                    true,
                    false);

    private static final SkyLook DAY =
            new SkyLook(
                    R.color.anis_sky_day,
                    R.color.anis_sky_day_shape,
                    R.color.anis_sky_day_glow,
                    R.color.anis_sky_line,
                    0,
                    false,
                    true);

    private static final SkyLook DUSK =
            new SkyLook(
                    R.color.anis_sky_dusk,
                    R.color.anis_sky_dusk_shape,
                    R.color.anis_sky_dusk_glow,
                    R.color.anis_sky_dusk_line,
                    0.3f,
                    true,
                    false);

    static SkyLook of(SkyHour hour) {
        return switch (hour) {
            case DAWN -> DAWN;
            case DAY -> DAY;
            case DUSK -> DUSK;
            case NIGHT -> NIGHT;
        };
    }
}
