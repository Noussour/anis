package io.github.noussour.anis.ui.khatma;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.icu.text.MeasureFormat;
import android.icu.util.Measure;
import android.icu.util.MeasureUnit;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.TextView;
import android.widget.Toast;
import com.google.android.material.chip.Chip;
import com.google.android.material.textfield.TextInputLayout;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.MushafIndex;
import io.github.noussour.anis.data.Surah;
import io.github.noussour.anis.databinding.ActivityKhatmaFormBinding;
import io.github.noussour.anis.databinding.ItemLengthBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.domain.Group;
import io.github.noussour.anis.domain.Khatma;
import io.github.noussour.anis.domain.KhatmaDraft;
import io.github.noussour.anis.domain.KhatmaForm;
import io.github.noussour.anis.domain.KhatmaForm.Field;
import io.github.noussour.anis.domain.KhatmaKind;
import io.github.noussour.anis.domain.NightLog;
import io.github.noussour.anis.domain.Problem;
import io.github.noussour.anis.ui.Fields;
import io.github.noussour.anis.ui.MemberScreen;
import io.github.noussour.anis.ui.Words;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Creates a khatma, or changes the one given in the intent. */
public class KhatmaFormActivity extends MemberScreen {
    private static final String KHATMA_ID = "khatmaId";
    private static final String FIRST_EVENING = "firstEvening";
    private static final String KIND = "kind";
    private static final String GROUP = "group";
    private static final String FROM = "from";
    private static final String TO = "to";

    private final Map<Field, TextInputLayout> fields = new EnumMap<>(Field.class);
    private ActivityKhatmaFormBinding views;
    private long khatmaId;
    private KhatmaKind kind;
    private LocalDate firstEvening;
    private Bundle restored;
    private Choices choices;

    /**
     * What the lists offer. {@code khatma} is null for a new one, and {@code logs} are the nights
     * of everyone who recites it.
     */
    private record Choices(
            long userId,
            MushafIndex index,
            List<Group> groups,
            Khatma khatma,
            List<NightLog> logs) {}

    /** A usual length of a daily khatma, such as 3 months, with its number of days. */
    private record Length(int days, int count, MeasureUnit unit) {}

    private static final List<Length> LENGTHS =
            List.of(
                    new Length(7, 1, MeasureUnit.WEEK),
                    new Length(30, 1, MeasureUnit.MONTH),
                    new Length(90, 3, MeasureUnit.MONTH),
                    new Length(180, 6, MeasureUnit.MONTH),
                    new Length(365, 1, MeasureUnit.YEAR));

    static void edit(Activity from, long khatmaId) {
        from.startActivity(
                new Intent(from, KhatmaFormActivity.class).putExtra(KHATMA_ID, khatmaId));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Null until the lists were filled once: before that, the fields hold nothing to keep.
        restored =
                savedInstanceState != null && savedInstanceState.containsKey(FROM)
                        ? savedInstanceState
                        : null;
        khatmaId = getIntent().getLongExtra(KHATMA_ID, 0);
        views = ActivityKhatmaFormBinding.inflate(getLayoutInflater());
        show(views.getRoot(), views.toolbar);
        fields.put(Field.NAME, views.nameLayout);
        if (khatmaId != 0) {
            views.toolbar.setTitle(R.string.khatma_edit);
        }
        showLengths();
        if (savedInstanceState == null) {
            kind = KhatmaKind.usualOn(app.now().toLocalDate());
            views.name.setText(defaultName(kind));
            views.days.setValue(KhatmaKind.DAILY.defaultNights());
            views.nights.setValue(KhatmaKind.TARAWIH.defaultNights());
            views.rakaat.setValue(KhatmaKind.TARAWIH.defaultRakaat());
            showDate(kind.dateOf(app.now()));
        } else {
            kind = KhatmaKind.valueOf(savedInstanceState.getString(KIND));
            showDate((LocalDate) savedInstanceState.getSerializable(FIRST_EVENING));
        }
        showKind();
        views.daily.setOnClickListener(view -> choose(KhatmaKind.DAILY));
        views.tarawih.setOnClickListener(view -> choose(KhatmaKind.TARAWIH));
        views.days.setOnChange(days -> showPages());
        views.nights.setOnChange(nights -> showPages());
        AdapterView.OnItemSelectedListener onRange =
                new AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(
                            AdapterView<?> parent, View view, int position, long id) {
                        showPages();
                    }

                    @Override
                    public void onNothingSelected(AdapterView<?> parent) {
                        showPages();
                    }
                };
        views.from.setOnItemSelectedListener(onRange);
        views.to.setOnItemSelectedListener(onRange);
        views.firstEvening.setOnClickListener(view -> pickDate());
        views.submit.setEnabled(false);
        views.submit.setOnClickListener(view -> submit());
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString(KIND, kind.name());
        state.putSerializable(FIRST_EVENING, firstEvening);
        if (choices != null) {
            state.putInt(GROUP, views.group.getSelectedItemPosition());
            state.putInt(FROM, views.from.getSelectedItemPosition());
            state.putInt(TO, views.to.getSelectedItemPosition());
        }
    }

    @Override
    protected void onAccount(Account account) {
        if (choices == null) {
            load(() -> read(account.id()), this::fill);
        }
    }

    private Choices read(long userId) throws Exception {
        List<Group> led =
                app.groups().all(userId).stream().filter(Group::leads).collect(Collectors.toList());
        Khatma khatma = khatmaId == 0 ? null : app.khatmas().find(userId, khatmaId);
        if (khatmaId != 0 && (khatma == null || !khatma.editable())) {
            throw new SecurityException("not editable");
        }
        List<NightLog> logs =
                khatma == null ? List.of() : app.khatmas().everyonesLogs(userId, khatmaId);
        return new Choices(userId, app.quran().index(), led, khatma, logs);
    }

    private void fill(Choices choices) {
        this.choices = choices;
        List<String> groups = new ArrayList<>();
        groups.add(getString(R.string.khatma_alone));
        for (Group group : choices.groups()) {
            groups.add(group.name());
        }
        Khatma khatma = choices.khatma();
        MushafIndex index = choices.index();
        List<String> surahs = new ArrayList<>();
        Words words = new Words(this);
        for (Surah surah : index.surahs()) {
            surahs.add(words.number(surah.number()) + "  " + words.surah(surah));
        }
        int from = 0;
        int to = surahs.size() - 1;
        if (khatma != null) {
            from = index.surahOf(khatma.start() + 1).number() - 1;
            to = index.surahOf(khatma.target()).number() - 1;
            // The owner never changes, and a start already recited stays.
            views.from.setEnabled(choices.logs().isEmpty());
        }
        if (restored == null && khatma != null) {
            views.name.setText(khatma.name());
            kind = khatma.kind();
            showKind();
            if (kind == KhatmaKind.DAILY) {
                views.days.setValue(khatma.nights());
            } else {
                views.nights.setValue(khatma.nights());
                views.rakaat.setValue(khatma.rakaat());
            }
            views.note.setText(khatma.note());
            showDate(khatma.firstEvening());
        }
        Fields.fill(views.group, groups, restored == null ? 0 : restored.getInt(GROUP));
        Fields.fill(views.from, surahs, restored == null ? from : restored.getInt(FROM));
        Fields.fill(views.to, surahs, restored == null ? to : restored.getInt(TO));
        boolean canShare = khatmaId == 0 && !choices.groups().isEmpty();
        views.group.setVisibility(canShare ? View.VISIBLE : View.GONE);
        // What was recited belongs to its kind.
        views.kind.setVisibility(choices.logs().isEmpty() ? View.VISIBLE : View.GONE);
        showPages();
        views.submit.setEnabled(true);
    }

    private static int defaultName(KhatmaKind kind) {
        return kind == KhatmaKind.DAILY
                ? R.string.khatma_default_name_daily
                : R.string.khatma_default_name;
    }

    /** What the person already wrote stays. Only values that were proposed change. */
    private void choose(KhatmaKind chosen) {
        if (Fields.text(views.name).equals(getString(defaultName(kind)))) {
            views.name.setText(defaultName(chosen));
        }
        if (firstEvening.equals(kind.dateOf(app.now()))) {
            showDate(chosen.dateOf(app.now()));
        }
        kind = chosen;
        showKind();
        showPages();
    }

    private void showKind() {
        boolean daily = kind == KhatmaKind.DAILY;
        views.daily.setSelected(daily);
        views.tarawih.setSelected(!daily);
        views.lengths.setVisibility(daily ? View.VISIBLE : View.GONE);
        views.days.setVisibility(daily ? View.VISIBLE : View.GONE);
        views.nights.setVisibility(daily ? View.GONE : View.VISIBLE);
        views.rakaat.setVisibility(daily ? View.GONE : View.VISIBLE);
        showProblem(views.nightsProblem, null);
    }

    private int nights() {
        return kind == KhatmaKind.DAILY ? views.days.value() : views.nights.value();
    }

    /** The phone knows the plurals of each language. */
    private void showLengths() {
        MeasureFormat words =
                MeasureFormat.getInstance(new Words(this).locale(), MeasureFormat.FormatWidth.WIDE);
        for (Length length : LENGTHS) {
            Chip chip =
                    ItemLengthBinding.inflate(getLayoutInflater(), views.lengths, false).getRoot();
            chip.setText(words.format(new Measure(length.count(), length.unit())));
            chip.setOnClickListener(view -> {
                views.days.setValue(length.days());
                showPages();
            });
            views.lengths.addView(chip);
        }
    }

    /** What the plan asks for each day or night. */
    private void showPages() {
        for (int i = 0; i < LENGTHS.size(); i++) {
            Chip chip = (Chip) views.lengths.getChildAt(i);
            chip.setChecked(LENGTHS.get(i).days() == views.days.value());
        }
        if (choices == null
                || views.from.getSelectedItemPosition() < 0
                || views.to.getSelectedItemPosition() < 0) {
            return;
        }
        MushafIndex index = choices.index();
        int from = index.surahs().get(views.from.getSelectedItemPosition()).start();
        int to = index.surahs().get(views.to.getSelectedItemPosition()).end();
        views.pages.setVisibility(from < to ? View.VISIBLE : View.GONE);
        if (from < to) {
            views.pages.setText(new Words(this).pagesEach(kind, index, from, to, nights()));
        }
    }

    private void pickDate() {
        new DatePickerDialog(
                        this,
                        (picker, year, month, day) -> showDate(LocalDate.of(year, month + 1, day)),
                        firstEvening.getYear(),
                        firstEvening.getMonthValue() - 1,
                        firstEvening.getDayOfMonth())
                .show();
    }

    private void showDate(LocalDate date) {
        firstEvening = date;
        String day = new Words(this).day(date);
        views.firstEvening.setText(day);
        views.firstEvening.setContentDescription(
                getString(R.string.two_facts, getString(R.string.khatma_first_evening), day));
    }

    private void submit() {
        List<Surah> surahs = choices.index().surahs();
        int group = views.group.getSelectedItemPosition();
        KhatmaDraft draft =
                new KhatmaDraft(
                        Fields.text(views.name),
                        kind,
                        group == 0 ? 0 : choices.groups().get(group - 1).id(),
                        firstEvening,
                        nights(),
                        kind == KhatmaKind.DAILY ? kind.defaultRakaat() : views.rakaat.value(),
                        surahs.get(views.from.getSelectedItemPosition()).start(),
                        surahs.get(views.to.getSelectedItemPosition()).end(),
                        Fields.text(views.note));
        int savedNights = choices.khatma() == null ? 0 : choices.khatma().nights();
        Map<Field, Problem> problems =
                KhatmaForm.check(draft, group != 0, choices.logs(), savedNights);
        showProblem(views.nightsProblem, problems.get(Field.NIGHTS));
        showProblem(views.rangeProblem, problems.get(Field.RANGE));
        if (!Fields.report(fields, problems)) {
            return;
        }
        views.submit.setEnabled(false);
        load(
                () -> {
                    if (khatmaId == 0) {
                        return app.khatmas().create(choices.userId(), draft);
                    }
                    app.khatmas().update(choices.userId(), khatmaId, draft);
                    return khatmaId;
                },
                id -> {
                    int message = khatmaId == 0 ? R.string.khatma_created : R.string.khatma_saved;
                    Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
                    if (khatmaId == 0) {
                        KhatmaActivity.open(this, id);
                    }
                    finish();
                });
    }

    private void showProblem(TextView view, Problem problem) {
        view.setVisibility(problem == null ? View.GONE : View.VISIBLE);
        if (problem != null) {
            view.setText(new Words(this).problem(problem, kind));
        }
    }

    @Override
    protected void onFailure(Exception e) {
        views.submit.setEnabled(choices != null);
        super.onFailure(e);
    }
}
