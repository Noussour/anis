package io.github.noussour.anis.ui.sky;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.appcompat.content.res.AppCompatResources;
import io.github.noussour.anis.R;
import io.github.noussour.anis.ui.Room;

/**
 * The night sky behind its children: flat layers, no gradient. The town at the bottom has the
 * colour of the screen, so the scene flows into it.
 */
public final class NightScene extends LinearLayout {
    /** The art grows with the window up to these heights in dp, then repeats beside itself. */
    private static final int TOWN_LOWEST = 112;

    private static final int TOWN_HIGHEST = 176;
    private static final int STARS_LOWEST = 200;
    private static final int STARS_HIGHEST = 240;

    /** Part of the height of the town. */
    private static final float HILLS_RISE = 0.18f;

    private final Drawable stars;
    private final Drawable hills;
    private final Drawable town;
    private final Drawable lights;
    private final Paint soil = new Paint();
    private final int space = getPaddingBottom();
    private int ground;

    public NightScene(Context context, AttributeSet attributes) {
        super(context, attributes);
        // A phone on its side is too low for the town, and has no empty sky for the stars.
        boolean low = Room.isLow(context);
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
        soil.setColor(context.getColor(R.color.anis_background));
    }

    /** Height under the town that the bars of the system cover. */
    public void setGround(int height) {
        ground = height;
        requestLayout();
        invalidate();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int bottom = space + ground;
        if (town != null) {
            bottom += height(town, MeasureSpec.getSize(widthSpec), TOWN_LOWEST, TOWN_HIGHEST);
        }
        if (bottom != getPaddingBottom()) {
            setPadding(getPaddingLeft(), getPaddingTop(), getPaddingRight(), bottom);
        }
        super.onMeasure(widthSpec, heightSpec);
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
            int height = height(stars, getWidth(), STARS_LOWEST, STARS_HIGHEST);
            canvas.save();
            canvas.clipRect(0, 0, getWidth(), Math.min(height, endOfMoon()));
            repeat(stars, height, 0, canvas);
            canvas.restore();
        }
        if (town != null) {
            int height = height(town, getWidth(), TOWN_LOWEST, TOWN_HIGHEST);
            int foot = getHeight() - ground;
            repeat(hills, height, foot - height - Math.round(height * HILLS_RISE), canvas);
            repeat(town, height, foot - height, canvas);
            repeat(lights, height, foot - height, canvas);
            canvas.drawRect(0, foot, getWidth(), getHeight(), soil);
        }
    }

    /** The words are under the moon, so no star is lower than it. */
    private int endOfMoon() {
        MoonView moon = findMoon(this);
        if (moon == null) {
            return getHeight();
        }
        Rect place = new Rect(0, 0, moon.getWidth(), moon.getHeight());
        offsetDescendantRectToMyCoords(moon, place);
        return place.bottom;
    }

    private static MoonView findMoon(ViewGroup group) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            MoonView moon =
                    child instanceof MoonView itself
                            ? itself
                            : child instanceof ViewGroup inside ? findMoon(inside) : null;
            if (moon != null) {
                return moon;
            }
        }
        return null;
    }

    /** Height at which the art covers this width, between two limits in dp. */
    private int height(Drawable art, int width, int lowest, int highest) {
        int covering = Math.round(width / ratio(art));
        return Math.max(pixels(lowest), Math.min(covering, pixels(highest)));
    }

    private static float ratio(Drawable art) {
        return (float) art.getIntrinsicWidth() / art.getIntrinsicHeight();
    }

    /** Draws the art in the middle, then mirrored on both sides until the width is covered. */
    private void repeat(Drawable art, int height, int top, Canvas canvas) {
        int width = Math.round(height * ratio(art));
        int middle = (getWidth() - width) / 2;
        int copies = Math.max(0, (middle + width - 1) / width);
        for (int i = -copies; i <= copies; i++) {
            int left = middle + i * width;
            canvas.save();
            if (i % 2 != 0) {
                canvas.scale(-1, 1, left + width / 2f, 0);
            }
            art.setBounds(left, top, left + width, top + height);
            art.draw(canvas);
            canvas.restore();
        }
    }

    private int pixels(int dp) {
        return Math.round(
                TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics()));
    }
}
