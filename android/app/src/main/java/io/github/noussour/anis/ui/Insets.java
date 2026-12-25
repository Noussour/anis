package io.github.noussour.anis.ui;

import android.view.View;
import android.view.ViewGroup;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.navigationrail.NavigationRailView;
import io.github.noussour.anis.R;
import io.github.noussour.anis.ui.sky.WideScene;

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
                    pad(view, bars.left, bars.top, bars.right, bars.bottom);
                    putGround(view, insets.getInsets(BARS).bottom);
                    return WindowInsetsCompat.CONSUMED;
                });
    }

    /**
     * For a main screen. The sections fill the bottom edge, or the side where the text starts. At
     * the bottom, they hide under the keyboard.
     */
    static void pad(View root, View content, View sections) {
        boolean aside = sections instanceof NavigationRailView;
        int width = root.getResources().getDimensionPixelSize(R.dimen.width_sections);
        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, insets) -> {
                    androidx.core.graphics.Insets bars = insets.getInsets(BARS);
                    boolean typing = insets.isVisible(KEYBOARD);
                    int keyboard = typing ? insets.getInsets(KEYBOARD).bottom : 0;
                    if (aside) {
                        boolean right = view.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
                        int edge = right ? bars.right : bars.left;
                        sections.getLayoutParams().width = edge + width;
                        sections.setPadding(
                                right ? 0 : bars.left,
                                bars.top,
                                right ? bars.right : 0,
                                bars.bottom);
                        pad(
                                content,
                                right ? bars.left : 0,
                                bars.top,
                                right ? 0 : bars.right,
                                Math.max(keyboard, bars.bottom));
                        putGround(content, bars.bottom);
                    } else {
                        sections.setPadding(bars.left, 0, bars.right, bars.bottom);
                        sections.setVisibility(typing ? View.GONE : View.VISIBLE);
                        pad(content, bars.left, bars.top, bars.right, keyboard);
                    }
                    return WindowInsetsCompat.CONSUMED;
                });
    }

    private static void putGround(View view, int height) {
        if (view.getBackground() instanceof WideScene scene) {
            scene.setGround(height);
        }
    }

    /** Two panes take care of their own edges, because each has its own colour. */
    private static void pad(View view, int left, int top, int right, int bottom) {
        TwoPanes panes = view instanceof TwoPanes itself ? itself : null;
        for (int i = 0; panes == null && i < ((ViewGroup) view).getChildCount(); i++) {
            if (((ViewGroup) view).getChildAt(i) instanceof TwoPanes child) {
                panes = child;
            }
        }
        if (panes == null) {
            view.setPadding(left, top, right, bottom);
            return;
        }
        view.setPadding(0, top, 0, 0);
        panes.setInsets(left, right, bottom);
        View toolbar = view == panes ? null : ((ViewGroup) view).getChildAt(0);
        if (toolbar != null) {
            toolbar.setPadding(left, 0, right, 0);
        }
    }
}
