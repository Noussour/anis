package io.github.noussour.anis.ui.sky;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.widget.LinearLayout;
import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.appcompat.content.res.AppCompatResources;
import io.github.noussour.anis.R;

/**
 * The night sky behind its children: flat layers, no gradient. The town at the bottom has the
 * colour of the screen, so the scene flows into it.
 */
public final class NightScene extends LinearLayout {
    private static final int TOWN_HEIGHT = 112;
    private static final int STARS_HEIGHT = 200;
    private static final int HILLS_RISE = 20;

    /** A phone on its side is too low for the town, and has no empty sky for the stars. */
    private static final int LOWEST_SCREEN = 480;

    private final Drawable stars;
    private final Drawable hills;
    private final Drawable town;
    private final Drawable lights;

    public NightScene(Context context, AttributeSet attributes) {
        super(context, attributes);
        boolean low = getResources().getConfiguration().screenHeightDp < LOWEST_SCREEN;
        TypedArray values = context.obtainStyledAttributes(attributes, R.styleable.NightScene);
        boolean hasStars = values.getBoolean(R.styleable.NightScene_stars, true) && !low;
        boolean hasTown = values.getBoolean(R.styleable.NightScene_town, true) && !low;
        values.recycle();
        stars = hasStars ? layer(R.drawable.art_stars, 0) : null;
        hills = hasTown ? layer(R.drawable.art_hills, R.color.anis_sky_shape) : null;
        town = hasTown ? layer(R.drawable.art_town, R.color.anis_background) : null;
        lights = hasTown ? layer(R.drawable.art_town_lights, 0) : null;
        setOrientation(VERTICAL);
        setBackgroundColor(context.getColor(R.color.anis_sky));
        if (hasTown) {
            setPadding(
                    getPaddingLeft(),
                    getPaddingTop(),
                    getPaddingRight(),
                    getPaddingBottom() + pixels(TOWN_HEIGHT));
        }
    }

    private Drawable layer(@DrawableRes int art, @ColorRes int colour) {
        Drawable layer = AppCompatResources.getDrawable(getContext(), art).mutate();
        if (colour != 0) {
            layer.setTint(getContext().getColor(colour));
        }
        return layer;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (stars != null) {
            int height = pixels(STARS_HEIGHT);
            canvas.save();
            canvas.clipRect(0, 0, getWidth(), height);
            fill(stars, height, 0, canvas);
            canvas.restore();
        }
        if (town != null) {
            int height = pixels(TOWN_HEIGHT);
            fill(hills, height, getHeight() - pixels(HILLS_RISE), canvas);
            fill(town, height, getHeight(), canvas);
            fill(lights, height, getHeight(), canvas);
        }
    }

    /** Covers the width. The art stands on {@code bottom}, or hangs from the top when it is 0. */
    private void fill(Drawable art, int height, int bottom, Canvas canvas) {
        float ratio = (float) art.getIntrinsicWidth() / art.getIntrinsicHeight();
        int width = Math.max(getWidth(), Math.round(height * ratio));
        int tall = Math.round(width / ratio);
        int left = (getWidth() - width) / 2;
        int top = bottom == 0 ? 0 : bottom - tall;
        art.setBounds(left, top, left + width, top + tall);
        art.draw(canvas);
    }

    private int pixels(int dp) {
        return Math.round(
                TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics()));
    }
}
