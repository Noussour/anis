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
import io.github.noussour.anis.ui.Screen;

/** The whole mushaf, one verse after the other. It opens at the last place read (FR-041). */
public class ReaderActivity extends Screen {
    private static final String VERSE = "verse";
    private static final String OPENED = "opened";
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
        show(views.getRoot(), views.toolbar);
        // The text scrolls through a fold from side to side, but no line may cross an upright one.
        Fold.keepInOneHalf(views.verses, () -> Fold.upright(fold()));
        verses = views.verses;
        reader = new ReaderPane(this, views);
        boolean opened = savedInstanceState != null && savedInstanceState.getBoolean(OPENED);
        if (savedInstanceState != null && savedInstanceState.getBoolean(LISTENS)) {
            reader.listen();
        }
        reader.open(opened ? 0 : getIntent().getIntExtra(VERSE, 0));
    }

    @Override
    protected void onFold(@Nullable Rect fold) {
        verses.requestLayout();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        return reader.turn(event) || super.dispatchKeyEvent(event);
    }

    /** Once the text was shown, the saved place replaces the verse of the intent. */
    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean(OPENED, reader.isOpen());
        state.putBoolean(LISTENS, listened && isChangingConfigurations());
    }

    @Override
    protected void onPause() {
        super.onPause();
        reader.savePlace();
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
