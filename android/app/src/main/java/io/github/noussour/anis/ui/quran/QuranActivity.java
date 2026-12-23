package io.github.noussour.anis.ui.quran;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.view.WindowManager;
import android.widget.AdapterView;
import androidx.appcompat.app.AlertDialog;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.MushafIndex;
import io.github.noussour.anis.data.Surah;
import io.github.noussour.anis.data.Verse;
import io.github.noussour.anis.databinding.ActivityQuranBinding;
import io.github.noussour.anis.databinding.DialogTextBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.domain.KhatmaForm;
import io.github.noussour.anis.ui.Ask;
import io.github.noussour.anis.ui.Fields;
import io.github.noussour.anis.ui.LargeText;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.Words;
import java.util.ArrayList;
import java.util.List;

/** The surahs of the mushaf, and the search in names and verses. */
public class QuranActivity extends Screen {
    private static final String SEARCH = "search";

    /** Enough to scroll through. A longer query finds fewer verses. */
    private static final int VERSES_SHOWN = 200;

    private ActivityQuranBinding views;
    private boolean ready;

    private record Found(List<Object> rows, Typeface font) {}

    /** Opens the screen with the keyboard ready. */
    public static void openSearch(Context from) {
        from.startActivity(new Intent(from, QuranActivity.class).putExtra(SEARCH, true));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityQuranBinding.inflate(getLayoutInflater());
        LargeText.stack(views.header);
        showSection(views.getRoot(), views.sections.getRoot(), R.id.section_quran);
        views.results.setOnItemClickListener(this::open);
        views.clear.setOnClickListener(view -> views.search.setText(""));
        views.page.setOnClickListener(view -> askForPage());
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

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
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
                rows.add(new QuranAdapter.Place(last, words.place(index, last)));
            }
            rows.addAll(index.surahs());
            return rows;
        }
        List<Surah> surahs = index.search(query);
        if (!surahs.isEmpty()) {
            rows.add(label(R.string.quran_found_surahs, surahs.size()));
            rows.addAll(surahs);
        }
        int numbered = index.verseAt(query);
        if (numbered > 0) {
            rows.add(label(R.string.quran_found_verses, 1));
            rows.add(app.quran().verse(numbered));
            return rows;
        }
        List<Verse> verses = app.quran().search(query, VERSES_SHOWN);
        if (!verses.isEmpty()) {
            rows.add(
                    label(
                            verses.size() == VERSES_SHOWN
                                    ? R.string.quran_found_first
                                    : R.string.quran_found_verses,
                            verses.size()));
            rows.addAll(verses);
        }
        return rows;
    }

    private QuranAdapter.Label label(int text, int count) {
        return new QuranAdapter.Label(getString(text, count));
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
            ReaderActivity.open(this, surah.firstVerse());
        } else if (row instanceof Verse verse) {
            ReaderActivity.open(this, verse.id());
        } else if (row instanceof QuranAdapter.Place place) {
            ReaderActivity.open(this, place.verse());
        }
    }

    private void askForPage() {
        load(
                () -> app.quran().index().pages(),
                pages ->
                        Ask.text(
                                this,
                                R.string.quran_page_go,
                                0,
                                getString(R.string.quran_page_number, pages),
                                InputType.TYPE_CLASS_NUMBER,
                                "",
                                R.string.quran_page_open,
                                (text, dialog, form) -> openPage(text, pages, dialog, form)));
    }

    private void openPage(String text, int pages, AlertDialog dialog, DialogTextBinding form) {
        int page = KhatmaForm.number(text);
        if (page < 1 || page > pages) {
            form.textLayout.setError(getString(R.string.quran_bad_page));
            return;
        }
        dialog.dismiss();
        load(() -> app.quran().firstVerseOfPage(page), verse -> ReaderActivity.open(this, verse));
    }

    /** AC-040-1. */
    @Override
    protected void onFailure(Exception e) {
        views.results.setVisibility(View.GONE);
        views.empty.setVisibility(View.GONE);
        views.failure.getRoot().setVisibility(View.VISIBLE);
    }
}
