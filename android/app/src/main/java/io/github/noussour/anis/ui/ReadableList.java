package io.github.noussour.anis.ui;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.widget.ListView;
import io.github.noussour.anis.R;

/**
 * A list whose rows stop growing at {@code android:maxWidth}. It still scrolls from edge to edge.
 */
public final class ReadableList extends ListView {
    private final int maxWidth;
    private final int side = getPaddingStart();

    public ReadableList(Context context, AttributeSet attributes) {
        super(context, attributes);
        TypedArray values = context.obtainStyledAttributes(attributes, R.styleable.ReadableList);
        maxWidth = values.getDimensionPixelSize(R.styleable.ReadableList_android_maxWidth, 0);
        values.recycle();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int spare = maxWidth == 0 ? 0 : MeasureSpec.getSize(widthSpec) - maxWidth;
        int padding = side + Math.max(0, spare / 2);
        if (padding != getPaddingStart()) {
            setPaddingRelative(padding, getPaddingTop(), padding, getPaddingBottom());
        }
        super.onMeasure(widthSpec, heightSpec);
    }

    /**
     * With a keyboard, a list looks for a row to select, and {@code setSelection} does nothing when
     * there is none. A text has no such row, so it behaves the same with and without a keyboard.
     */
    @Override
    public boolean isInTouchMode() {
        boolean text = getAdapter() != null && !getAdapter().areAllItemsEnabled();
        return text || super.isInTouchMode();
    }
}
