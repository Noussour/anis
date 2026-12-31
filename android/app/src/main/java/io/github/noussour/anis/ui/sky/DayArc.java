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
 * the day goes from right to left. A gold light beats around the next prayer.
 */
public final class DayArc extends View {
    /** Minutes shown before Fajr and after Isha. */
    private static final int MARGIN = 40;

    private static final int STEP = 6;
    private static final float HORIZON = 0.68f;
    private static final int GLOW_ALPHA = 77;
    private static final int HALO_ALPHA = 102;
    private static final int BEAT_MILLIS = 1200;

    /** The radius of the moon, and how far it stands above the line. */
    private static final int MOON = 9;

    private static final int MOON_ABOVE = 24;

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

    /** The light around the next prayer, from 0 to 1 and back. It rests at 0. */
    private float swell;

    private ValueAnimator beat;

    public DayArc(Context context, AttributeSet attributes) {
        super(context, attributes);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setColor(context.getColor(R.color.anis_sky_line));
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
                invalidate();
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
        path.rewind();
        for (int minute = first(); minute <= last(); minute += STEP) {
            if (path.isEmpty()) {
                path.moveTo(x(minute), y(minute));
            } else {
                path.lineTo(x(minute), y(minute));
            }
        }
        line.setStrokeWidth(3 * dp);
        line.setPathEffect(null);
        canvas.drawPath(path, line);
        line.setStrokeWidth(dp);
        line.setPathEffect(dashes);
        canvas.drawLine(0, horizon(), getWidth(), horizon(), line);

        int gold = getContext().getColor(R.color.anis_sky_accent);
        int white = getContext().getColor(R.color.anis_on_sky);
        int quiet = getContext().getColor(R.color.anis_on_sky_muted);
        for (Prayer prayer : Prayer.values()) {
            int minute = minutes(times.of(prayer));
            if (prayer == next) {
                fill.setColor(ColorUtils.setAlphaComponent(gold, HALO_ALPHA));
                canvas.drawCircle(x(minute), y(minute), (10 + 5 * swell) * dp, fill);
            }
            fill.setColor(prayer == next ? gold : quiet);
            // Sunrise is the end of Fajr, not a prayer.
            float radius = prayer == Prayer.SUNRISE ? 2.5f : prayer == next ? 6 : 4;
            canvas.drawCircle(x(minute), y(minute), radius * dp, fill);
        }

        int shown = Math.max(first(), Math.min(now, last()));
        if (now >= minutes(times.sunrise()) && now <= minutes(times.maghrib())) {
            fill.setColor(ColorUtils.setAlphaComponent(gold, GLOW_ALPHA));
            canvas.drawCircle(x(shown), y(shown), 23 * dp, fill);
            fill.setColor(gold);
            canvas.drawCircle(x(shown), y(shown), 15 * dp, fill);
        } else {
            painter.draw(
                    canvas,
                    x(shown),
                    y(shown) - MOON_ABOVE * dp, // On the line, it would hide a prayer.
                    MOON * dp,
                    moon.phase(),
                    getContext().getColor(R.color.anis_sky_line),
                    white);
        }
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
