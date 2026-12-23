package io.github.noussour.anis.ui;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.widget.LinearLayout;
import io.github.noussour.anis.R;

/**
 * How much room the window has now. Screens ask this, never which device it is or how it is held: a
 * tablet can show the app in a small window, and a phone can unfold.
 */
public final class Room {
    /** Two parts are side by side from here, and the sections move from the bottom to the side. */
    private static final int WIDE = 600;

    /** The same in a low window, where the second part would start below the edge. */
    private static final int WIDE_WHEN_LOW = 520;

    /** A list keeps what was opened beside it from here. */
    private static final int LIST_AND_DETAIL = 840;

    /** Almost every phone on its side is lower than this. */
    private static final int LOW = 480;

    /** Height that leaves empty space under the parts of a phone screen. */
    private static final int TALL = 1000;

    private Room() {}

    public static boolean isLow(Context context) {
        return size(context).screenHeightDp < LOW;
    }

    /** Two parts of a screen fit side by side. Very large text needs the whole width. */
    public static boolean isWide(Context context) {
        Configuration size = size(context);
        int least = isLow(context) ? WIDE_WHEN_LOW : WIDE;
        return size.screenWidthDp >= least
                && size.screenWidthDp > size.screenHeightDp
                && !LargeText.isOn(context);
    }

    public static boolean isTall(Context context) {
        return size(context).screenHeightDp >= TALL;
    }

    public static boolean hasListAndDetail(Context context) {
        return size(context).screenWidthDp >= LIST_AND_DETAIL && !isLow(context);
    }

    /**
     * Gives a list its own column and shows {@code detail} beside it.
     *
     * @return the context of the detail, for which the room is what the list leaves
     */
    public static Context putBeside(View list, View detail) {
        Context window = list.getContext();
        Resources resources = window.getResources();
        int column = resources.getDimensionPixelSize(R.dimen.width_list);
        int taken = column + resources.getDimensionPixelSize(R.dimen.width_sections);
        showBeside(list, detail, true);
        // Its views may have the same ids as those of the list, so their states must not mix.
        detail.setSaveFromParentEnabled(false);

        Configuration left = new Configuration(size(window));
        left.screenWidthDp -= Math.round(taken / resources.getDisplayMetrics().density);
        ContextThemeWrapper part = new ContextThemeWrapper(window, window.getTheme());
        part.applyOverrideConfiguration(left);
        return part;
    }

    /** Without anything to show beside it, a list has the whole window. */
    public static void showBeside(View list, View detail, boolean visible) {
        int match = LinearLayout.LayoutParams.MATCH_PARENT;
        int column = list.getResources().getDimensionPixelSize(R.dimen.width_list);
        list.setLayoutParams(new LinearLayout.LayoutParams(visible ? column : match, match));
        detail.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    private static Configuration size(Context context) {
        return context.getResources().getConfiguration();
    }
}
