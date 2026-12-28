package io.github.noussour.anis.ui.sky;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.PathEffect;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.core.widget.TextViewCompat;
import io.github.noussour.anis.R;
import io.github.noussour.anis.domain.KhatmaKind;
import io.github.noussour.anis.domain.Moon;
import io.github.noussour.anis.domain.Schedule.State;
import io.github.noussour.anis.ui.Room;
import io.github.noussour.anis.ui.Words;

/**
 * One night or day of a khatma as a moon, with its number below. The phase is the date. Gold and a
 * tick mean recited, a gold ring means the one to recite now, and dashes mean no moon was lit.
 */
@SuppressLint("ViewConstructor") // Only made in code, one for each night.
public final class MoonCell extends AppCompatTextView {
    private static final float MOON = 34;
    private static final float LARGEST_MOON = 80;

    /** Above the night, where larger moons would push it out of a window that is not high. */
    private static final float LARGEST_MOON_ABOVE = 44;

    private static final float RING_GAP = 5;
    private static final float EDGE = 4;

    private final MoonPainter painter = new MoonPainter();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final PathEffect dashes = new DashPathEffect(new float[] {dp(3), dp(4)}, 0);
    private final Drawable tick;
    private final State state;
    private final double phase;
    private final float largest;

    /** It grows with its column, so a month fills the sky of a tablet too. */
    private float moon = sp(MOON);

    public MoonCell(
            Context context, KhatmaKind kind, int night, State state, Moon moon, boolean beside) {
        super(context);
        this.state = state;
        phase = moon.phase();
        largest = beside || Room.isHigh(context) ? LARGEST_MOON : LARGEST_MOON_ABOVE;
        tick = AppCompatResources.getDrawable(context, R.drawable.ic_check).mutate();
        tick.setTint(context.getColor(R.color.anis_on_sky_accent));
        TextViewCompat.setTextAppearance(this, R.style.TextAppearance_Anis_Caption);
        boolean quiet = state == State.MISSED || state == State.FREE;
        setTextColor(context.getColor(quiet ? R.color.anis_on_sky_muted : R.color.anis_on_sky));
        setText(new Words(context).number(night));
        setGravity(Gravity.CENTER_HORIZONTAL);
        setTextAlignment(TEXT_ALIGNMENT_GRAVITY);
        setContentDescription(
                context.getString(
                        R.string.two_facts,
                        new Words(context).part(kind, night),
                        context.getString(name(kind, state))));
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        float room = MeasureSpec.getSize(widthSpec) - dp(2 * (RING_GAP + EDGE));
        moon = Math.max(sp(MOON), Math.min(room, sp(largest)));
        int edge = Math.round(dp(EDGE));
        int top = Math.round(edge + ring() + dp(2));
        if (top != getPaddingTop()) {
            setPadding(0, top, 0, edge);
        }
        super.onMeasure(widthSpec, heightSpec);
    }

    /** What a screen reader says, and the title of a part without verses. */
    public static int name(KhatmaKind kind, State state) {
        return switch (state) {
            case RECITED -> R.string.night_state_recited;
            case MISSED -> R.string.night_state_missed;
            case NEXT ->
                    kind == KhatmaKind.DAILY ? R.string.day_state_next : R.string.night_state_next;
            case LATER -> R.string.night_state_later;
            case FREE -> R.string.night_nothing;
        };
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (isSelected()) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(colour(R.color.anis_sky_shape));
            float corner = getResources().getDimension(R.dimen.radius_control);
            canvas.drawRoundRect(0, 0, getWidth(), getHeight(), corner, corner, paint);
        }
        float x = getWidth() / 2f;
        float y = dp(EDGE) + ring() / 2;
        float radius = moon / 2;
        if (state == State.MISSED || state == State.FREE) {
            stroke(R.color.anis_on_sky_muted, 1.5f);
            paint.setPathEffect(dashes);
            canvas.drawCircle(x, y, radius, paint);
            paint.setPathEffect(null);
        } else {
            int light =
                    colour(state == State.RECITED ? R.color.anis_sky_accent : R.color.anis_on_sky);
            painter.draw(canvas, x, y, radius, phase, colour(R.color.anis_sky_line), light);
        }
        if (state == State.NEXT) {
            stroke(R.color.anis_sky_accent, 2.5f);
            canvas.drawCircle(x, y, (ring() - dp(2.5f)) / 2, paint);
        } else if (state == State.RECITED) {
            drawTick(canvas, x, y, radius);
        }
        super.onDraw(canvas);
    }

    private void drawTick(Canvas canvas, float x, float y, float radius) {
        boolean rightToLeft = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        float badge = dp(8) + (moon - sp(MOON)) / 10;
        float badgeX = x + (rightToLeft ? -radius : radius) * 0.85f;
        float badgeY = y + radius * 0.85f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(colour(isSelected() ? R.color.anis_sky_shape : R.color.anis_sky));
        canvas.drawCircle(badgeX, badgeY, badge + dp(1.5f), paint);
        paint.setColor(colour(R.color.anis_sky_accent));
        canvas.drawCircle(badgeX, badgeY, badge, paint);
        int half = Math.round(badge * 0.7f);
        tick.setBounds(
                Math.round(badgeX) - half,
                Math.round(badgeY) - half,
                Math.round(badgeX) + half,
                Math.round(badgeY) + half);
        tick.draw(canvas);
    }

    private void stroke(int colour, float width) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(width));
        paint.setColor(colour(colour));
    }

    private float ring() {
        return moon + dp(2 * RING_GAP);
    }

    private int colour(int resource) {
        return getContext().getColor(resource);
    }

    private float dp(float value) {
        return pixels(TypedValue.COMPLEX_UNIT_DIP, value);
    }

    private float sp(float value) {
        return pixels(TypedValue.COMPLEX_UNIT_SP, value);
    }

    private float pixels(int unit, float value) {
        return TypedValue.applyDimension(unit, value, getResources().getDisplayMetrics());
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName(Button.class.getName());
    }
}
