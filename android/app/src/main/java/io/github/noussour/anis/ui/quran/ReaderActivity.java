package io.github.noussour.anis.ui.quran;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.AbsListView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.MushafIndex;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.data.Verse;
import io.github.noussour.anis.databinding.ActivityReaderBinding;
import io.github.noussour.anis.databinding.DialogSizeBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.ui.Fields;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.Words;
import java.util.List;

/** The whole mushaf, one verse after the other. It opens at the last place read (FR-041). */
public class ReaderActivity extends Screen {
    private static final String VERSE = "verse";
    private static final String OPENED = "opened";

    private ActivityReaderBinding views;
    private MushafIndex index;
    private long userId;
    private ReaderAdapter adapter;

    private record Text(long userId, MushafIndex index, List<Verse> verses, Typeface font) {}

    /** {@code verse} is 0 to continue where the reader stopped. */
    public static void open(Context from, int verse) {
        from.startActivity(new Intent(from, ReaderActivity.class).putExtra(VERSE, verse));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityReaderBinding.inflate(getLayoutInflater());
        show(views.getRoot(), views.toolbar);
        views.toolbar.setOnMenuItemClickListener(item -> {
            askForSize();
            return true;
        });
        boolean opened = savedInstanceState != null && savedInstanceState.getBoolean(OPENED);
        int asked = opened ? 0 : getIntent().getIntExtra(VERSE, 0);
        load(
                () -> {
                    Account account = app.accounts().current();
                    MushafIndex index = app.quran().index();
                    return new Text(
                            account == null ? 0 : account.id(),
                            index,
                            app.quran().between(0, index.verses()),
                            QuranFont.get(this));
                },
                text -> show(text, asked));
    }

    /** Once the text was shown, the saved place replaces the verse of the intent. */
    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean(OPENED, adapter != null);
    }

    private void show(Text text, int asked) {
        index = text.index();
        userId = text.userId();
        int first = asked > 0 ? asked : Math.max(app.settings().readingVerse(userId), 1);
        adapter =
                new ReaderAdapter(text.verses(), index, text.font(), app.settings().readingSize());
        views.loading.setVisibility(View.GONE);
        views.verses.setAdapter(adapter);
        views.verses.setSelection(adapter.positionOf(Math.min(first, index.verses())));
        views.verses.setOnScrollListener(
                new AbsListView.OnScrollListener() {
                    @Override
                    public void onScrollStateChanged(AbsListView list, int state) {}

                    @Override
                    public void onScroll(AbsListView list, int top, int visible, int total) {
                        showPlace(adapter.verseAt(top));
                    }
                });
    }

    private void showPlace(int verse) {
        Words words = new Words(this);
        views.toolbar.setTitle(words.surah(index.surahOf(verse)));
        views.toolbar.setSubtitle(getString(R.string.page, index.firstPageOf(verse)));
    }

    /** The system may close the app at any moment after this, so the place is saved here. */
    @Override
    protected void onPause() {
        super.onPause();
        if (adapter != null) {
            app.settings()
                    .setReadingVerse(
                            userId, adapter.verseAt(views.verses.getFirstVisiblePosition()));
        }
    }

    private void askForSize() {
        if (adapter == null) {
            return;
        }
        DialogSizeBinding form = DialogSizeBinding.inflate(getLayoutInflater());
        Fields.slide(
                form.size,
                Settings.READING_SIZE_MIN,
                Settings.READING_SIZE_MAX,
                app.settings().readingSize(),
                size -> {
                    int top = views.verses.getFirstVisiblePosition();
                    app.settings().setReadingSize(size);
                    adapter.setSize(size);
                    views.verses.setSelection(top);
                });
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.reader_size)
                .setView(form.getRoot())
                .setPositiveButton(R.string.close, null)
                .show();
    }

    /** AC-040-1. */
    @Override
    protected void onFailure(Exception e) {
        views.loading.setVisibility(View.GONE);
        views.verses.setVisibility(View.GONE);
        views.failure.getRoot().setVisibility(View.VISIBLE);
    }
}
