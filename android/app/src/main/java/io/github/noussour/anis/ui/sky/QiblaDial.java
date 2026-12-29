package io.github.noussour.anis.ui.sky;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.content.res.ResourcesCompat;
import io.github.noussour.anis.R;

/**
 * The ring turns with the phone. The Kaaba sits on it, at its direction from true north, and
 * reaches the mark at the top when the person faces it. The band around it is as wide as the error
 * of the compass.
 */
public final class QiblaDial extends View {
    private static final int LARGEST = 340;
    private static final int TICKS = 36;

    /** The dial covers most of the way to a new reading in this time, so it glides between them. */
    private static final float GLIDE_MILLIS = 120;

    /** Closer than this, in degrees, it has arrived. */
    private static final float CLOSE = 0.05f;

    private final float dp = getResources().getDisplayMetrics().density;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint letter = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Drawable arch;
    private final Drawable kaaba;
    private float bearing;
    private boolean aligned;

    // Where the ring and the band go, and where they are now.
    private float heading;
    private float error;
    private float shownHeading;
    private float shownError;
    private boolean started;
    private long lastFrame;

    public QiblaDial(Context context, AttributeSet attributes) {
        super(context, attributes);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        letter.setTextAlign(Paint.Align.CENTER);
        letter.setTextSize(16 * dp);
        letter.setColor(context.getColor(R.color.anis_on_sky_muted));
        letter.setTypeface(ResourcesCompat.getFont(context, R.font.readex_pro_medium));
        arch = AppCompatResources.getDrawable(context, R.drawable.bg_arch).mutate();
        kaaba = AppCompatResources.getDrawable(context, R.drawable.ic_kaaba).mutate();
        // The words below say the same.
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** Both in degrees from true north. */
    public void show(double bearing, double heading, boolean aligned) {
        this.bearing = (float) bearing;
        this.heading = (float) heading;
        this.aligned = aligned;
        if (!started || !ValueAnimator.areAnimatorsEnabled()) {
            arrive();
        }
        started = true;
        invalidate();
    }

    /** How wrong the compass may be, in degrees, or 0 when nobody knows. */
    public void setError(double error) {
        this.error = (float) Math.min(error, 180);
    }

    private void arrive() {
        shownHeading = heading;
        shownError = error;
        lastFrame = 0;
    }

    /** Moves the ring by the short way, for the time since the last frame. */
    private void glide() {
        float turn = (float) Math.IEEEremainder(heading - shownHeading, 360);
        if (Math.abs(turn) < CLOSE && Math.abs(error - shownError) < CLOSE) {
            arrive();
            return;
        }
        long now = SystemClock.uptimeMillis();
        if (lastFrame > 0) {
            float part = 1 - (float) Math.exp((lastFrame - now) / GLIDE_MILLIS);
            shownHeading += turn * part;
            shownError += (error - shownError) * part;
        }
        lastFrame = now;
        postInvalidateOnAnimation();
    }

    @Override
    protected void onMeasure(int width, int height) {
        int side = Math.min(MeasureSpec.getSize(width), Math.round(LARGEST * dp));
        if (MeasureSpec.getMode(height) != MeasureSpec.UNSPECIFIED) {
            side = Math.min(side, MeasureSpec.getSize(height));
        }
        setMeasuredDimension(side, side);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        glide();
        int gold = getContext().getColor(R.color.anis_sky_accent);
        int white = getContext().getColor(R.color.anis_on_sky);
        int dim = getContext().getColor(R.color.anis_sky_line);
        int shape = getContext().getColor(R.color.anis_sky_shape);
        float side = getWidth();
        float middle = side / 2;
        float radius = middle - 34 * dp;

        line.setColor(aligned ? gold : white);
        line.setStrokeWidth(5 * dp);
        float edge = 3 * dp;
        canvas.drawArc(edge, edge, side - edge, side - edge, -101, 22, false, line);

        arch.setTint(aligned ? gold : shape);
        arch.setBounds(
                Math.round(middle - side * 0.12f),
                Math.round(middle - side * 0.16f),
                Math.round(middle + side * 0.12f),
                Math.round(middle + side * 0.16f));
        arch.draw(canvas);

        canvas.save();
        canvas.rotate(-shownHeading, middle, middle);
        line.setColor(dim);
        line.setStrokeWidth(2 * dp);
        canvas.drawCircle(middle, middle, radius, line);
        for (int tick = 0; tick < TICKS; tick++) {
            float length = (tick % 9 == 0 ? 16 : 8) * dp;
            float from = middle - radius + 6 * dp;
            canvas.drawLine(middle, from, middle, from + length, line);
            canvas.rotate(360f / TICKS, middle, middle);
        }
        float north = middle - radius + 40 * dp;
        canvas.save();
        canvas.rotate(shownHeading, middle, north);
        canvas.drawText(
                getContext().getString(R.string.qibla_north), middle, north + 6 * dp, letter);
        canvas.restore();

        canvas.rotate(bearing, middle, middle);
        float top = middle - radius;
        if (shownError > 0) {
            line.setColor(gold);
            line.setStrokeWidth(6 * dp);
            canvas.drawArc(
                    middle - radius,
                    top,
                    middle + radius,
                    middle + radius,
                    -90 - shownError,
                    2 * shownError,
                    false,
                    line);
        }
        fill.setColor(gold);
        canvas.drawCircle(middle, top, 30 * dp, fill);
        canvas.rotate(shownHeading - bearing, middle, top);
        int half = Math.round(17 * dp);
        kaaba.setTint(getContext().getColor(R.color.anis_on_sky_accent));
        kaaba.setBounds(
                Math.round(middle) - half,
                Math.round(top) - half,
                Math.round(middle) + half,
                Math.round(top) + half);
        kaaba.draw(canvas);
        canvas.restore();
    }
}
