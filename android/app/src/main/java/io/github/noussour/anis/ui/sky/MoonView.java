package io.github.noussour.anis.ui.sky;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;
import androidx.core.graphics.ColorUtils;
import io.github.noussour.anis.R;
import io.github.noussour.anis.domain.Moon;
import io.github.noussour.anis.domain.SkyHour;

/** The moon of one evening, or the sun in a day sky. */
public final class MoonView extends View {
    /** Centre and width of each sea, as parts of the moon. */
    private static final float[][] SEAS = {
        {0.62f, 0.34f, 0.17f}, {0.42f, 0.62f, 0.22f}, {0.70f, 0.68f, 0.11f}
    };

    private static final int SEA_ALPHA = 56;

    private final MoonPainter painter = new MoonPainter();
    private final Paint sea = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sun = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final boolean seas;
    private double phase;
    private SkyLook look = SkyLook.NIGHT;

    public MoonView(Context context, AttributeSet attributes) {
        super(context, attributes);
        TypedArray values = context.obtainStyledAttributes(attributes, R.styleable.MoonView);
        seas = values.getBoolean(R.styleable.MoonView_seas, false);
        phase = values.getFloat(R.styleable.MoonView_phase, 0);
        values.recycle();
        sea.setColor(
                ColorUtils.setAlphaComponent(context.getColor(R.color.anis_sky_line), SEA_ALPHA));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    public void show(Moon moon) {
        phase = moon.phase();
        invalidate();
    }

    /** Night until this is called. */
    public void show(SkyHour hour) {
        look = SkyLook.of(hour);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float side = Math.min(getWidth(), getHeight());
        if (look.hasSun()) {
            sun.setColor(getContext().getColor(R.color.anis_sky_day_sun));
            canvas.drawCircle(side / 2, side / 2, side / 2, sun);
            return;
        }
        painter.draw(
                canvas,
                side / 2,
                side / 2,
                side / 2,
                phase,
                getContext().getColor(look.line()),
                getContext().getColor(R.color.anis_on_sky));
        if (seas) {
            for (float[] place : SEAS) {
                canvas.drawCircle(side * place[0], side * place[1], side * place[2] / 2, sea);
            }
        }
    }
}
