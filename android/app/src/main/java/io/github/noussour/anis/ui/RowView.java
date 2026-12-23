package io.github.noussour.anis.ui;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.LinearLayout;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ViewRowBinding;

/** A line that opens a tool, with what the tool says now at its end. */
public final class RowView extends LinearLayout {
    private final ViewRowBinding views;

    public RowView(Context context, AttributeSet attributes) {
        super(context, attributes);
        views = ViewRowBinding.inflate(LayoutInflater.from(context), this);
        TypedArray values = context.obtainStyledAttributes(attributes, R.styleable.RowView);
        views.rowIcon.setImageResource(values.getResourceId(R.styleable.RowView_icon, 0));
        views.rowName.setText(values.getText(R.styleable.RowView_android_text));
        values.recycle();
        setGravity(Gravity.CENTER_VERTICAL);
        setMinimumHeight(getResources().getDimensionPixelSize(R.dimen.size_row));
        setFocusable(true);
        LargeText.stack(views.rowWords);
        setValue("");
    }

    public void setName(int text) {
        views.rowName.setText(text);
    }

    /** An empty value leaves its place to the name. */
    public void setValue(CharSequence value) {
        views.rowValue.setText(value);
        views.rowValue.setVisibility(value.length() == 0 ? GONE : VISIBLE);
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName(Button.class.getName());
    }
}
