package io.github.noussour.anis.ui.sky;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.view.View;
import io.github.noussour.anis.R;
import io.github.noussour.anis.domain.SkyHour;

/**
 * The night behind a whole window whose parts are side by side: one sky, and one town from edge to
 * edge.
 */
public final class WideScene extends Drawable {
    /** Low enough to leave the sky to the content. */
    private static final float TOWN = 0.2f;

    private static final int TOWN_LOWEST = 64;
    private static final int TOWN_HIGHEST = 176;

    private final Context context;
    private final Scenery town;
    private Scenery glow;
    private Scenery hills;
    private Scenery lights;
    private final Paint sky = new Paint();
    private final Paint soil = new Paint();
    private final int height;
    private final boolean rightToLeft;
    private int ground;

    public WideScene(Context context, boolean hasTown) {
        this.context = context;
        town = new Scenery(context, R.drawable.art_town_wide, R.color.anis_sky_ground);
        soil.setColor(context.getColor(R.color.anis_sky_ground));
        height = hasTown ? townHeight(context) : 0;
        rightToLeft =
                context.getResources().getConfiguration().getLayoutDirection()
                        == View.LAYOUT_DIRECTION_RTL;
        show(SkyHour.NIGHT);
    }

    public void show(SkyHour hour) {
        SkyLook look = SkyLook.of(hour);
        sky.setColor(context.getColor(look.sky()));
        hills = new Scenery(context, R.drawable.art_hills, look.shape());
        glow = look.glow() == 0 ? null : new Scenery(context, R.drawable.art_hills, look.glow());
        lights =
                new Scenery(
                        context, R.drawable.art_town_wide_lights, look.isLit() ? 0 : look.shape());
        invalidateSelf();
    }

    /** The same everywhere in one window, so that nothing important stands on the town. */
    public static int townHeight(Context context) {
        float window = context.getResources().getConfiguration().screenHeightDp;
        return Scenery.pixels(
                context, Math.max(TOWN_LOWEST, Math.min(window * TOWN, TOWN_HIGHEST)));
    }

    /** Height under the town that the bars of the system cover. */
    public void setGround(int ground) {
        this.ground = ground;
        invalidateSelf();
    }

    @Override
    public void draw(Canvas canvas) {
        Rect room = getBounds();
        canvas.drawRect(room, sky);
        if (height == 0) {
            return;
        }
        int foot = room.bottom - ground;
        canvas.save();
        if (rightToLeft) { // The mosque is on the side of the first part, where nothing hides it.
            canvas.scale(-1, 1, room.exactCenterX(), 0);
        }
        if (glow != null) {
            glow.draw(
                    canvas,
                    room,
                    foot - height - Math.round(height * NightScene.GLOW_RISE),
                    height);
        }
        hills.draw(
                canvas, room, foot - height - Math.round(height * NightScene.HILLS_RISE), height);
        town.draw(canvas, room, foot - height, height);
        lights.draw(canvas, room, foot - height, height);
        canvas.restore();
        canvas.drawRect(room.left, foot, room.right, room.bottom, soil);
    }

    @Override
    public void setAlpha(int alpha) {}

    @Override
    public void setColorFilter(ColorFilter filter) {}

    @Override
    public int getOpacity() {
        return PixelFormat.OPAQUE;
    }
}
