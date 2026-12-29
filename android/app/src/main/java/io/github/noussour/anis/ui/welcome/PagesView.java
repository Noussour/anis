package io.github.noussour.anis.ui.welcome;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import io.github.noussour.anis.R;

/**
 * Pages on top of each other, one visible, that follow the finger. All have the height of the
 * highest, so nothing jumps. In Arabic the next page comes from the left.
 */
public final class PagesView extends FrameLayout {
    /** {@code position} is 1.5 halfway between the second page and the third. */
    interface OnMove {
        void to(float position);
    }

    /** Pages for each second, after which the finger throws the page. */
    private static final float THROW = 0.6f;

    private final int slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
    private OnMove onMove = position -> {};
    private ValueAnimator motion;
    private VelocityTracker speed;
    private float position;
    private int target;
    private float downX;
    private float downY;
    private float grabbed;

    public PagesView(Context context, AttributeSet attributes) {
        super(context, attributes);
    }

    void setOnMove(OnMove onMove) {
        this.onMove = onMove;
    }

    /** The page that is shown, or the one that is coming. */
    int page() {
        return target;
    }

    /** Without motion when the phone asks for less: the system then ends every animator at once. */
    void go(int page, boolean moving) {
        target = Math.max(0, Math.min(page, getChildCount() - 1));
        stop();
        if (!moving) {
            move(target);
            return;
        }
        motion = ValueAnimator.ofFloat(position, target);
        motion.setDuration(getResources().getInteger(R.integer.motion_calm));
        ValueAnimator started = motion;
        motion.addUpdateListener(frame -> {
            move((float) frame.getAnimatedValue());
            if (frame.getAnimatedFraction() == 1 && motion == started) {
                motion = null;
            }
        });
        motion.start();
    }

    private void stop() {
        if (motion != null) {
            motion.cancel();
            motion = null;
        }
    }

    private void move(float to) {
        position = to;
        place();
        onMove.to(to);
    }

    private void place() {
        for (int i = 0; i < getChildCount(); i++) {
            View page = getChildAt(i);
            float away = i - position;
            float shown = Math.max(0, 1 - Math.abs(away) * 1.6f);
            page.setTranslationX(away * getWidth() * side());
            page.setAlpha(shown);
            page.setVisibility(Math.abs(away) < 1 ? VISIBLE : INVISIBLE);
        }
    }

    private int side() {
        return getLayoutDirection() == LAYOUT_DIRECTION_RTL ? -1 : 1;
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        place();
    }

    /** The page moves only to the side, so a long one still scrolls up and down. */
    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            grab(event);
        }
        return event.getActionMasked() == MotionEvent.ACTION_MOVE && isDragged(event);
    }

    private void grab(MotionEvent event) {
        downX = event.getX();
        downY = event.getY();
        grabbed = position;
        stop();
        if (speed == null) {
            speed = VelocityTracker.obtain();
        }
        speed.clear();
        speed.addMovement(event);
    }

    private boolean isDragged(MotionEvent event) {
        float along = Math.abs(event.getX() - downX);
        return along > slop && along > Math.abs(event.getY() - downY);
    }

    /** The button "Next" does the same, for a person who cannot swipe. */
    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> {
                if (speed == null) {
                    grab(event);
                }
            }
            case MotionEvent.ACTION_MOVE -> {
                speed.addMovement(event);
                if (isDragged(event)) {
                    getParent().requestDisallowInterceptTouchEvent(true);
                    float to = grabbed - (event.getX() - downX) * side() / getWidth();
                    move(Math.max(0, Math.min(to, getChildCount() - 1)));
                }
            }
            case MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                speed.computeCurrentVelocity(1000);
                float pages = -speed.getXVelocity() * side() / getWidth();
                speed.recycle();
                speed = null;
                int from = Math.round(grabbed);
                int to = Math.round(position);
                if (to == from && Math.abs(pages) > THROW) {
                    to += pages > 0 ? 1 : -1;
                }
                go(to, true);
            }
            default -> {}
        }
        return true;
    }
}
