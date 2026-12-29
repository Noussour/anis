package io.github.noussour.anis.ui.prayer;

import androidx.annotation.DrawableRes;
import io.github.noussour.anis.R;
import io.github.noussour.anis.domain.CallMode;

/** A speaker, a phone that shakes, or a speaker with a cross. */
final class CallIcon {
    private CallIcon() {}

    @DrawableRes
    static int of(CallMode mode) {
        return switch (mode) {
            case SOUND -> R.drawable.ic_sound;
            case VIBRATE -> R.drawable.ic_vibrate;
            case OFF -> R.drawable.ic_muted;
        };
    }
}
