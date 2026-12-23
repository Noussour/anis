package io.github.noussour.anis.ui;

import android.view.View;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/** Android draws apps behind the system bars. This keeps the content between them. */
public final class Insets {
    private static final int BARS =
            WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout();

    private Insets() {}

    public static void padForSystemBars(View root) {
        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, insets) -> {
                    androidx.core.graphics.Insets bars = insets.getInsets(BARS);
                    view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                    return WindowInsetsCompat.CONSUMED;
                });
    }
}
