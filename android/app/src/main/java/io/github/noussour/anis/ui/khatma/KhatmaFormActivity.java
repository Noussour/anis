package io.github.noussour.anis.ui.khatma;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;
import com.google.android.material.textfield.TextInputLayout;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.MushafIndex;
import io.github.noussour.anis.data.Surah;
import io.github.noussour.anis.databinding.ActivityKhatmaFormBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.domain.Group;
import io.github.noussour.anis.domain.Khatma;
import io.github.noussour.anis.domain.KhatmaDraft;
import io.github.noussour.anis.domain.KhatmaForm;
import io.github.noussour.anis.domain.KhatmaForm.Field;
import io.github.noussour.anis.domain.NightLog;
import io.github.noussour.anis.domain.Problem;
import io.github.noussour.anis.ui.Fields;
import io.github.noussour.anis.ui.LargeText;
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
    private static final String GROUP = "group";
    private static final String FROM = "from";
    private static final String TO = "to";

    private final Map<Field, TextInputLayout> fields = new EnumMap<>(Field.class);
    private ActivityKhatmaFormBinding views;
    private long khatmaId;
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
        LargeText.stack(views.counts);
        show(views.getRoot(), views.toolbar);
        fields.put(Field.NAME, views.nameLayout);
        fields.put(Field.NIGHTS, views.nightsLayout);
        fields.put(Field.RAKAAT, views.rakaatLayout);
        if (khatmaId != 0) {
            views.toolbar.setTitle(R.string.khatma_form_edit);
            views.submit.setText(R.string.save);
        }
        if (savedInstanceState == null) {
            views.type.check(R.id.type_alone);
            views.name.setText(R.string.khatma_default_name);
            views.nights.setText(new Words(this).number(KhatmaForm.DEFAULT_NIGHTS));
            views.rakaat.setText(new Words(this).number(KhatmaForm.DEFAULT_RAKAAT));
            showDate(app.now().toLocalDate());
        } else {
            showDate((LocalDate) savedInstanceState.getSerializable(FIRST_EVENING));
        }
        views.type.setOnCheckedChangeListener((group, id) -> showGroups());
        views.firstEvening.setOnClickListener(view -> pickDate());
        views.submit.setEnabled(false);
        views.submit.setOnClickListener(view -> submit());
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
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
            views.type.setVisibility(View.GONE);
            views.from.setEnabled(choices.logs().isEmpty());
        }
        if (restored == null && khatma != null) {
            views.name.setText(khatma.name());
            views.nights.setText(words.number(khatma.nights()));
            views.rakaat.setText(words.number(khatma.rakaat()));
            views.note.setText(khatma.note());
            showDate(khatma.firstEvening());
        }
        Fields.fill(views.group, groups, restored == null ? 0 : restored.getInt(GROUP));
        Fields.fill(views.from, surahs, restored == null ? from : restored.getInt(FROM));
        Fields.fill(views.to, surahs, restored == null ? to : restored.getInt(TO));
        showGroups();
        views.submit.setEnabled(true);
    }

    private boolean wantsGroup() {
        return khatmaId == 0 && views.type.getCheckedRadioButtonId() == R.id.type_group;
    }

    private void showGroups() {
        boolean none = choices == null || choices.groups().isEmpty();
        views.group.setVisibility(wantsGroup() && !none ? View.VISIBLE : View.GONE);
        views.groupProblem.setVisibility(wantsGroup() && none ? View.VISIBLE : View.GONE);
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
        views.firstEvening.setText(new Words(this).day(date));
    }

    private void submit() {
        List<Surah> surahs = choices.index().surahs();
        boolean group = wantsGroup() && !choices.groups().isEmpty();
        KhatmaDraft draft =
                new KhatmaDraft(
                        Fields.text(views.name),
                        group
                                ? choices.groups().get(views.group.getSelectedItemPosition()).id()
                                : 0,
                        firstEvening,
                        KhatmaForm.number(Fields.text(views.nights)),
                        KhatmaForm.number(Fields.text(views.rakaat)),
                        surahs.get(views.from.getSelectedItemPosition()).start(),
                        surahs.get(views.to.getSelectedItemPosition()).end(),
                        Fields.text(views.note));
        Map<Field, Problem> problems = KhatmaForm.check(draft, wantsGroup(), choices.logs());
        showProblem(views.groupProblem, problems.get(Field.GROUP));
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
            view.setText(
                    problem == Problem.NO_GROUP
                            ? getString(R.string.khatma_no_group)
                            : new Words(this).problem(problem));
        }
    }

    @Override
    protected void onFailure(Exception e) {
        views.submit.setEnabled(choices != null);
        super.onFailure(e);
    }
}
