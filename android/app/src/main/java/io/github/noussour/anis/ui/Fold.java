package io.github.noussour.anis.ui;

import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import androidx.annotation.Nullable;
import androidx.window.layout.DisplayFeature;
import androidx.window.layout.FoldingFeature;
import androidx.window.layout.WindowLayoutInfo;
import java.util.function.Supplier;

/**
 * The line where a folding phone is folded now. Nothing to read or to touch is put on it. A fold is
 * a rectangle in the window, null when the screen is flat. It can have no thickness.
 */
public final class Fold {
    private Fold() {}

    /** The fold of a half open phone, or the hinge between two screens. */
    @Nullable
    static Rect in(WindowLayoutInfo window) {
        for (DisplayFeature feature : window.getDisplayFeatures()) {
            if (feature instanceof FoldingFeature fold && fold.isSeparating()) {
                return fold.getBounds();
            }
        }
        return null;
    }

    /** The fold when it goes from top to bottom, like the spine of a book. */
    @Nullable
    public static Rect upright(@Nullable Rect fold) {
        return fold == null || fold.width() > fold.height() ? null : fold;
    }

    /** Ends {@code first} where the fold starts, and starts what follows it where the fold ends. */
    static void split(LinearLayout parts, View first, Rect fold) {
        Rect room = room(parts);
        LinearLayout.LayoutParams now = (LinearLayout.LayoutParams) first.getLayoutParams();
        LinearLayout.LayoutParams wanted = new LinearLayout.LayoutParams(now);
        wanted.weight = 0;
        if (upright(fold) == null) {
            wanted.height = fold.top - room.top;
            wanted.bottomMargin = fold.height();
        } else {
            boolean rightToLeft = parts.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
            // The same gap at the fold as at the edge of the window.
            int gap = rightToLeft ? now.rightMargin : now.leftMargin;
            int side = rightToLeft ? room.right - fold.right : fold.left - room.left;
            wanted.width = side - 2 * gap;
            if (rightToLeft) {
                wanted.leftMargin = gap + fold.width();
            } else {
                wanted.rightMargin = gap + fold.width();
            }
        }
        boolean inside = room.contains(fold.centerX(), fold.centerY());
        boolean same =
                wanted.width == now.width
                        && wanted.height == now.height
                        && wanted.leftMargin == now.leftMargin
                        && wanted.rightMargin == now.rightMargin;
        if (inside && !same) {
            parts.post(() -> first.setLayoutParams(wanted));
        }
    }

    /**
     * Keeps a Quran text in one half of a folded screen: the upper one, or the right one, where its
     * lines start.
     */
    public static void keepInOneHalf(View text, Supplier<Rect> fold) {
        ViewGroup.MarginLayoutParams start = (ViewGroup.MarginLayoutParams) text.getLayoutParams();
        int left = start.leftMargin;
        int bottom = start.bottomMargin;
        View parent = (View) text.getParent();
        parent.addOnLayoutChangeListener((view, l, t, r, b, oldL, oldT, oldR, oldB) -> {
            Rect line = fold.get();
            Rect room = room(parent);
            boolean upright = upright(line) != null;
            int fromLeft = upright ? Math.max(left, line.right - room.left) : left;
            int fromBottom =
                    line == null || upright ? bottom : Math.max(bottom, room.bottom - line.top);
            ViewGroup.MarginLayoutParams now =
                    (ViewGroup.MarginLayoutParams) text.getLayoutParams();
            if (now.leftMargin != fromLeft || now.bottomMargin != fromBottom) {
                parent.post(() -> {
                    now.leftMargin = fromLeft;
                    now.bottomMargin = fromBottom;
                    text.setLayoutParams(now);
                });
            }
        });
    }

    /** What a view leaves to its children, in the window. */
    public static Rect room(View view) {
        int[] at = new int[2];
        view.getLocationInWindow(at);
        return new Rect(
                at[0] + view.getPaddingLeft(),
                at[1] + view.getPaddingTop(),
                at[0] + view.getWidth() - view.getPaddingRight(),
                at[1] + view.getHeight() - view.getPaddingBottom());
    }
}
