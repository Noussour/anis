package io.github.noussour.anis.ui;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import androidx.annotation.Nullable;
import io.github.noussour.anis.R;
import io.github.noussour.anis.ui.sky.NightScene;

/**
 * Two parts of a screen: one under the other, or side by side in a wide window, where each scrolls
 * alone. When a phone is half folded, each part stays on its own side of the fold. The layout gives
 * the first part, the second one, and sometimes a footer that never scrolls. The footer stays under
 * the second part, near the hand.
 */
public final class TwoPanes extends LinearLayout {
    private final boolean onlyWhenLow;
    private View top;
    private View bottom;
    private View footer;
    private ViewGroup.LayoutParams topSize;
    private ViewGroup.LayoutParams bottomSize;
    private boolean beside;

    private ScrollView first;

    /** Null when both parts are in the first pane. */
    private ScrollView second;

    private Rect fold;
    private Rect edges = new Rect();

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
        top = getChildAt(0);
        bottom = getChildAt(1);
        footer = getChildAt(2);
        topSize = top.getLayoutParams();
        bottomSize = bottom.getLayoutParams();
        arrange();
    }

    /** {@code fold} is null when the screen is flat. */
    void setFold(@Nullable Rect fold) {
        this.fold = fold;
        arrange();
        setInsets(edges.left, edges.right, edges.bottom);
    }

    private void arrange() {
        for (View part : new View[] {top, bottom, footer}) {
            if (part != null) {
                ((ViewGroup) part.getParent()).removeView(part);
            }
        }
        removeAllViews();
        boolean wide = Room.isWide(getContext()) && (!onlyWhenLow || Room.isLow(getContext()));
        beside = fold == null ? wide : Fold.upright(fold) != null;
        setOrientation(beside ? HORIZONTAL : VERTICAL);
        LinearLayout column = new LinearLayout(getContext());
        column.setOrientation(VERTICAL);
        if (fold == null && !beside) {
            column.addView(top, topSize);
            column.addView(bottom, bottomSize);
            first = pane(R.id.first_pane, column);
            second = null;
            addView(first, share(LayoutParams.MATCH_PARENT, 0));
            column = this;
        } else {
            first = pane(R.id.first_pane, top);
            second = pane(R.id.second_pane, bottom);
            column.addView(second, share(LayoutParams.MATCH_PARENT, 0));
            for (View side : new View[] {first, column}) {
                addView(
                        side,
                        beside
                                ? share(0, LayoutParams.MATCH_PARENT)
                                : share(LayoutParams.MATCH_PARENT, 0));
            }
        }
        if (footer != null) {
            column.addView(footer);
        }
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (fold != null) {
            Fold.split(this, first, fold);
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
        edges = new Rect(left, 0, right, bottom);
        boolean rightToLeft =
                getResources().getConfiguration().getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        ScrollView last = second == null ? first : second;
        int outerLeft = beside && !rightToLeft ? 0 : left;
        int outerRight = beside && rightToLeft ? 0 : right;
        NightScene scene = top instanceof NightScene night ? night : null;
        if (scene != null) {
            scene.setGround(beside ? bottom : 0);
        }
        if (beside) {
            first.setPadding(
                    rightToLeft ? 0 : left, 0, rightToLeft ? right : 0, scene == null ? bottom : 0);
        } else {
            first.setPadding(left, 0, right, 0);
        }
        last.setPadding(outerLeft, 0, outerRight, footer == null ? bottom : 0);
        if (footer != null) {
            footer.setPadding(outerLeft, 0, outerRight, bottom);
        }
    }
}
