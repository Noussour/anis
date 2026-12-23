package io.github.noussour.anis.ui;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import io.github.noussour.anis.R;

/** Columns of equal width, as many as fit. Larger text gives fewer columns, never cut words. */
public final class EvenGrid extends ViewGroup {
    private final int columnMinWidth;
    private final int gap;
    private final int rowGap;
    private final boolean fillRow;
    private final int maxColumns;
    private int columns = 1;

    public EvenGrid(Context context, AttributeSet attributes) {
        super(context, attributes);
        TypedArray values = context.obtainStyledAttributes(attributes, R.styleable.EvenGrid);
        columnMinWidth = values.getDimensionPixelSize(R.styleable.EvenGrid_columnMinWidth, 1);
        gap = values.getDimensionPixelSize(R.styleable.EvenGrid_gap, 0);
        rowGap = values.getDimensionPixelSize(R.styleable.EvenGrid_rowGap, 0);
        fillRow = values.getBoolean(R.styleable.EvenGrid_fillRow, false);
        maxColumns = values.getInt(R.styleable.EvenGrid_maxColumns, Integer.MAX_VALUE);
        values.recycle();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        int inside = width - getPaddingLeft() - getPaddingRight();
        int shown = 0;
        for (int i = 0; i < getChildCount(); i++) {
            shown += getChildAt(i).getVisibility() == GONE ? 0 : 1;
        }
        int fitting = Math.max(1, (inside + gap) / (narrowest() + gap));
        columns = Math.min(fitting, maxColumns);
        // One row has no other row to line up with, so it always fills the width.
        if (shown > 0 && (fillRow || shown <= columns)) {
            // Four tiles in two rows of two, not three and one.
            int rows = divideUp(shown, columns);
            columns = divideUp(shown, rows);
        }
        int cell = MeasureSpec.makeMeasureSpec(columnWidth(inside), MeasureSpec.EXACTLY);
        int height = getPaddingTop() + getPaddingBottom();
        int row = 0;
        int position = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) {
                continue;
            }
            child.measure(cell, getChildMeasureSpec(heightSpec, 0, child.getLayoutParams().height));
            if (position % columns == 0) {
                height += position == 0 ? 0 : row + rowGap;
                row = 0;
            }
            row = Math.max(row, child.getMeasuredHeight());
            position++;
        }
        setMeasuredDimension(width, resolveSize(height + row, heightSpec));
    }

    /** On a single line of words, no column is narrower than its longest word. */
    private int narrowest() {
        int widest = columnMinWidth;
        for (int i = 0; fillRow && i < getChildCount(); i++) {
            View child = getChildAt(i);
            child.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED);
            widest = Math.max(widest, child.getMeasuredWidth());
        }
        return widest;
    }

    private static int divideUp(int count, int parts) {
        return (count + parts - 1) / parts;
    }

    private int columnWidth(int inside) {
        return (inside - gap * (columns - 1)) / columns;
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        boolean rightToLeft = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        int width = columnWidth(right - left - getPaddingLeft() - getPaddingRight());
        int y = getPaddingTop();
        int row = 0;
        int position = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) {
                continue;
            }
            int column = position % columns;
            if (column == 0) {
                y += position == 0 ? 0 : row + rowGap;
                row = 0;
            }
            int x =
                    getPaddingLeft()
                            + (rightToLeft ? columns - 1 - column : column) * (width + gap);
            child.layout(x, y, x + width, y + child.getMeasuredHeight());
            row = Math.max(row, child.getMeasuredHeight());
            position++;
        }
    }

    @Override
    protected LayoutParams generateDefaultLayoutParams() {
        return new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
    }
}
