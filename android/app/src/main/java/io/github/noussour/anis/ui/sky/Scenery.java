package io.github.noussour.anis.ui.sky;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import androidx.annotation.ColorInt;
import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.appcompat.content.res.AppCompatResources;

/** One flat layer of a night scene. It is never stretched. */
final class Scenery {
    private final Drawable art;

    /** {@code colour} is 0 for a drawing with its own colours. */
    Scenery(Context context, @DrawableRes int art, @ColorRes int colour) {
        this.art = AppCompatResources.getDrawable(context, art).mutate();
        if (colour != 0) {
            this.art.setTint(context.getColor(colour));
        }
    }

    void tint(@ColorInt int colour) {
        art.setTint(colour);
    }

    /** {@code strength} goes from 0 to 1. */
    void fade(float strength) {
        art.setAlpha(Math.round(255 * strength));
    }

    /** Height at which the drawing covers {@code width}. */
    int covering(int width) {
        return Math.round(width / ratio());
    }

    /** Draws it in the middle, then mirrored on both sides until the width is covered. */
    void draw(Canvas canvas, Rect room, int top, int height) {
        int width = Math.round(height * ratio());
        int middle = room.left + (room.width() - width) / 2;
        int copies = Math.max(0, (middle - room.left + width - 1) / width);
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

    private float ratio() {
        return (float) art.getIntrinsicWidth() / art.getIntrinsicHeight();
    }

    static int pixels(Context context, float dp) {
        return Math.round(
                TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_DIP,
                        dp,
                        context.getResources().getDisplayMetrics()));
    }
}
