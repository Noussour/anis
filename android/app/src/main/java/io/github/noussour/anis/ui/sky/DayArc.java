package io.github.noussour.anis.ui.sky;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathEffect;
import android.util.AttributeSet;
import android.view.View;
import androidx.core.graphics.ColorUtils;
import io.github.noussour.anis.R;
import io.github.noussour.anis.domain.Moon;
import io.github.noussour.anis.domain.Prayer;
import io.github.noussour.anis.domain.PrayerTimes;
import java.time.LocalTime;

/**
 * The day as the path of the sun, which crosses the horizon at sunrise and at Maghrib. In Arabic
 * the day goes from right to left, so three things say where it goes: the part that is over is
 * bright, an arrow shows the way, and a light beats around the sun, the only thing that moves.
 */
public final class DayArc extends View {
    /** Minutes shown before Fajr and after Isha. */
    private static final int MARGIN = 40;

    private static final int STEP = 6;
    private static final float HORIZON = 0.66f;
    private static final int GLOW_ALPHA = 64;
    private static final int BEAT_MILLIS = 1200;

    /** The radius of the moon, and how far it stands above the line. */
    private static final int MOON = 9;

    private static final int MOON_ABOVE = 24;

    private static final int SUN = 13;
    private static final int RAYS = 8;

    /** From the middle of the moon to its arrow. Inside, the arrow would hide the phase. */
    private static final int ARROW_AHEAD = 20;

    private final MoonPainter painter = new MoonPainter();
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float dp = getResources().getDisplayMetrics().density;
    private final PathEffect dashes = new DashPathEffect(new float[] {2 * dp, 5 * dp}, 0);
    private PrayerTimes times;
    private Prayer next;
    private Moon moon;
    private int now;

    /** The light around the sun, from 0 to 1 and back. It rests at 0. */
    private float swell;

    private ValueAnimator beat;

    public DayArc(Context context, AttributeSet attributes) {
        super(context, attributes);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        // The rows below say the same in words.
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** Only while somebody can see it, and never when the phone asks for less motion. */
    @Override
    public void onVisibilityAggregated(boolean isVisible) {
        super.onVisibilityAggregated(isVisible);
        if (beat != null) {
            beat.cancel();
            beat = null;
            swell = 0;
        }
        if (isVisible && ValueAnimator.areAnimatorsEnabled()) {
            beat = ValueAnimator.ofFloat(0, 1);
            beat.setDuration(BEAT_MILLIS);
            beat.setInterpolator(null);
            beat.setRepeatCount(ValueAnimator.INFINITE);
            beat.addUpdateListener(frame -> {
                double turn = 2 * Math.PI * frame.getAnimatedFraction();
                swell = (float) (1 - Math.cos(turn)) / 2;
                if (times != null && isSunUp()) {
                    invalidate();
                }
            });
            beat.start();
        }
    }

    public void show(PrayerTimes times, LocalTime now, Prayer next, Moon moon) {
        this.times = times;
        this.now = minutes(now);
        this.next = next;
        this.moon = moon;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (times == null) {
            return;
        }
        int gold = getContext().getColor(R.color.anis_sky_accent);
        int white = getContext().getColor(R.color.anis_on_sky);
        int rest = getContext().getColor(R.color.anis_sky_line);
        int shown = Math.max(first(), Math.min(now, last()));

        line.setColor(rest);
        line.setStrokeWidth(dp);
        line.setPathEffect(dashes);
        canvas.drawLine(0, horizon(), getWidth(), horizon(), line);
        line.setPathEffect(null);
        line.setStrokeWidth(3 * dp);
        drawDay(canvas, last());
        line.setColor(white);
        drawDay(canvas, shown);

        line.setStrokeWidth(2 * dp);
        for (Prayer prayer : Prayer.values()) {
            int minute = minutes(times.of(prayer));
            boolean isNext = prayer == next;
            // Sunrise is the end of Fajr, not a prayer.
            float radius = prayer == Prayer.SUNRISE ? 2.5f : isNext ? 7 : 4.5f;
            boolean isOver = minute <= now;
            fill.setColor(isNext ? gold : isOver ? white : getContext().getColor(R.color.anis_sky));
            canvas.drawCircle(x(minute), y(minute), radius * dp, fill);
            if (!isNext && !isOver) {
                line.setColor(getContext().getColor(R.color.anis_on_sky_muted));
                canvas.drawCircle(x(minute), y(minute), radius * dp, line);
            }
        }

        if (isSunUp()) {
            drawSun(canvas, x(shown), y(shown));
            line.setColor(getContext().getColor(R.color.anis_on_sky_accent));
            drawArrow(canvas, shown, x(shown), y(shown), 0);
        } else {
            float above = y(shown) - MOON_ABOVE * dp; // On the line, it would hide a prayer.
            painter.draw(canvas, x(shown), above, MOON * dp, moon.phase(), rest, white);
            if (shown > first() && shown < last()) {
                line.setColor(white);
                drawArrow(canvas, shown, x(shown), above, ARROW_AHEAD * dp);
            }
        }
    }

    /** The line of the day, from its start to this minute. */
    private void drawDay(Canvas canvas, int end) {
        if (end == first()) {
            return;
        }
        path.rewind();
        path.moveTo(x(first()), y(first()));
        for (int minute = first() + STEP; minute < end; minute += STEP) {
            path.lineTo(x(minute), y(minute));
        }
        path.lineTo(x(end), y(end));
        canvas.drawPath(path, line);
    }

    /** The sun of home, in its own colour: gold is for the next prayer. */
    private void drawSun(Canvas canvas, float x, float y) {
        int sun = getContext().getColor(R.color.anis_sky_day_sun);
        fill.setColor(ColorUtils.setAlphaComponent(sun, GLOW_ALPHA));
        canvas.drawCircle(x, y, (SUN + 3 + 4 * swell) * dp, fill);
        fill.setColor(sun);
        canvas.drawCircle(x, y, SUN * dp, fill);
        line.setColor(sun);
        line.setStrokeWidth(3 * dp);
        for (int ray = 0; ray < RAYS; ray++) {
            double angle = 2 * Math.PI * ray / RAYS;
            float across = (float) Math.cos(angle) * dp;
            float down = (float) Math.sin(angle) * dp;
            canvas.drawLine(
                    x + (SUN + 4) * across,
                    y + (SUN + 4) * down,
                    x + (SUN + 8) * across,
                    y + (SUN + 8) * down,
                    line);
        }
    }

    /**
     * An arrow that points where the line goes after this minute. Without its tail, it looks like a
     * clock.
     */
    private void drawArrow(Canvas canvas, int minute, float x, float y, float ahead) {
        float across = x(minute + 1) - x(minute - 1);
        float down = y(minute + 1) - y(minute - 1);
        canvas.save();
        canvas.translate(x, y);
        canvas.rotate((float) Math.toDegrees(Math.atan2(down, across)));
        canvas.translate(ahead, 0);
        path.rewind();
        path.moveTo(-6 * dp, 0);
        path.lineTo(6 * dp, 0);
        path.moveTo(1.5f * dp, -4.5f * dp);
        path.lineTo(6 * dp, 0);
        path.lineTo(1.5f * dp, 4.5f * dp);
        line.setStrokeWidth(2.5f * dp);
        canvas.drawPath(path, line);
        canvas.restore();
    }

    private boolean isSunUp() {
        return now >= minutes(times.sunrise()) && now <= minutes(times.maghrib());
    }

    private static int minutes(LocalTime time) {
        return time.toSecondOfDay() / 60;
    }

    private int first() {
        return minutes(times.fajr()) - MARGIN;
    }

    private int last() {
        return minutes(times.isha()) + MARGIN;
    }

    private float horizon() {
        return getHeight() * HORIZON;
    }

    private float x(int minute) {
        float part = (float) (minute - first()) / (last() - first());
        float side = 18 * dp;
        float along = getLayoutDirection() == LAYOUT_DIRECTION_RTL ? 1 - part : part;
        return side + along * (getWidth() - 2 * side);
    }

    private float y(int minute) {
        double rise = minutes(times.sunrise());
        double set = minutes(times.maghrib());
        double height = Math.cos((minute - (rise + set) / 2) / (set - rise) * Math.PI);
        return (float) (horizon() - height * (horizon() - 24 * dp));
    }
}
