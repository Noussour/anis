package io.github.noussour.anis.ui.khatma;

import android.app.DatePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Parcelable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ListView;
import androidx.annotation.Nullable;
import androidx.core.os.BundleCompat;
import com.google.android.material.appbar.AppBarLayout;
import com.google.android.material.button.MaterialButton;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ActivityKhatmaBinding;
import io.github.noussour.anis.databinding.ActivityKhatmasBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.domain.Khatma;
import io.github.noussour.anis.domain.KhatmaFilter;
import io.github.noussour.anis.domain.KhatmaFilter.Sort;
import io.github.noussour.anis.domain.KhatmaKind;
import io.github.noussour.anis.domain.Night;
import io.github.noussour.anis.domain.Schedule;
import io.github.noussour.anis.ui.Fields;
import io.github.noussour.anis.ui.Fold;
import io.github.noussour.anis.ui.LargeText;
import io.github.noussour.anis.ui.MemberScreen;
import io.github.noussour.anis.ui.Room;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.account.SignUpActivity;
import io.github.noussour.anis.ui.sky.SkyEdge;
import io.github.noussour.anis.ui.tarawih.PrepareActivity;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/** The khatmas of a person, with search, filters and sort. */
public class KhatmasActivity extends MemberScreen {
    private static final String FROM = "from";
    private static final String TO = "to";
    private static final String DESCENDING = "descending";
    private static final String FILTERS_OPEN = "filtersOpen";
    private static final String OPENED = "opened";
    private static final String CHOSEN = "chosen";
    private static final String PLACE = "place";

    private final KhatmaAdapter adapter = new KhatmaAdapter();
    private ActivityKhatmasBinding views;
    private Account account;

    /** Where the list was before the screen was created again, null once it is back there. */
    private Parcelable place;

    /** The khatma beside the list, null in a window that has no room for both. */
    private KhatmaPane beside;

    /** Id of the khatma that the person opened beside the list, 0 before that. */
    private long opened;

    /** Id of the khatma that is shown beside the list. */
    private long shown;

    /** Where the phone is folded like a book, null when it is flat. */
    private Rect spine;

    private int chosen;
    private LocalDate from;
    private LocalDate to;
    private boolean descending = true;
    private List<Khatma> lastKhatmas = List.of();
    private KhatmaState lastCurrent;
    private KhatmaFilter lastFilter = KhatmaFilter.ALL;

    private record Loaded(List<Khatma> khatmas, KhatmaState current) {}

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityKhatmasBinding.inflate(getLayoutInflater());
        if (Room.isWide(this) && Room.isLow(this)) {
            putFiltersOnTwoLines();
        }
        LargeText.stack(views.filterGrid);
        LargeText.stack(views.heroInfo);
        showSection(views.getRoot(), R.id.section_khatmas);
        if (savedInstanceState != null) {
            from = (LocalDate) savedInstanceState.getSerializable(FROM);
            to = (LocalDate) savedInstanceState.getSerializable(TO);
            descending = savedInstanceState.getBoolean(DESCENDING);
            views.filter.setChecked(savedInstanceState.getBoolean(FILTERS_OPEN));
            opened = savedInstanceState.getLong(OPENED);
            chosen = savedInstanceState.getInt(CHOSEN);
            place = BundleCompat.getParcelable(savedInstanceState, PLACE, Parcelable.class);
        }
        spine = Fold.upright(app.fold());
        if (Room.hasListAndDetail(this, spine)) {
            setUpDetail();
        } else if (opened != 0) { // The window became narrow. What was being read stays.
            KhatmaActivity.open(this, opened);
            opened = 0;
        }
        views.khatmas.setAdapter(adapter);
        views.khatmas.addOnLayoutChangeListener(
                (list, l, t, r, b, oldL, oldT, oldR, oldB) -> list.post(this::letSkyScroll));
        views.khatmas.setOnItemClickListener((list, row, position, id) -> {
            if (beside == null) {
                KhatmaActivity.open(this, id);
            } else {
                opened = id;
                showBeside(id, 0);
            }
        });
        views.create.setOnClickListener(view -> create());
        views.createBeside.setOnClickListener(view -> create());
        views.example.setOnClickListener(view -> KhatmaActivity.open(this, 0));
        views.clear.setOnClickListener(view -> clearFilters());
        setUpFilters();
    }

    /** The columns of a list are made for one fold, so another one makes them again. */
    @Override
    protected void onFold(@Nullable Rect fold) {
        if (!Objects.equals(Fold.upright(fold), spine)) {
            recreate();
        }
    }

    /** Three lines would cover the list in a low window. The lists are above the buttons. */
    private void putFiltersOnTwoLines() {
        View sort = (View) views.sort.getParent();
        views.filterGrid.removeView(sort);
        views.filterGrid.setColumnCount(3);
        views.filterGrid.addView(sort, 2);
    }

    private void setUpDetail() {
        Context part = Room.putBeside(views.list, views.detail, spine);
        ActivityKhatmaBinding khatma =
                ActivityKhatmaBinding.inflate(LayoutInflater.from(part), views.detail, true);
        khatma.toolbar.setNavigationIcon(null);
        beside = new KhatmaPane(this, khatma, this::refresh, this::refresh);
        views.khatmas.setChoiceMode(ListView.CHOICE_MODE_SINGLE);
    }

    private void showBeside(long id, int night) {
        if (id == shown) {
            beside.refresh();
        } else {
            shown = id;
            beside.open(id, night);
        }
    }

    /** After every search, the khatma beside the list is one of the list. */
    private void showDetail(List<Khatma> khatmas) {
        Room.showBeside(views.list, views.detail, spine, !khatmas.isEmpty());
        if (khatmas.isEmpty()) {
            shown = 0;
            return;
        }
        long wanted = shown == 0 ? opened : shown;
        int position = 0;
        for (int i = 0; i < khatmas.size(); i++) {
            if (khatmas.get(i).id() == wanted) {
                position = i;
            }
        }
        long id = khatmas.get(position).id();
        if (id != wanted) {
            opened = 0; // Deleted, or not in this search.
        }
        views.khatmas.setItemChecked(position, true);
        showBeside(id, id == opened ? chosen : 0);
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putParcelable(PLACE, place == null ? views.khatmas.onSaveInstanceState() : place);
        state.putLong(OPENED, opened);
        state.putInt(CHOSEN, beside == null || opened != shown ? chosen : beside.chosen());
        state.putSerializable(FROM, from);
        state.putSerializable(TO, to);
        state.putBoolean(DESCENDING, descending);
        state.putBoolean(FILTERS_OPEN, views.filter.isChecked());
    }

    @Override
    protected void onAccount(Account account) {
        this.account = account;
        refresh();
    }

    private void setUpFilters() {
        String any = getString(R.string.filter_any);
        Fields.fill(
                views.type,
                List.of(any, getString(R.string.type_alone), getString(R.string.type_group)),
                0);
        Fields.fill(
                views.status,
                List.of(
                        any,
                        getString(R.string.status_active),
                        getString(R.string.status_paused),
                        getString(R.string.status_finished)),
                0);
        Fields.fill(
                views.sort,
                List.of(
                        getString(R.string.sort_date),
                        getString(R.string.sort_name),
                        getString(R.string.sort_progress)),
                0);
        AdapterView.OnItemSelectedListener onChoice =
                new AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(
                            AdapterView<?> parent, View view, int position, long id) {
                        refresh();
                    }

                    @Override
                    public void onNothingSelected(AdapterView<?> parent) {
                        refresh();
                    }
                };
        views.type.setOnItemSelectedListener(onChoice);
        views.status.setOnItemSelectedListener(onChoice);
        views.sort.setOnItemSelectedListener(onChoice);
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
        views.filter.addOnCheckedChangeListener((button, open) -> {
            showFilters();
            if (account != null) {
                show(lastKhatmas, lastCurrent, lastFilter);
            }
        });
        views.direction.setOnClickListener(view -> {
            descending = !descending;
            showFilters();
            refresh();
        });
        views.from.setOnClickListener(view -> pick(from, date -> from = date));
        views.to.setOnClickListener(view -> pick(to, date -> to = date));
        showFilters();
    }

    private void showFilters() {
        views.filters.setVisibility(views.filter.isChecked() ? View.VISIBLE : View.GONE);
        views.direction.setText(descending ? R.string.sort_descending : R.string.sort_ascending);
        showDate(views.from, from, R.string.filter_from);
        showDate(views.to, to, R.string.filter_to);
    }

    private void showDate(MaterialButton button, LocalDate date, int empty) {
        button.setText(date == null ? getString(empty) : new Words(this).date(date));
    }

    private void pick(LocalDate current, Consumer<LocalDate> chosen) {
        LocalDate shown = current == null ? app.now().toLocalDate() : current;
        Consumer<LocalDate> apply =
                date -> {
                    chosen.accept(date);
                    showFilters();
                    refresh();
                };
        DatePickerDialog dialog =
                new DatePickerDialog(
                        this,
                        (picker, year, month, day) ->
                                apply.accept(LocalDate.of(year, month + 1, day)),
                        shown.getYear(),
                        shown.getMonthValue() - 1,
                        shown.getDayOfMonth());
        dialog.setButton(
                DatePickerDialog.BUTTON_NEUTRAL,
                getString(R.string.filter_date_clear),
                (view, button) -> apply.accept(null));
        dialog.show();
    }

    private void clearFilters() {
        from = null;
        to = null;
        views.search.setText("");
        views.type.setSelection(0);
        views.status.setSelection(0);
        showFilters();
        refresh();
    }

    private KhatmaFilter filter() {
        int type = views.type.getSelectedItemPosition();
        int status = views.status.getSelectedItemPosition();
        return new KhatmaFilter(
                Fields.text(views.search),
                type == 0 ? null : type == 2,
                status == 0 ? null : Khatma.Status.values()[status - 1],
                from,
                to,
                Sort.values()[views.sort.getSelectedItemPosition()],
                descending);
    }

    private void refresh() {
        if (account == null) {
            return;
        }
        long userId = account.id();
        KhatmaFilter filter = filter();
        load(
                () ->
                        new Loaded(
                                app.khatmas().list(userId, filter),
                                filter.isActive() ? null : KhatmaState.current(app, userId)),
                loaded -> show(loaded.khatmas(), loaded.current(), filter));
    }

    private void show(List<Khatma> khatmas, KhatmaState current, KhatmaFilter filter) {
        lastKhatmas = khatmas;
        lastCurrent = current;
        lastFilter = filter;
        boolean showHero =
                current != null
                        && !views.list.isBeside()
                        && beside == null
                        && !Room.isLow(this)
                        && !filter.isActive()
                        && !views.filter.isChecked();
        showHero(showHero ? current : null);
        long heroId = showHero ? current.khatma().id() : 0;
        List<Khatma> rows =
                heroId == 0
                        ? khatmas
                        : khatmas.stream()
                                .filter(k -> k.id() != heroId)
                                .collect(Collectors.toList());
        adapter.show(rows);
        if (place != null) { // An empty list forgets its place, so it waits for the rows.
            views.khatmas.onRestoreInstanceState(place);
            place = null;
        }
        boolean empty = khatmas.isEmpty();
        boolean filtered = filter.isActive();
        views.khatmas.setVisibility(rows.isEmpty() ? View.GONE : View.VISIBLE);
        views.empty.setVisibility(empty ? View.VISIBLE : View.GONE);
        views.tools.setVisibility(empty && !filtered ? View.GONE : View.VISIBLE);
        views.create.setVisibility(empty && !filtered ? View.GONE : View.VISIBLE);
        views.emptyTitle.setText(filtered ? R.string.search_nothing : R.string.khatmas_first);
        int first = filtered ? View.GONE : View.VISIBLE;
        views.createBeside.setVisibility(empty && !filtered ? View.GONE : View.VISIBLE);
        views.emptyArt.setVisibility(views.list.isBeside() ? View.GONE : first);
        views.emptyCreate.setVisibility(first);
        views.emptyCreate.setText(R.string.khatmas_new);
        views.emptyCreate.setOnClickListener(view -> create());
        views.example.setVisibility(View.GONE);
        views.clear.setVisibility(filtered ? View.VISIBLE : View.GONE);
        if (beside != null) {
            showDetail(khatmas);
        }
    }

    /** The sky leaves with a list that is longer than its place, and stays above a short one. */
    private void letSkyScroll() {
        ListView list = views.khatmas;
        int rows = list.getChildCount();
        boolean isLong = rows < list.getCount();
        if (!isLong && rows > 0) {
            int content = list.getChildAt(rows - 1).getBottom() - list.getChildAt(0).getTop();
            int above = views.hero.getHeight() + ((View) list.getParent()).getTop();
            isLong =
                    content + list.getPaddingTop() + list.getPaddingBottom()
                            > views.listPage.getHeight() - above;
        }
        AppBarLayout.LayoutParams sky = (AppBarLayout.LayoutParams) views.hero.getLayoutParams();
        int flags =
                isLong
                        ? AppBarLayout.LayoutParams.SCROLL_FLAG_SCROLL
                        : AppBarLayout.LayoutParams.SCROLL_FLAG_NO_SCROLL;
        if (sky.getScrollFlags() != flags) {
            sky.setScrollFlags(flags);
            views.hero.setLayoutParams(sky);
            views.heroBar.setExpanded(true, false);
        }
    }

    /** The current khatma sits in a night sky at the top, above the rest of the list (AC-011-1). */
    private void showHero(KhatmaState current) {
        boolean visible = current != null;
        views.hero.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (!views.list.isBeside()) {
            View page = views.getRoot();
            page.setBackground(
                    visible
                            ? new SkyEdge(page)
                            : new ColorDrawable(getColor(R.color.anis_background)));
            statusBarOnSky(visible);
        }
        if (!visible) {
            return;
        }
        Khatma khatma = current.khatma();
        Words words = new Words(this);
        Schedule.Entry next = current.schedule().nextEntry();
        boolean daily = khatma.kind() == KhatmaKind.DAILY;
        views.heroProgress.setProgress(khatma.percent());
        views.heroName.setText(khatma.name());
        if (next != null) {
            String place =
                    getString(
                            daily ? R.string.day_of : R.string.night_of,
                            next.night(),
                            khatma.nights());
            views.heroLabel.setText(
                    getString(R.string.two_facts, getString(R.string.status_active), place));
            Night verses = next.verses();
            boolean nothing = verses == null || verses.isEmpty();
            views.heroRange.setText(
                    nothing
                            ? getString(R.string.night_nothing)
                            : words.range(current.index(), verses));
            views.heroPray.setVisibility(nothing ? View.GONE : View.VISIBLE);
        } else {
            views.heroLabel.setText(R.string.status_active);
            views.heroRange.setText(daily ? R.string.khatma_over_daily : R.string.khatma_over);
            views.heroPray.setVisibility(View.GONE);
        }
        views.heroPray.setText(daily ? R.string.home_read : R.string.home_pray);
        views.heroPray.setIconResource(daily ? R.drawable.ic_quran : R.drawable.ic_arch);
        views.heroInfo.setOnClickListener(view -> KhatmaActivity.open(this, khatma.id()));
        views.heroPray.setOnClickListener(view -> PrepareActivity.open(this, khatma.id()));
    }

    /** A guest sees what the app does before creating an account. */
    @Override
    protected void onGuest() {
        account = null;
        lastKhatmas = List.of();
        lastCurrent = null;
        showHero(null);
        adapter.show(List.of()); // AC-002-2: nothing of the last account stays.
        views.khatmas.setVisibility(View.GONE);
        views.tools.setVisibility(View.GONE);
        views.clear.setVisibility(View.GONE);
        Room.showBeside(views.list, views.detail, spine, false);
        views.createBeside.setVisibility(View.GONE);
        views.emptyArt.setVisibility(views.list.isBeside() ? View.GONE : View.VISIBLE);
        views.empty.setVisibility(View.VISIBLE);
        views.example.setVisibility(View.VISIBLE);
        views.emptyCreate.setText(R.string.sign_up_action);
        views.emptyCreate.setOnClickListener(
                view -> startActivity(new Intent(this, SignUpActivity.class)));
    }

    private void create() {
        startActivity(new Intent(this, KhatmaFormActivity.class));
    }
}
