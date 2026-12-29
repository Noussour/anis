package io.github.noussour.anis.ui.sky;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import androidx.annotation.ColorRes;
import androidx.core.graphics.ColorUtils;
import io.github.noussour.anis.R;
import io.github.noussour.anis.domain.SkyHour;
import io.github.noussour.anis.ui.Room;

/**
 * The night sky behind its children: flat layers, no gradient. The town at the bottom has the
 * colour of the screen, so the scene flows into it. In a wide window, the children stand in the sky
 * of the {@link WideScene} behind them instead.
 */
public final class NightScene extends LinearLayout {
    /** Part of the height of the town. */
    static final float HILLS_RISE = 0.18f;

    /** The light over the hills is the same hills, this much higher. */
    static final float GLOW_RISE = 0.36f;

    /** The art grows with the window up to these heights in dp, then repeats beside itself. */
    private static final int TOWN_LOWEST = 112;

    private static final int TOWN_HIGHEST = 176;
    private static final int STARS_LOWEST = 200;
    private static final int STARS_HIGHEST = 240;

    private final Scenery stars;
    private final Scenery town;
    private final boolean hasTown;
    private SkyLook look = SkyLook.NIGHT;
    private Scenery glow;
    private Scenery hills;
    private Scenery lights;

    /** Behind the lights while they go on or off, or null. */
    private Scenery windows;

    private final boolean low;
    private final Rect space =
            new Rect(getPaddingLeft(), getPaddingTop(), getPaddingRight(), getPaddingBottom());
    // Reused by each drawing.
    private final Rect room = new Rect();
    private final Rect place = new Rect();
    private boolean isWide;

    /** Height that a wide town and the bars of the system take from the children. */
    private int taken;

    public NightScene(Context context, AttributeSet attributes) {
        super(context, attributes);
        // A phone on its side is too low for a town between two parts.
        low = Room.isLow(context);
        TypedArray values = context.obtainStyledAttributes(attributes, R.styleable.NightScene);
        boolean hasStars = values.getBoolean(R.styleable.NightScene_stars, true);
        hasTown = values.getBoolean(R.styleable.NightScene_town, true) && !low;
        values.recycle();
        stars = hasStars ? new Scenery(context, R.drawable.art_stars, 0) : null;
        town = hasTown ? new Scenery(context, R.drawable.art_town, R.color.anis_background) : null;
        setOrientation(VERTICAL);
        setWillNotDraw(false); // Also without a background.
        paint();
    }

    /** Night until this is called. */
    public void show(SkyHour hour) {
        look = SkyLook.of(hour);
        paint();
    }

    /**
     * Between two skies, for a movement that the finger leads. {@code part} goes from 0, the first
     * one, to 1. It paints the layers that {@link #show} created.
     */
    public void blend(SkyHour from, SkyHour to, float part) {
        SkyLook one = SkyLook.of(from);
        SkyLook two = SkyLook.of(to);
        if (hasTown) {
            int shape = mix(one.shape(), two.shape(), part);
            hills.tint(shape);
            if (glow == null) {
                glow = new Scenery(getContext(), R.drawable.art_hills, look.sky());
            }
            // A sky without a glow has it in its own colour, where nobody sees it.
            glow.tint(
                    mix(
                            one.glow() == 0 ? one.sky() : one.glow(),
                            two.glow() == 0 ? two.sky() : two.glow(),
                            part));
            if (windows == null) {
                windows = new Scenery(getContext(), R.drawable.art_town_lights, look.shape());
                lights = new Scenery(getContext(), R.drawable.art_town_lights, 0);
            }
            windows.tint(shape);
            lights.fade((one.isLit() ? 1 - part : 0) + (two.isLit() ? part : 0));
        }
        if (stars != null) {
            stars.fade(one.stars() + (two.stars() - one.stars()) * part);
        }
        if (!isWide) {
            setBackgroundColor(mix(one.sky(), two.sky(), part));
        }
        invalidate();
    }

    private int mix(@ColorRes int one, @ColorRes int two, float part) {
        Context context = getContext();
        return ColorUtils.blendARGB(context.getColor(one), context.getColor(two), part);
    }

    private void paint() {
        Context context = getContext();
        windows = null;
        if (hasTown) {
            hills = new Scenery(context, R.drawable.art_hills, look.shape());
            glow =
                    look.glow() == 0
                            ? null
                            : new Scenery(context, R.drawable.art_hills, look.glow());
            // By day, the windows show the hills behind them.
            lights =
                    new Scenery(
                            context, R.drawable.art_town_lights, look.isLit() ? 0 : look.shape());
        }
        if (stars != null) {
            stars.fade(look.stars());
        }
        if (!isWide) {
            setBackgroundColor(context.getColor(look.sky()));
        }
        invalidate();
    }

    /** The children stand in the sky of the whole window, above its town and the bars. */
    public void joinWindow(boolean hasTown, int bars) {
        isWide = true;
        taken = bars + (hasTown ? WideScene.townHeight(getContext()) : 0);
        setBackground(null);
        requestLayout();
    }

    public void leaveWindow() {
        isWide = false;
        taken = 0;
        setBackgroundColor(getContext().getColor(look.sky()));
        requestLayout();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int edge = getResources().getDimensionPixelSize(R.dimen.space_2);
        int top = isWide ? Math.min(space.top, edge) : space.top;
        int bottom = isWide ? Math.min(space.bottom, edge) + taken : space.bottom;
        if (town != null && !isWide) {
            bottom += height(town, MeasureSpec.getSize(widthSpec), TOWN_LOWEST, TOWN_HIGHEST);
        }
        if (top != getPaddingTop() || bottom != getPaddingBottom()) {
            setPadding(space.left, top, space.right, bottom);
        }
        super.onMeasure(widthSpec, heightSpec);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        room.set(0, 0, getWidth(), getHeight());
        if (stars != null && (isWide || !low)) {
            // They end with the picture, so the edge of the window cuts them and never the sky.
            int end = endOfPicture();
            int height = Math.max(end, height(stars, getWidth(), STARS_LOWEST, STARS_HIGHEST));
            stars.draw(canvas, room, end - height, height);
        }
        if (town != null && !isWide) {
            int height = height(town, getWidth(), TOWN_LOWEST, TOWN_HIGHEST);
            int top = getHeight() - height;
            if (glow != null) {
                glow.draw(canvas, room, top - Math.round(height * GLOW_RISE), height);
            }
            hills.draw(canvas, room, top - Math.round(height * HILLS_RISE), height);
            town.draw(canvas, room, top, height);
            if (windows != null) {
                windows.draw(canvas, room, top, height);
            }
            lights.draw(canvas, room, top, height);
        }
    }

    /** The words are under the moon or the drawing, so no star is lower than it. */
    private int endOfPicture() {
        View picture = findPicture(this);
        if (picture == null) {
            return 0;
        }
        place.set(0, 0, picture.getWidth(), picture.getHeight());
        offsetDescendantRectToMyCoords(picture, place);
        return place.bottom;
    }

    private static View findPicture(ViewGroup group) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            View picture =
                    child instanceof MoonView || child instanceof ImageView
                            ? child
                            : child instanceof ViewGroup inside ? findPicture(inside) : null;
            if (picture != null) {
                return picture;
            }
        }
        return null;
    }

    /** Height at which the art covers this width, between two limits in dp. */
    private int height(Scenery art, int width, int lowest, int highest) {
        return Math.max(
                Scenery.pixels(getContext(), lowest),
                Math.min(art.covering(width), Scenery.pixels(getContext(), highest)));
    }
}
