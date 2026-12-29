package io.github.noussour.anis.ui.quran;

import android.content.Context;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import androidx.annotation.Nullable;
import io.github.noussour.anis.databinding.ActivityReaderBinding;
import io.github.noussour.anis.ui.Fold;
import io.github.noussour.anis.ui.LargeText;
import io.github.noussour.anis.ui.Screen;

/** The whole mushaf, one verse after the other. It opens where the ribbon is (FR-041). */
public class ReaderActivity extends Screen {
    private static final String VERSE = "verse";
    private static final String PLACE = "place";
    private static final String LISTENS = "listens";

    private ReaderPane reader;
    private View verses;
    private boolean listened;

    /** {@code verse} is 0 to continue where the reader stopped. */
    public static void open(Context from, int verse) {
        from.startActivity(new Intent(from, ReaderActivity.class).putExtra(VERSE, verse));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ActivityReaderBinding views = ActivityReaderBinding.inflate(getLayoutInflater());
        LargeText.stack(views.ribbonBar);
        show(views.getRoot(), views.toolbar);
        // The text scrolls through a fold from side to side, but no line may cross an upright one.
        Fold.keepInOneHalf(views.verses, () -> Fold.upright(fold()));
        Fold.keepInOneHalf(views.place, () -> Fold.upright(fold()));
        verses = views.verses;
        reader = new ReaderPane(this, views);
        if (savedInstanceState != null && savedInstanceState.getBoolean(LISTENS)) {
            reader.listen();
        }
        int asked = getIntent().getIntExtra(VERSE, 0);
        reader.open(savedInstanceState == null ? asked : savedInstanceState.getInt(PLACE, asked));
    }

    @Override
    protected void onFold(@Nullable Rect fold) {
        verses.requestLayout();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        return reader.turn(event) || super.dispatchKeyEvent(event);
    }

    /** What is on the screen replaces the verse of the intent, when the phone was turned. */
    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt(PLACE, reader.place());
        state.putBoolean(LISTENS, listened && isChangingConfigurations());
    }

    @Override
    protected void onPause() {
        super.onPause();
        reader.leave();
        listened = reader.isListening();
    }

    /** Nobody is heard while another app is shown. */
    @Override
    protected void onStop() {
        super.onStop();
        reader.stopListening();
    }

    /** AC-040-1. */
    @Override
    protected void onFailure(Exception e) {
        reader.hide();
        super.onFailure(e);
    }
}
