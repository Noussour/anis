package io.github.noussour.anis.ui.sky;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.PathEffect;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.core.widget.TextViewCompat;
import io.github.noussour.anis.R;
import io.github.noussour.anis.domain.Moon;
import io.github.noussour.anis.domain.Schedule.State;
import io.github.noussour.anis.ui.Words;

/**
 * One night of a khatma as a moon, with its number below. The phase is the date. A ring means
 * recited, a thicker gold ring means the night to recite now, and dashes mean that nothing was
 * logged. In a short row of nights, a tick under the number replaces the first ring.
 */
@SuppressLint("ViewConstructor") // Only made in code, one for each night.
public final class MoonCell extends AppCompatTextView {
    private static final float MOON = 26;
    private static final float RING = 34;
    private static final float TICK = 16;
    private static final float EDGE = 2;

    private final MoonPainter painter = new MoonPainter();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final PathEffect dashes = new DashPathEffect(new float[] {dp(3), dp(4)}, 0);
    private final State state;
    private final double phase;
    private final boolean ticked;

    /** Null where a ring means recited, and on the other nights. */
    private final Drawable tick;

    public MoonCell(Context context, int night, State state, Moon moon, boolean ticked) {
        super(context);
        this.state = state;
        this.ticked = ticked;
        phase = moon.phase();
        boolean recited = state == State.RECITED;
        TextViewCompat.setTextAppearance(
                this,
                recited || state == State.NEXT
                        ? R.style.TextAppearance_Anis_Caption_Strong
                        : R.style.TextAppearance_Anis_Caption);
        setTextColor(
                colour(
                        state == State.NEXT
                                ? R.color.anis_accent_text
                                : recited ? R.color.anis_text : R.color.anis_text_muted));
        setText(new Words(context).number(night));
        setGravity(Gravity.CENTER_HORIZONTAL);
        setTextAlignment(TEXT_ALIGNMENT_GRAVITY);
        setPadding(0, Math.round(dp(2 * EDGE + RING)), 0, Math.round(dp(ticked ? TICK : EDGE)));
        setContentDescription(
                context.getString(
                        R.string.two_facts,
                        context.getString(R.string.night, night),
                        context.getString(name(state))));
        if (ticked && recited) {
            tick = AppCompatResources.getDrawable(context, R.drawable.ic_check).mutate();
            tick.setTint(colour(R.color.anis_primary));
        } else {
            tick = null;
        }
    }

    /** What a screen reader says, and the title of a night without verses. */
    public static int name(State state) {
        return switch (state) {
            case RECITED -> R.string.night_state_recited;
            case MISSED -> R.string.night_state_missed;
            case NEXT -> R.string.night_state_next;
            case LATER -> R.string.night_state_later;
            case FREE -> R.string.night_nothing;
        };
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (isSelected()) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(colour(R.color.anis_surface_tint));
            float corner = getResources().getDimension(R.dimen.radius_control);
            canvas.drawRoundRect(0, 0, getWidth(), getHeight(), corner, corner, paint);
        }
        float x = getWidth() / 2f;
        float y = dp(EDGE + RING / 2);
        float radius = dp(MOON) / 2;
        if (state == State.MISSED || state == State.FREE) {
            stroke(R.color.anis_outline_strong, 1.5f);
            paint.setPathEffect(dashes);
            canvas.drawCircle(x, y, radius, paint);
            paint.setPathEffect(null);
        } else {
            painter.draw(
                    canvas,
                    x,
                    y,
                    radius,
                    phase,
                    colour(R.color.moon_dark_side),
                    colour(R.color.moon_lit_side));
            float line = getResources().getDimension(R.dimen.stroke_hairline);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(line);
            paint.setColor(colour(R.color.moon_edge));
            canvas.drawCircle(x, y, radius - line / 2, paint);
        }
        if (state == State.NEXT) {
            ring(canvas, x, y, R.color.anis_accent, 2.5f);
        } else if (state == State.RECITED && !ticked) {
            ring(canvas, x, y, R.color.anis_primary, 1.5f);
        } else if (tick != null) {
            int side = Math.round(dp(TICK));
            int left = Math.round(x - side / 2f);
            tick.setBounds(left, getHeight() - side, left + side, getHeight());
            tick.draw(canvas);
        }
        super.onDraw(canvas);
    }

    private void ring(Canvas canvas, float x, float y, int colour, float width) {
        stroke(colour, width);
        canvas.drawCircle(x, y, dp(RING - width) / 2, paint);
    }

    private void stroke(int colour, float width) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(width));
        paint.setColor(colour(colour));
    }

    private int colour(int resource) {
        return getContext().getColor(resource);
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName(Button.class.getName());
    }
}
