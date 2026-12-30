package io.github.noussour.anis.ui.welcome;

import android.content.Context;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import io.github.noussour.anis.R;
import java.util.ArrayList;
import java.util.List;

/**
 * A page that always fits in its window, so that nobody has to scroll (AC-082-5). Where the room is
 * short, the picture becomes smaller first, then the words.
 */
public final class FittingPage extends LinearLayout {
    /** Sizes of the picture and of the words, as parts of the usual ones, in the order to try. */
    private static final float[][] SIZES = {
        {1, 1},
        {0.8f, 1},
        {0.6f, 1},
        {0.45f, 1},
        {0.45f, 0.9f},
        {0.45f, 0.8f},
        {0.3f, 0.7f},
        {0.3f, 0.6f},
        {0, 0.6f},
        {0, 0.5f},
        {0, 0.4f}
    };

    private record Picture(View view, int width, int height) {}

    private record Words(TextView view, float size) {}

    private final List<Picture> pictures = new ArrayList<>();
    private final List<Words> words = new ArrayList<>();
    private View frame;
    private int frameHeight;
    private int shown;

    public FittingPage(Context context, AttributeSet attributes) {
        super(context, attributes);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        frame = findViewById(R.id.picture);
        frameHeight = frame.getMinimumHeight();
        for (int id : new int[] {R.id.moon, R.id.art, R.id.arc}) {
            View view = findViewById(id);
            ViewGroup.LayoutParams size = view.getLayoutParams();
            pictures.add(new Picture(view, size.width, size.height));
        }
        for (int id : new int[] {R.id.title, R.id.body, R.id.prayer, R.id.left}) {
            TextView view = findViewById(id);
            words.add(new Words(view, view.getTextSize()));
        }
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int free = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        int room = MeasureSpec.getSize(heightSpec);
        for (int i = 0; i < SIZES.length; i++) {
            resize(i);
            super.onMeasure(widthSpec, free);
            if (MeasureSpec.getMode(heightSpec) == MeasureSpec.UNSPECIFIED
                    || getMeasuredHeight() <= room) {
                return;
            }
        }
        super.onMeasure(widthSpec, heightSpec);
    }

    private void resize(int step) {
        if (step == shown) {
            return;
        }
        shown = step;
        float part = SIZES[step][0];
        frame.setVisibility(part == 0 ? GONE : VISIBLE);
        frame.setMinimumHeight(Math.round(frameHeight * part));
        for (Picture picture : pictures) {
            ViewGroup.LayoutParams size = picture.view().getLayoutParams();
            size.width = picture.width() > 0 ? Math.round(picture.width() * part) : picture.width();
            size.height = Math.round(picture.height() * part);
            picture.view().setLayoutParams(size);
        }
        for (Words text : words) {
            text.view().setTextSize(TypedValue.COMPLEX_UNIT_PX, text.size() * SIZES[step][1]);
        }
    }
}
