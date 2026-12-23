package io.github.noussour.anis.ui;

import android.view.View;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/** Android draws apps behind the system bars. This keeps the content between them. */
public final class Insets {
    private static final int BARS =
            WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout();
    private static final int KEYBOARD = WindowInsetsCompat.Type.ime();

    private Insets() {}

    /** Also moves the content above the keyboard, so the field being filled stays visible. */
    public static void pad(View root) {
        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, insets) -> {
                    androidx.core.graphics.Insets bars = insets.getInsets(BARS | KEYBOARD);
                    view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                    return WindowInsetsCompat.CONSUMED;
                });
    }

    /** For a main screen: the section bar fills the bottom edge and hides under the keyboard. */
    public static void pad(View root, View sections) {
        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, insets) -> {
                    androidx.core.graphics.Insets bars = insets.getInsets(BARS);
                    boolean typing = insets.isVisible(KEYBOARD);
                    int bottom = typing ? insets.getInsets(KEYBOARD).bottom : 0;
                    view.setPadding(bars.left, bars.top, bars.right, bottom);
                    sections.setPadding(0, 0, 0, bars.bottom);
                    sections.setVisibility(typing ? View.GONE : View.VISIBLE);
                    return WindowInsetsCompat.CONSUMED;
                });
    }
}
