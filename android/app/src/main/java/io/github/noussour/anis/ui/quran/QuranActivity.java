package io.github.noussour.anis.ui.quran;

import android.content.Context;
import android.content.Intent;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.AdapterView;
import androidx.annotation.Nullable;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.MushafIndex;
import io.github.noussour.anis.data.Surah;
import io.github.noussour.anis.data.Verse;
import io.github.noussour.anis.databinding.ActivityQuranBinding;
import io.github.noussour.anis.databinding.ActivityReaderBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.domain.KhatmaForm;
import io.github.noussour.anis.ui.Fields;
import io.github.noussour.anis.ui.Fold;
import io.github.noussour.anis.ui.Room;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.Words;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** The surahs of the mushaf, and the search in names and verses. */
public class QuranActivity extends Screen {
    private static final String SEARCH = "search";
    private static final String OPENED = "opened";

    /** Enough to scroll through. A longer query finds fewer verses. */
    private static final int VERSES_SHOWN = 200;

    private ActivityQuranBinding views;
    private boolean ready;

    /** The text beside the list, null in a window that has no room for both. */
    private ReaderPane beside;

    /** Where the phone is folded like a book, null when it is flat. */
    private Rect spine;

    /** Something was opened beside the list. */
    private boolean opened;

    private record Found(List<Object> rows, Typeface font) {}

    /** Opens the screen with the keyboard ready. */
    public static void openSearch(Context from) {
        from.startActivity(new Intent(from, QuranActivity.class).putExtra(SEARCH, true));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityQuranBinding.inflate(getLayoutInflater());
        showSection(views.getRoot(), R.id.section_quran);
        opened = savedInstanceState != null && savedInstanceState.getBoolean(OPENED);
        spine = Fold.upright(app.fold());
        if (Room.hasListAndDetail(this, spine)) {
            Context part = Room.putBeside(views.list, views.detail, spine);
            ActivityReaderBinding reader =
                    ActivityReaderBinding.inflate(LayoutInflater.from(part), views.detail, true);
            reader.toolbar.setNavigationIcon(null);
            beside = new ReaderPane(this, reader);
            beside.open(0);
        } else if (opened) { // The window became narrow. What was being read stays.
            ReaderActivity.open(this, 0);
            opened = false;
        }
        views.results.setOnItemClickListener(this::open);
        views.title.setVisibility(Room.isLow(this) ? View.GONE : View.VISIBLE);
        views.search.addTextChangedListener(
                new TextWatcher() {
                    @Override
                    public void beforeTextChanged(CharSequence text, int a, int b, int c) {}

                    @Override
                    public void onTextChanged(CharSequence text, int a, int b, int c) {}

                    @Override
                    public void afterTextChanged(Editable text) {
                        refresh();
                    }
                });
        if (savedInstanceState == null && getIntent().getBooleanExtra(SEARCH, false)) {
            views.search.requestFocus();
            getWindow()
                    .setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        }
    }

    /** The columns of a list are made for one fold, so another one makes them again. */
    @Override
    protected void onFold(@Nullable Rect fold) {
        if (!Objects.equals(Fold.upright(fold), spine)) {
            recreate();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (beside != null) {
            beside.savePlace();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean(OPENED, opened);
    }

    /** Searches run one after the other, so the last answer is always the last question. */
    private void refresh() {
        String query = Fields.text(views.search).trim();
        load(() -> new Found(find(query), QuranFont.get(this)), found -> show(found, query));
    }

    private List<Object> find(String query) throws Exception {
        MushafIndex index = app.quran().index();
        Words words = new Words(this);
        List<Object> rows = new ArrayList<>();
        if (query.isEmpty()) {
            Account account = app.accounts().current();
            int last = app.settings().readingVerse(account == null ? 0 : account.id());
            if (last > 0 && last <= index.verses()) {
                rows.add(
                        new QuranAdapter.Place(
                                last,
                                getString(R.string.quran_continue, words.place(index, last)),
                                R.drawable.ic_bookmark));
            }
            rows.addAll(index.surahs());
            return rows;
        }
        int page = KhatmaForm.number(query);
        if (page >= 1 && page <= index.pages()) {
            rows.add(
                    new QuranAdapter.Place(
                            app.quran().firstVerseOfPage(page),
                            getString(R.string.page, page),
                            R.drawable.ic_quran));
        }
        rows.addAll(index.search(query));
        int numbered = index.verseAt(query);
        if (numbered > 0) {
            rows.add(app.quran().verse(numbered));
            return rows;
        }
        rows.addAll(app.quran().search(query, VERSES_SHOWN));
        return rows;
    }

    private void show(Found found, String query) {
        // Returning from the reader keeps the place in the list.
        int top = ready && query.isEmpty() ? views.results.getFirstVisiblePosition() : 0;
        ready = query.isEmpty();
        views.results.setAdapter(new QuranAdapter(found.rows(), found.font()));
        views.results.setSelection(top);
        views.results.setVisibility(found.rows().isEmpty() ? View.GONE : View.VISIBLE);
        views.empty.setVisibility(found.rows().isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void open(AdapterView<?> list, View view, int position, long id) {
        Object row = list.getItemAtPosition(position);
        if (row instanceof Surah surah) {
            read(surah.firstVerse());
        } else if (row instanceof Verse verse) {
            read(verse.id());
        } else if (row instanceof QuranAdapter.Place place) {
            read(place.verse());
        }
    }

    private void read(int verse) {
        if (beside == null) {
            ReaderActivity.open(this, verse);
        } else {
            opened = true;
            beside.open(verse);
        }
    }

    /** AC-040-1. */
    @Override
    protected void onFailure(Exception e) {
        if (beside != null) {
            beside.hide();
        }
        views.results.setVisibility(View.GONE);
        views.empty.setVisibility(View.GONE);
        super.onFailure(e);
    }
}
