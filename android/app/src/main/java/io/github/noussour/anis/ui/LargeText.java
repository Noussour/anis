package io.github.noussour.anis.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.GridLayout;
import android.widget.LinearLayout;

/**
 * With very large text, two things side by side would cut words, so they go one below the other.
 */
public final class LargeText {
    private static final float LARGE = 1.5f;

    private LargeText() {}

    public static boolean isOn(Context context) {
        return context.getResources().getConfiguration().fontScale >= LARGE;
    }

    /** Call it once, after the layout is inflated. */
    public static void stack(LinearLayout row) {
        if (!isOn(row.getContext())) {
            return;
        }
        row.setOrientation(LinearLayout.VERTICAL);
        row.setGravity(Gravity.START);
        for (int i = 0; i < row.getChildCount(); i++) {
            View child = row.getChildAt(i);
            LinearLayout.LayoutParams place = (LinearLayout.LayoutParams) child.getLayoutParams();
            if (place.weight > 0) {
                place.weight = 0;
                place.width = LinearLayout.LayoutParams.MATCH_PARENT;
            }
            place.topMargin = Math.max(place.topMargin, place.getMarginStart());
            place.setMarginStart(0);
            child.setLayoutParams(place);
        }
    }

    public static void stack(GridLayout grid) {
        if (isOn(grid.getContext())) {
            grid.setColumnCount(1);
        }
    }
}
