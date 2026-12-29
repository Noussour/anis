package io.github.noussour.anis.ui.welcome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;
import androidx.core.graphics.ColorUtils;
import io.github.noussour.anis.R;

/**
 * Where the person is among a few pages. The dot of the page is longer, not only another colour.
 */
public final class PageDots extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dot = getResources().getDimension(R.dimen.space_2);
    private int count = 1;
    private float position;

    public PageDots(Context context, AttributeSet attributes) {
        super(context, attributes);
    }

    void show(int count, float position) {
        this.count = count;
        this.position = position;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        super.onMeasure(
                widthSpec, MeasureSpec.makeMeasureSpec(Math.round(dot), MeasureSpec.EXACTLY));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        boolean rightToLeft = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        float all = count * dot + (count - 1) * dot + 2 * dot; // One is three dots long.
        float x = (getWidth() - all) / 2;
        for (int i = 0; i < count; i++) {
            int page = rightToLeft ? count - 1 - i : i;
            float here = Math.max(0, 1 - Math.abs(page - position));
            float width = dot * (1 + 2 * here);
            paint.setColor(
                    ColorUtils.blendARGB(
                            getContext().getColor(R.color.anis_outline_strong),
                            getContext().getColor(R.color.anis_primary),
                            here));
            canvas.drawRoundRect(x, 0, x + width, dot, dot / 2, dot / 2, paint);
            x += width + dot;
        }
    }
}
