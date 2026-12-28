package io.github.noussour.anis.ui.tarawih;

import android.content.Context;
import android.os.Bundle;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import androidx.annotation.Nullable;
import androidx.core.os.BundleCompat;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.MushafIndex;
import io.github.noussour.anis.data.Surah;
import io.github.noussour.anis.databinding.DialogVersesBinding;
import io.github.noussour.anis.databinding.ItemChosenRakaaBinding;
import io.github.noussour.anis.databinding.ViewPrayerVersesBinding;
import io.github.noussour.anis.domain.Night;
import io.github.noussour.anis.domain.NightForm;
import io.github.noussour.anis.domain.Prayer;
import io.github.noussour.anis.domain.Recall;
import io.github.noussour.anis.domain.Recalls;
import io.github.noussour.anis.ui.LargeText;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.prayer.PrayerIcon;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The prayer of this time of the day, and the verses of its first two rak'at (FR-058). They are
 * proposed, and the person may change everything.
 */
public final class PrayerVerses extends LinearLayout {
    private static final String PARENT = "parent";
    private static final String ENDS = "ends";
    private static final String SHOWN = "shown";
    private static final String PRAYER = "prayer";

    private final ViewPrayerVersesBinding views;
    private final List<Night.Part> rakaat = new ArrayList<>();

    /** Surahs that were already proposed for this prayer. */
    private final List<Integer> shown = new ArrayList<>();

    private MushafIndex index;
    @Nullable private Map<Integer, Recall> memory;
    private Runnable onChange;

    /** Null for a voluntary prayer. */
    @Nullable private Prayer prayer;

    /** Whether the person, or the clock, already said which prayer it is. */
    private boolean named;

    public PrayerVerses(Context context, AttributeSet attributes) {
        super(context, attributes);
        setOrientation(VERTICAL);
        views = ViewPrayerVersesBinding.inflate(LayoutInflater.from(context), this);
        LargeText.stack(views.changes);
        views.prayer.setOnClickListener(view -> askPrayer());
        views.others.setOnClickListener(view -> propose());
        views.known.setOnClickListener(view -> KnownSurahsActivity.open(context));
    }

    /**
     * {@code current} is the prayer of the clock, or null. What was chosen before the phone was
     * turned stays. {@code whenChanged} runs when other verses are chosen.
     */
    void show(
            MushafIndex mushaf,
            @Nullable Prayer current,
            Map<Integer, Recall> known,
            Runnable whenChanged) {
        index = mushaf;
        onChange = whenChanged;
        show(named ? prayer : current);
        remember(known);
    }

    /** Other surahs are proposed when the person changed the list of what they know. */
    void remember(Map<Integer, Recall> known) {
        boolean changed = memory != null && !memory.equals(known);
        memory = known;
        if (changed) {
            shown.clear();
        }
        if (changed || rakaat.isEmpty()) {
            propose();
        } else {
            showRows();
        }
    }

    /** The verses of each rak'a, empty before {@link #show}. */
    List<Night.Part> rakaat() {
        return List.copyOf(rakaat);
    }

    private void propose() {
        long now = App.of(getContext()).instant().getEpochSecond();
        List<Integer> surahs = Recalls.suggest(memory, now, shown);
        shown.removeAll(surahs);
        shown.addAll(surahs);
        rakaat.clear();
        for (int number : surahs) {
            rakaat.add(index.surahs().get(number - 1).part());
        }
        showRows();
        onChange.run();
    }

    // The prayer

    private void show(@Nullable Prayer chosen) {
        prayer = chosen;
        named = true;
        String name = name(chosen);
        views.icon.setImageResource(chosen == null ? R.drawable.ic_moon : PrayerIcon.of(chosen));
        views.name.setText(name);
        views.prayer.setContentDescription(
                getContext().getString(R.string.pray_which) + " " + name);
        boolean quiet = chosen == Prayer.DHUHR || chosen == Prayer.ASR;
        views.quiet.setVisibility(quiet ? View.VISIBLE : View.GONE);
    }

    private String name(@Nullable Prayer of) {
        Context context = getContext();
        return of == null
                ? context.getString(R.string.pray_voluntary)
                : new Words(context).prayer(of);
    }

    /** The clock already knows the prayer. The person can say another one, like a missed one. */
    private void askPrayer() {
        PopupMenu menu = new PopupMenu(getContext(), views.prayer);
        for (Prayer choice : Prayer.values()) {
            if (choice != Prayer.SUNRISE) {
                add(menu, choice);
            }
        }
        add(menu, null);
        menu.show();
    }

    private void add(PopupMenu menu, @Nullable Prayer choice) {
        menu.getMenu()
                .add(name(choice))
                .setOnMenuItemClickListener(item -> {
                    show(choice);
                    return true;
                });
    }

    // The verses

    private void showRows() {
        Words words = new Words(getContext());
        views.rows.removeAllViews();
        for (int i = 0; i < rakaat.size(); i++) {
            int number = i;
            Night.Part part = rakaat.get(i);
            ItemChosenRakaaBinding row =
                    ItemChosenRakaaBinding.inflate(
                            LayoutInflater.from(getContext()), views.rows, true);
            row.number.setText(words.number(i + 1));
            row.number.setContentDescription(getContext().getString(R.string.rakaa, i + 1));
            Surah surah = index.surahFilling(part);
            if (surah == null) {
                Night only = Night.chosen(List.of(part), index.verses());
                row.verses.setText(words.range(index, only));
                row.purpose.setVisibility(View.GONE);
            } else {
                Recall recall = memory.get(surah.number());
                boolean known = recall != null && recall.isKnown();
                row.verses.setText(words.surah(surah));
                row.purpose.setText(known ? R.string.pray_review : R.string.pray_learn);
            }
            row.edit.setOnClickListener(view -> edit(number));
        }
    }

    /** Opens the wheels of one rak'a, counted from 0. */
    private void edit(int number) {
        Night.Part part = rakaat.get(number);
        DialogVersesBinding form = DialogVersesBinding.inflate(LayoutInflater.from(getContext()));
        form.from.show(index, new NightForm(0, index.verses()), part.start() + 1);
        form.to.show(index, new NightForm(part.start(), index.verses()), part.end());
        int[] first = {part.start() + 1};
        form.from.chooseStart(() -> {
            int start = form.from.verse();
            Surah surah = index.surahOf(start);
            int end = form.to.verse();
            form.to.show(index, new NightForm(start - 1, index.verses()), end);
            // Another surah, or a start after the end: until the end of the surah.
            if (!surah.equals(index.surahOf(first[0])) || end < start) {
                form.to.select(surah.end());
            }
            first[0] = start;
        });
        new MaterialAlertDialogBuilder(getContext())
                .setTitle(getContext().getString(R.string.rakaa, number + 1))
                .setView(form.getRoot())
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(
                        R.string.save,
                        (dialog, button) -> {
                            int start = form.from.verse() - 1;
                            int end = Math.max(form.to.verse(), start + 1);
                            rakaat.set(number, new Night.Part(start, end));
                            showRows();
                            onChange.run();
                        })
                .show();
    }

    // State

    @Override
    protected Parcelable onSaveInstanceState() {
        ArrayList<Integer> ends = new ArrayList<>();
        for (Night.Part part : rakaat) {
            ends.add(part.start());
            ends.add(part.end());
        }
        Bundle state = new Bundle();
        state.putParcelable(PARENT, super.onSaveInstanceState());
        state.putIntegerArrayList(ENDS, ends);
        state.putIntegerArrayList(SHOWN, new ArrayList<>(shown));
        if (named) {
            state.putString(PRAYER, prayer == null ? "" : prayer.name());
        }
        return state;
    }

    @Override
    protected void onRestoreInstanceState(Parcelable saved) {
        Bundle state = (Bundle) saved;
        super.onRestoreInstanceState(BundleCompat.getParcelable(state, PARENT, Parcelable.class));
        List<Integer> ends = state.getIntegerArrayList(ENDS);
        rakaat.clear();
        for (int i = 0; i < ends.size(); i += 2) {
            rakaat.add(new Night.Part(ends.get(i), ends.get(i + 1)));
        }
        shown.clear();
        shown.addAll(state.getIntegerArrayList(SHOWN));
        String name = state.getString(PRAYER);
        named = name != null;
        prayer = name == null || name.isEmpty() ? null : Prayer.valueOf(name);
    }
}
