package io.github.noussour.anis.ui;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.LinearLayout;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ViewTileBinding;

/** A picture in a circle with one or two words: the way to a tool, or a choice. */
public final class TileView extends LinearLayout {
    public TileView(Context context, AttributeSet attributes) {
        super(context, attributes);
        setOrientation(VERTICAL);
        ViewTileBinding views = ViewTileBinding.inflate(LayoutInflater.from(context), this);
        TypedArray values = context.obtainStyledAttributes(attributes, R.styleable.TileView);
        views.tileIcon.setImageResource(values.getResourceId(R.styleable.TileView_icon, 0));
        views.tileText.setText(values.getText(R.styleable.TileView_android_text));
        values.recycle();
        setFocusable(true);
        views.tileText.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        setContentDescription(views.tileText.getText());
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName(Button.class.getName());
        info.setSelected(isSelected());
    }
}
