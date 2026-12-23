package io.github.noussour.anis.ui;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.widget.LinearLayout;
import io.github.noussour.anis.R;

/**
 * A vertical column that stops growing at {@code android:maxWidth}, because long lines are hard to
 * follow and a button as wide as a tablet does not look like one. Its parent centres it.
 */
public final class Column extends LinearLayout {
    private final int maxWidth;

    public Column(Context context, AttributeSet attributes) {
        super(context, attributes);
        setOrientation(VERTICAL);
        TypedArray values = context.obtainStyledAttributes(attributes, R.styleable.Column);
        maxWidth =
                values.getDimensionPixelSize(
                        R.styleable.Column_android_maxWidth, Integer.MAX_VALUE);
        values.recycle();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = Math.min(MeasureSpec.getSize(widthSpec), maxWidth);
        super.onMeasure(
                MeasureSpec.makeMeasureSpec(width, MeasureSpec.getMode(widthSpec)), heightSpec);
    }
}
