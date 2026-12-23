package io.github.noussour.anis.ui.sky;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/**
 * Draws the moon as it is seen in the evening from North Africa. It is a real object, so Arabic
 * does not mirror it.
 */
final class MoonPainter {
    /** The crescent leans: a growing moon is lit from the lower right, then from the lower left. */
    private static final double LEAN = Math.toRadians(35);

    private static final int STEP = 3;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path lit = new Path();

    /** {@code phase} is in degrees, see {@link io.github.noussour.anis.domain.Moon}. */
    void draw(Canvas canvas, float x, float y, float radius, double phase, int dark, int light) {
        paint.setColor(dark);
        canvas.drawCircle(x, y, radius, paint);
        boolean growing = phase < 180;
        double side = growing ? 1 : -1;
        double edge = side * Math.cos(Math.toRadians(phase));
        lit.rewind();
        for (int angle = -90; angle <= 90; angle += STEP) {
            point(x, y, radius, side, angle, side * LEAN);
        }
        for (int angle = 90; angle >= -90; angle -= STEP) {
            point(x, y, radius, edge, angle, side * LEAN);
        }
        lit.close();
        paint.setColor(light);
        canvas.drawPath(lit, paint);
    }

    private void point(float x, float y, float radius, double across, int degrees, double turn) {
        double angle = Math.toRadians(degrees);
        double px = across * Math.cos(angle);
        double py = Math.sin(angle);
        float toX = (float) (x + radius * (px * Math.cos(turn) - py * Math.sin(turn)));
        float toY = (float) (y + radius * (px * Math.sin(turn) + py * Math.cos(turn)));
        if (lit.isEmpty()) {
            lit.moveTo(toX, toY);
        } else {
            lit.lineTo(toX, toY);
        }
    }
}
