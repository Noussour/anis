package io.github.noussour.anis.ui.sky;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.view.View;
import io.github.noussour.anis.R;

/**
 * Behind a page that starts with a {@link NightScene}: the sky goes on behind the clock and the
 * battery, and everything below has the colour of the page.
 */
public final class SkyEdge extends Drawable {
    private final View page;
    private final Paint sky = new Paint();
    private final int below;

    public SkyEdge(View page) {
        this.page = page;
        sky.setColor(page.getContext().getColor(R.color.anis_sky));
        below = page.getContext().getColor(R.color.anis_background);
    }

    @Override
    public void draw(Canvas canvas) {
        canvas.drawColor(below);
        canvas.drawRect(0, 0, getBounds().width(), page.getPaddingTop(), sky);
    }

    @Override
    public void setAlpha(int alpha) {}

    @Override
    public void setColorFilter(ColorFilter filter) {}

    @Override
    public int getOpacity() {
        return PixelFormat.OPAQUE;
    }
}
