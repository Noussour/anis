package io.github.noussour.anis.ui;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import androidx.annotation.Nullable;
import io.github.noussour.anis.R;
import io.github.noussour.anis.domain.SkyHour;
import io.github.noussour.anis.ui.sky.NightScene;
import io.github.noussour.anis.ui.sky.WideScene;

/**
 * Two parts of a screen: one under the other, or side by side in a wide window, where each scrolls
 * alone. When a phone is half folded, each part stays on its own side of the fold. The layout gives
 * the first part, the second one, and sometimes a footer that never scrolls. The footer stays under
 * the second part, near the hand.
 *
 * <p>When the first part is a {@link NightScene}, the night fills the whole width, and the second
 * part is a panel in front of it.
 */
public final class TwoPanes extends LinearLayout {
    private final boolean onlyWhenLow;
    private final boolean hasTown;
    private final boolean still;
    private View top;
    private View bottom;
    private View footer;
    private ViewGroup.LayoutParams topSize;
    private ViewGroup.LayoutParams bottomSize;
    private boolean beside;

    private ScrollView first;

    /** Null when both parts are in the first pane. */
    private ScrollView second;

    /** The night behind both parts, null when each has its own colour. */
    private WideScene scene;

    private SkyHour hour = SkyHour.NIGHT;

    /** The second part and its footer. */
    private LinearLayout column;

    private Rect fold;
    private Rect edges = new Rect();

    public TwoPanes(Context context, AttributeSet attributes) {
        super(context, attributes);
        TypedArray values = context.obtainStyledAttributes(attributes, R.styleable.TwoPanes);
        onlyWhenLow = values.getBoolean(R.styleable.TwoPanes_onlyWhenLow, false);
        hasTown = values.getBoolean(R.styleable.TwoPanes_wideTown, true) || Room.isHigh(context);
        still = values.getBoolean(R.styleable.TwoPanes_still, false);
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
        setInsets(0, 0, 0);
    }

    /** The sky of the first part, or behind both. Night until this is called. */
    public void showSky(SkyHour hour) {
        this.hour = hour;
        ((NightScene) top).show(hour);
        paintSky();
    }

    /** Between two skies. The one behind both parts changes in the middle of the way. */
    public void blendSky(SkyHour from, SkyHour to, float part) {
        SkyHour nearest = part < 0.5f ? from : to;
        ((NightScene) top).blend(from, to, part);
        if (scene == null || nearest != hour) {
            hour = nearest;
            paintSky();
        }
    }

    private void paintSky() {
        if (scene != null) {
            scene.show(hour);
        } else if (top instanceof NightScene) {
            int sky = ((ColorDrawable) top.getBackground()).getColor();
            setBackgroundColor(sky); // Behind the clock and the battery, and in the fold.
            if (second != null) {
                first.setBackgroundColor(sky);
            }
        }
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
        scene = beside && top instanceof NightScene ? new WideScene(getContext(), hasTown) : null;
        setBackground(scene);
        if (scene == null && top instanceof NightScene night) {
            night.leaveWindow();
        }
        // Its parts would leave most of a tablet empty under them, so they meet in the middle.
        boolean middle = scene == null && beside && !Room.isLow(getContext());
        if (top instanceof LinearLayout part && !(top instanceof NightScene)) {
            part.setGravity(middle ? Gravity.CENTER_VERTICAL : Gravity.TOP);
        }
        column = new LinearLayout(getContext());
        column.setOrientation(VERTICAL);
        if (fold == null && !beside) {
            column.addView(top, topSize);
            column.addView(bottom, bottomSize);
            first = pane(R.id.first_pane, column);
            second = null;
            addView(first, share(LayoutParams.MATCH_PARENT, 0));
        } else {
            first = pane(R.id.first_pane, top);
            second = pane(R.id.second_pane, bottom);
            // As high as its content in a panel, and scrolls when that is too high.
            column.addView(
                    second,
                    share(
                            LayoutParams.MATCH_PARENT,
                            scene == null && !middle ? 0 : LayoutParams.WRAP_CONTENT));
            addView(first, side(LayoutParams.MATCH_PARENT));
            LayoutParams size =
                    side(
                            scene == null && !middle
                                    ? LayoutParams.MATCH_PARENT
                                    : LayoutParams.WRAP_CONTENT);
            size.gravity = Gravity.CENTER_VERTICAL;
            addView(column, size);
            if (scene != null) {
                round(column, getContext().getColor(R.color.anis_background));
            }
        }
        if (footer != null) {
            (second == null ? this : column).addView(footer);
        }
        paintSky();
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (fold != null) {
            Fold.split(this, first, fold);
        }
    }

    private LayoutParams side(int height) {
        return beside ? share(0, height) : share(LayoutParams.MATCH_PARENT, 0);
    }

    private void round(View view, int colour) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(colour);
        shape.setCornerRadius(getResources().getDimension(R.dimen.radius_card));
        view.setBackground(shape);
        view.setClipToOutline(true);
    }

    private ScrollView pane(int id, View content) {
        ScrollView pane = still ? new StillPane(getContext()) : new ScrollView(getContext());
        pane.setId(id); // Keeps its place when the screen is created again.
        pane.setFillViewport(true);
        pane.setClipToPadding(false);
        if (scene == null) {
            pane.setBackgroundColor(
                    content.getBackground() instanceof ColorDrawable flat
                            ? flat.getColor()
                            : getContext().getColor(R.color.anis_background));
        }
        pane.addView(
                content,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.CENTER_HORIZONTAL));
        return pane;
    }

    /** Its content is never higher than it, so there is nothing to scroll. */
    private static final class StillPane extends ScrollView {
        StillPane(Context context) {
            super(context);
            setOverScrollMode(OVER_SCROLL_NEVER);
        }

        @Override
        protected void measureChildWithMargins(
                View child, int widthSpec, int widthUsed, int heightSpec, int heightUsed) {
            int across = getPaddingLeft() + getPaddingRight() + widthUsed;
            int room = MeasureSpec.getSize(heightSpec) - getPaddingTop() - getPaddingBottom();
            child.measure(
                    getChildMeasureSpec(widthSpec, across, child.getLayoutParams().width),
                    MeasureSpec.makeMeasureSpec(
                            Math.max(0, room), MeasureSpec.getMode(heightSpec)));
        }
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
        if (scene != null) {
            scene.setGround(bottom);
            ((NightScene) top).joinWindow(hasTown, bottom);
            first.setPadding(rightToLeft ? 0 : left, 0, rightToLeft ? right : 0, 0);
            int gap = getResources().getDimensionPixelSize(R.dimen.space_3);
            LayoutParams around = (LayoutParams) column.getLayoutParams();
            around.setMargins(gap + outerLeft, gap, gap + outerRight, gap + bottom);
            column.requestLayout();
            return;
        }
        if (!beside) {
            first.setPadding(left, 0, right, 0);
        } else if (top.getBackground() instanceof ColorDrawable) { // A card on its side.
            int gap = getResources().getDimensionPixelSize(R.dimen.space_3);
            LayoutParams around = (LayoutParams) first.getLayoutParams();
            around.setMargins(
                    gap + (rightToLeft ? 0 : left),
                    gap,
                    gap + (rightToLeft ? right : 0),
                    gap + bottom);
            round(first, ((ColorDrawable) top.getBackground()).getColor());
        } else {
            first.setPadding(rightToLeft ? 0 : left, 0, rightToLeft ? right : 0, bottom);
        }
        last.setPadding(outerLeft, 0, outerRight, footer == null ? bottom : 0);
        if (footer != null) {
            footer.setPadding(outerLeft, 0, outerRight, bottom);
        }
    }
}
