package io.github.noussour.anis.ui;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import androidx.annotation.Nullable;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.ui.sky.NightScene;

/**
 * A list or a form. In a wide window it is a panel in front of the night, and a picture stands
 * beside it. The layout gives the picture, which is hidden elsewhere, then the list, and sometimes
 * a footer that goes under the picture.
 */
public final class SceneList extends LinearLayout {
    private final boolean beside;

    /** Holds the picture, null where the list has the whole window. */
    private ScrollView sky;

    private LayoutParams share;

    /** The list, null where it has the whole window. */
    private View panel;

    public SceneList(Context context, AttributeSet attributes) {
        super(context, attributes);
        TypedArray values = context.obtainStyledAttributes(attributes, R.styleable.SceneList);
        boolean hasDetail = values.getBoolean(R.styleable.SceneList_hasDetail, false);
        values.recycle();
        beside =
                Room.isWide(context)
                        && !(hasDetail && Room.hasListAndDetail(context, App.of(context).fold()));
        setOrientation(beside ? HORIZONTAL : VERTICAL);
        setBaselineAligned(false);
    }

    /** The picture is shown. Otherwise the list has the whole window. */
    public boolean isBeside() {
        return beside;
    }

    /** Without rows, a panel would be an empty sheet, so the sky has the whole window. */
    public void showPanel(boolean visible) {
        if (beside) {
            panel.setVisibility(visible ? VISIBLE : GONE);
        }
    }

    @Nullable
    static SceneList in(View view) {
        if (view instanceof SceneList itself) {
            return itself;
        }
        if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                SceneList inside = in(group.getChildAt(i));
                if (inside != null) {
                    return inside;
                }
            }
        }
        return null;
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        NightScene picture = (NightScene) getChildAt(0);
        View list = getChildAt(1);
        View footer = getChildAt(2);
        if (!beside) {
            picture.setVisibility(GONE);
            return;
        }
        View drawnInList = list.findViewById(R.id.upright_picture);
        if (drawnInList != null) {
            drawnInList.setVisibility(GONE);
        }
        removeAllViews();
        picture.joinWindow(true, 0);
        if (footer != null) {
            picture.addView(footer);
        }
        sky = new ScrollView(getContext());
        sky.setFillViewport(true);
        sky.addView(
                picture,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        share = new LayoutParams(0, LayoutParams.MATCH_PARENT, 1);
        addView(sky, share);
        panel = list;
        LayoutParams size = new LayoutParams(0, LayoutParams.MATCH_PARENT, 1);
        int margin = getResources().getDimensionPixelSize(R.dimen.space_3);
        size.setMargins(margin, margin, margin, margin);
        list.setBackgroundResource(R.drawable.bg_sheet);
        list.setClipToOutline(true);
        if (list instanceof FrameLayout) { // A form or a few rows: as high as its content.
            size.height = LayoutParams.WRAP_CONTENT;
            size.gravity = Gravity.CENTER_VERTICAL;
        }
        if (list instanceof ScrollView form) {
            form.setClipToPadding(false);
            form.setPadding(0, margin, 0, 0);
        }
        addView(list, size);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (!beside) {
            return;
        }
        Rect spine = Fold.upright(App.of(getContext()).fold());
        if (spine != null) {
            Fold.split(this, sky, spine);
        } else if (sky.getLayoutParams() != share) {
            post(() -> sky.setLayoutParams(share));
        }
    }
}
