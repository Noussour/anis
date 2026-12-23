package io.github.noussour.anis.ui.khatma;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import com.google.android.material.button.MaterialButton;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ActivityKhatmasBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.domain.Khatma;
import io.github.noussour.anis.domain.KhatmaFilter;
import io.github.noussour.anis.domain.KhatmaFilter.Sort;
import io.github.noussour.anis.ui.Fields;
import io.github.noussour.anis.ui.LargeText;
import io.github.noussour.anis.ui.MemberScreen;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.account.SignUpActivity;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Consumer;

/** The khatmas of a person, with search, filters and sort. */
public class KhatmasActivity extends MemberScreen {
    private static final String FROM = "from";
    private static final String TO = "to";
    private static final String DESCENDING = "descending";
    private static final String FILTERS_OPEN = "filtersOpen";

    private final KhatmaAdapter adapter = new KhatmaAdapter();
    private ActivityKhatmasBinding views;
    private Account account;
    private LocalDate from;
    private LocalDate to;
    private boolean descending = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityKhatmasBinding.inflate(getLayoutInflater());
        LargeText.stack(views.filterGrid);
        showSection(views.getRoot(), views.sections.getRoot(), R.id.section_khatmas);
        if (savedInstanceState != null) {
            from = (LocalDate) savedInstanceState.getSerializable(FROM);
            to = (LocalDate) savedInstanceState.getSerializable(TO);
            descending = savedInstanceState.getBoolean(DESCENDING);
            views.filter.setChecked(savedInstanceState.getBoolean(FILTERS_OPEN));
        }
        views.khatmas.setAdapter(adapter);
        views.khatmas.setOnItemClickListener(
                (list, row, position, id) -> KhatmaActivity.open(this, id));
        views.create.setOnClickListener(view -> create());
        views.example.setOnClickListener(view -> KhatmaActivity.open(this, 0));
        views.clear.setOnClickListener(view -> clearFilters());
        setUpFilters();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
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
        views.filter.addOnCheckedChangeListener((button, open) -> showFilters());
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
        load(() -> app.khatmas().list(userId, filter), khatmas -> show(khatmas, filter));
    }

    private void show(List<Khatma> khatmas, KhatmaFilter filter) {
        adapter.show(khatmas);
        boolean empty = khatmas.isEmpty();
        boolean filtered = filter.isActive();
        views.khatmas.setVisibility(empty ? View.GONE : View.VISIBLE);
        views.empty.setVisibility(empty ? View.VISIBLE : View.GONE);
        views.tools.setVisibility(empty && !filtered ? View.GONE : View.VISIBLE);
        views.create.setVisibility(empty && !filtered ? View.GONE : View.VISIBLE);
        views.emptyTitle.setText(filtered ? R.string.search_nothing : R.string.khatmas_first);
        int first = filtered ? View.GONE : View.VISIBLE;
        views.emptyArt.setVisibility(first);
        views.emptyCreate.setVisibility(first);
        views.emptyCreate.setText(R.string.khatmas_new);
        views.emptyCreate.setOnClickListener(view -> create());
        views.example.setVisibility(View.GONE);
        views.clear.setVisibility(filtered ? View.VISIBLE : View.GONE);
    }

    /** A guest sees what the app does before creating an account. */
    @Override
    protected void onGuest() {
        views.khatmas.setVisibility(View.GONE);
        views.tools.setVisibility(View.GONE);
        views.clear.setVisibility(View.GONE);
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
