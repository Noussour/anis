package io.github.noussour.anis.ui;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.drawable.ColorDrawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import io.github.noussour.anis.R;
import io.github.noussour.anis.ui.sky.NightScene;

/**
 * Two parts of a screen: one under the other, or side by side in a wide window, where each scrolls
 * alone. The layout gives the first part, the second one, and sometimes a footer that never
 * scrolls. The footer stays under the second part, near the hand.
 */
public final class TwoPanes extends LinearLayout {
    private final boolean onlyWhenLow;
    private boolean beside;

    /** The only one when the parts are not side by side. */
    private ScrollView first;

    private ScrollView second;
    private View footer;

    public TwoPanes(Context context, AttributeSet attributes) {
        super(context, attributes);
        TypedArray values = context.obtainStyledAttributes(attributes, R.styleable.TwoPanes);
        onlyWhenLow = values.getBoolean(R.styleable.TwoPanes_onlyWhenLow, false);
        values.recycle();
    }

    public boolean isBeside() {
        return beside;
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        View top = getChildAt(0);
        View bottom = getChildAt(1);
        footer = getChildAt(2);
        removeAllViews();
        beside = Room.isWide(getContext()) && (!onlyWhenLow || Room.isLow(getContext()));
        LinearLayout column = new LinearLayout(getContext());
        column.setOrientation(VERTICAL);
        if (beside) {
            setOrientation(HORIZONTAL);
            first = pane(R.id.first_pane, top);
            second = pane(R.id.second_pane, bottom);
            column.addView(second, share(LayoutParams.MATCH_PARENT, 0));
            addView(first, share(0, LayoutParams.MATCH_PARENT));
            addView(column, share(0, LayoutParams.MATCH_PARENT));
        } else {
            setOrientation(VERTICAL);
            column.addView(top);
            column.addView(bottom);
            first = pane(R.id.first_pane, column);
            addView(first, share(LayoutParams.MATCH_PARENT, 0));
        }
        if (footer != null) {
            (beside ? column : this).addView(footer);
        }
    }

    private ScrollView pane(int id, View content) {
        ScrollView pane = new ScrollView(getContext());
        pane.setId(id); // Keeps its place when the screen is created again.
        pane.setFillViewport(true);
        pane.setClipToPadding(false);
        pane.setBackgroundColor(
                content.getBackground() instanceof ColorDrawable flat
                        ? flat.getColor()
                        : getContext().getColor(R.color.anis_background));
        pane.addView(
                content,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.CENTER_HORIZONTAL));
        return pane;
    }

    private static LayoutParams share(int width, int height) {
        return new LayoutParams(width, height, 1);
    }

    /**
     * Colours reach the edges of the window. Only what is drawn on them stays clear of the bars.
     */
    void setInsets(int left, int right, int bottom) {
        boolean rightToLeft =
                getResources().getConfiguration().getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        ScrollView last = beside ? second : first;
        int outerLeft = beside && !rightToLeft ? 0 : left;
        int outerRight = beside && rightToLeft ? 0 : right;
        if (beside) {
            boolean ground = first.getChildAt(0) instanceof NightScene;
            first.setPadding(
                    rightToLeft ? 0 : left, 0, rightToLeft ? right : 0, ground ? 0 : bottom);
            if (ground) {
                ((NightScene) first.getChildAt(0)).setGround(bottom);
            }
        }
        last.setPadding(outerLeft, 0, outerRight, footer == null ? bottom : 0);
        if (footer != null) {
            footer.setPadding(outerLeft, 0, outerRight, bottom);
        }
    }
}
