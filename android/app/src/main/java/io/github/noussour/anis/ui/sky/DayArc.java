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
import android.view.animation.DecelerateInterpolator;
import androidx.core.graphics.ColorUtils;
import io.github.noussour.anis.R;
import io.github.noussour.anis.domain.Moon;
import io.github.noussour.anis.domain.Prayer;
import io.github.noussour.anis.domain.PrayerTimes;
import java.time.LocalTime;

/**
 * The day as the path of the sun, which crosses the horizon at sunrise and at Maghrib. In Arabic
 * the day goes from right to left, so the line itself says where it goes: the part that is over is
 * bright and grows wider towards the sun, and the sun travels to its place when the screen opens.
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

    private static final int SUN = 12;

    /** How wide the line is where the day starts, and where it is now. */
    private static final float TRAIL_START = 1;

    private static final float TRAIL_END = 5;

    private static final int OPENING_MILLIS = 900;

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

    /** How far the sun has come on its way to this minute, from 0 to 1. It travels once. */
    private float way = 1;

    private ValueAnimator opening;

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
        if (!isVisible && opening != null) {
            opening.end();
        }
        if (isVisible && ValueAnimator.areAnimatorsEnabled()) {
            if (opening == null) {
                opening = ValueAnimator.ofFloat(0, 1);
                opening.setDuration(OPENING_MILLIS);
                opening.setInterpolator(new DecelerateInterpolator());
                opening.addUpdateListener(frame -> {
                    way = (float) frame.getAnimatedValue();
                    invalidate();
                });
                opening.start();
            }
            beat = ValueAnimator.ofFloat(0, 1);
            beat.setDuration(BEAT_MILLIS);
            beat.setInterpolator(null);
            beat.setRepeatCount(ValueAnimator.INFINITE);
            beat.addUpdateListener(frame -> {
                double turn = 2 * Math.PI * frame.getAnimatedFraction();
                swell = (float) (1 - Math.cos(turn)) / 2;
                if (times != null && isSunUp(shown())) {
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
        int white = getContext().getColor(R.color.anis_on_sky);
        int rest = getContext().getColor(R.color.anis_sky_line);
        int shown = shown();

        line.setColor(rest);
        line.setStrokeWidth(dp);
        line.setPathEffect(dashes);
        canvas.drawLine(0, horizon(), getWidth(), horizon(), line);
        line.setPathEffect(null);
        line.setStrokeWidth(2 * dp);
        drawRest(canvas, shown);
        line.setColor(white);
        drawTrail(canvas, shown);

        line.setStrokeWidth(2 * dp);
        for (Prayer prayer : Prayer.values()) {
            if (prayer == next) {
                continue;
            }
            int minute = minutes(times.of(prayer));
            // Sunrise is the end of Fajr, not a prayer.
            float radius = prayer == Prayer.SUNRISE ? 2.5f : 4.5f;
            boolean isOver = minute <= shown;
            fill.setColor(isOver ? white : getContext().getColor(R.color.anis_sky));
            canvas.drawCircle(x(minute), y(minute), radius * dp, fill);
            if (!isOver) {
                line.setColor(getContext().getColor(R.color.anis_on_sky_muted));
                canvas.drawCircle(x(minute), y(minute), radius * dp, line);
            }
        }

        if (isSunUp(shown)) {
            // The sun of home, in its own colour: gold is for the next prayer.
            int sun = getContext().getColor(R.color.anis_sky_day_sun);
            fill.setColor(ColorUtils.setAlphaComponent(sun, GLOW_ALPHA));
            canvas.drawCircle(x(shown), y(shown), (SUN + 5 + 4 * swell) * dp, fill);
            fill.setColor(sun);
            canvas.drawCircle(x(shown), y(shown), SUN * dp, fill);
        } else {
            float above = y(shown) - MOON_ABOVE * dp; // On the line, it would hide a prayer.
            painter.draw(canvas, x(shown), above, MOON * dp, moon.phase(), rest, white);
        }

        // In front, or the sun would hide it in the last minutes.
        if (next != null) {
            int minute = minutes(times.of(next));
            fill.setColor(getContext().getColor(R.color.anis_sky_accent));
            canvas.drawCircle(x(minute), y(minute), 7 * dp, fill);
        }
    }

    /** The part of the day still to come. */
    private void drawRest(Canvas canvas, int start) {
        path.rewind();
        path.moveTo(x(start), y(start));
        for (int minute = start + STEP; minute < last(); minute += STEP) {
            path.lineTo(x(minute), y(minute));
        }
        path.lineTo(x(last()), y(last()));
        canvas.drawPath(path, line);
    }

    /** The part that is over, like the tail of a comet: its wide end is now. */
    private void drawTrail(Canvas canvas, int end) {
        for (int minute = first(); minute < end; minute += STEP) {
            int to = Math.min(minute + STEP, end);
            float part = (float) (to - first()) / (end - first());
            line.setStrokeWidth((TRAIL_START + part * (TRAIL_END - TRAIL_START)) * dp);
            canvas.drawLine(x(minute), y(minute), x(to), y(to), line);
        }
    }

    /** The minute that is drawn: now, or a moment before it while the sun travels. */
    private int shown() {
        int end = Math.max(first(), Math.min(now, last()));
        return first() + Math.round(way * (end - first()));
    }

    private boolean isSunUp(int minute) {
        return minute >= minutes(times.sunrise()) && minute <= minutes(times.maghrib());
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
