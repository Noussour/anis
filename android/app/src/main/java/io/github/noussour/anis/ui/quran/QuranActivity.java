package io.github.noussour.anis.ui.quran;

import android.content.Context;
import android.content.Intent;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Parcelable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.AdapterView;
import androidx.annotation.Nullable;
import androidx.core.os.BundleCompat;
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
    private static final String READ = "read";
    private static final String SHOWN = "shown";
    private static final String PLACE = "place";
    private static final String LISTENS = "listens";

    /** Enough to scroll through. A longer query finds fewer verses. */
    private static final int VERSES_SHOWN = 200;

    private ActivityQuranBinding views;

    /** The search that the list answers, null before the first answer. */
    private String shown;

    /** Where the list was before the screen was created again, null once it is back there. */
    private Parcelable place;

    /** The column beside the list, null in a window that has no room for both. */
    private Context part;

    /** The text beside the list, null in a window that has no room for both. */
    private ReaderPane beside;

    /** Where the phone is folded like a book, null when it is flat. */
    private Rect spine;

    private boolean listened;

    /** Something was opened beside the list. */
    private boolean opened;

    /** The verse to show beside the list, 0 for the one with the ribbon. */
    private int read;

    /** The last answer, and the same when the person left the screen. */
    private Reading reading;

    private Reading left;

    private record Found(
            List<Object> rows, Typeface font, Reading reading, @Nullable String stopped) {}

    /** What the reader depends on, and other screens can change. */
    private record Reading(long userId, int verse, int size) {}

    /** Opens the screen with the keyboard ready. */
    public static void openSearch(Context from) {
        from.startActivity(new Intent(from, QuranActivity.class).putExtra(SEARCH, true));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityQuranBinding.inflate(getLayoutInflater());
        showSection(views.getRoot(), R.id.section_quran);
        if (savedInstanceState != null) {
            opened = savedInstanceState.getBoolean(OPENED);
            read = savedInstanceState.getInt(READ);
            shown = savedInstanceState.getString(SHOWN);
            place = BundleCompat.getParcelable(savedInstanceState, PLACE, Parcelable.class);
        }
        spine = Fold.upright(app.fold());
        if (Room.hasListAndDetail(this, spine)) {
            part = Room.putBeside(views.list, views.detail, spine);
            readBeside();
            if (savedInstanceState != null && savedInstanceState.getBoolean(LISTENS)) {
                beside.listen();
            }
        } else if (opened) { // The window became narrow. What was being read stays.
            ReaderActivity.open(this, read);
            opened = false;
        }
        views.results.setOnItemClickListener(this::open);
        views.goOn.setOnClickListener(view -> read(0));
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

    /** Opens the text beside the list. */
    private void readBeside() {
        if (beside != null) {
            beside.stopListening();
        }
        views.detail.removeAllViews();
        ActivityReaderBinding reader =
                ActivityReaderBinding.inflate(LayoutInflater.from(part), views.detail, true);
        reader.toolbar.setNavigationIcon(null);
        beside = new ReaderPane(this, reader);
        beside.onRibbon(this::refresh);
        beside.open(read);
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
            beside.leave();
            read = beside.place();
            listened = beside.isListening();
        }
        left = reading == null ? null : reading(reading.userId());
    }

    /** Nobody is heard while another app is shown. */
    @Override
    protected void onStop() {
        super.onStop();
        if (beside != null) {
            beside.stopListening();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean(OPENED, opened);
        state.putInt(READ, read);
        state.putBoolean(LISTENS, listened && isChangingConfigurations());
        state.putString(SHOWN, shown);
        state.putParcelable(PLACE, place == null ? views.results.onSaveInstanceState() : place);
    }

    /** Searches run one after the other, so the last answer is always the last question. */
    private void refresh() {
        String query = Fields.text(views.search).trim();
        load(
                () -> {
                    Account account = app.accounts().current();
                    Reading now = reading(account == null ? 0 : account.id());
                    MushafIndex index = app.quran().index();
                    String stopped =
                            now.verse() > 0 && now.verse() <= index.verses()
                                    ? new Words(this).place(index, now.verse())
                                    : null;
                    return new Found(
                            find(query, now.verse(), stopped), QuranFont.get(this), now, stopped);
                },
                found -> show(found, query));
    }

    private Reading reading(long userId) {
        return new Reading(
                userId, app.settings().readingVerse(userId), app.settings().readingSize());
    }

    private List<Object> find(String query, int last, @Nullable String stopped) throws Exception {
        MushafIndex index = app.quran().index();
        List<Object> rows = new ArrayList<>();
        if (query.isEmpty()) {
            if (stopped != null && !views.list.isBeside()) {
                rows.add(new QuranAdapter.Place(last, stopped, R.drawable.ic_bookmark_on));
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
        // The same search again, after another screen for example, keeps the place in the list.
        if (!query.equals(shown)) {
            place = null;
        } else if (place == null) {
            place = views.results.onSaveInstanceState();
        }
        shown = query;
        views.results.setAdapter(new QuranAdapter(found.rows(), found.font()));
        if (place == null) {
            views.results.setSelection(0);
        } else {
            views.results.onRestoreInstanceState(place);
            place = null;
        }
        views.stopped.setText(found.stopped());
        views.stopped.setVisibility(found.stopped() == null ? View.GONE : View.VISIBLE);
        views.goOn.setText(found.stopped() == null ? R.string.home_read : R.string.home_continue);
        views.results.setVisibility(found.rows().isEmpty() ? View.GONE : View.VISIBLE);
        views.empty.setVisibility(found.rows().isEmpty() ? View.VISIBLE : View.GONE);
        reading = found.reading();
        if (beside != null && left != null && !left.equals(reading)) {
            read = 0;
            readBeside(); // Someone logged in, read further or changed the size elsewhere.
        }
        left = null;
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
