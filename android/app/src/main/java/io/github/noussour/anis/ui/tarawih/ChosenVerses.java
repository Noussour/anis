package io.github.noussour.anis.ui.tarawih;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.MushafIndex;
import io.github.noussour.anis.data.Surah;
import io.github.noussour.anis.databinding.DialogVersesBinding;
import io.github.noussour.anis.databinding.ItemChosenBinding;
import io.github.noussour.anis.databinding.ViewChosenVersesBinding;
import io.github.noussour.anis.domain.Night;
import io.github.noussour.anis.domain.NightForm;
import io.github.noussour.anis.ui.Words;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** The verses of each rak'a, for a prayer outside a khatma (FR-058). Any verses, in any order. */
public final class ChosenVerses extends LinearLayout {
    private final ViewChosenVersesBinding views;
    private final List<Night.Part> rakaat = new ArrayList<>();
    private MushafIndex index;
    private Consumer<List<Night.Part>> onChange;

    public ChosenVerses(Context context, AttributeSet attributes) {
        super(context, attributes);
        setOrientation(VERTICAL);
        views = ViewChosenVersesBinding.inflate(LayoutInflater.from(context), this);
        views.add.setOnClickListener(view -> edit(rakaat.size()));
    }

    void show(MushafIndex mushaf, List<Night.Part> chosen, Consumer<List<Night.Part>> whenChanged) {
        index = mushaf;
        onChange = whenChanged;
        rakaat.clear();
        rakaat.addAll(chosen);
        showRows();
    }

    private void showRows() {
        Words words = new Words(getContext());
        views.rows.removeAllViews();
        for (int i = 0; i < rakaat.size(); i++) {
            int number = i;
            ItemChosenBinding row =
                    ItemChosenBinding.inflate(LayoutInflater.from(getContext()), views.rows, true);
            String verses =
                    words.range(index, Night.chosen(List.of(rakaat.get(i)), index.verses()));
            String name = getContext().getString(R.string.rakaa, i + 1);
            row.number.setText(words.number(i + 1));
            row.verses.setText(verses);
            row.verses.setContentDescription(name + ", " + verses);
            row.verses.setOnClickListener(view -> edit(number));
            row.remove.setContentDescription(getContext().getString(R.string.verses_remove, i + 1));
            row.remove.setOnClickListener(view -> {
                rakaat.remove(number);
                changed();
            });
        }
        views.add.setText(rakaat.isEmpty() ? R.string.verses_choose : R.string.verses_add);
        views.none.setVisibility(rakaat.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void changed() {
        showRows();
        onChange.accept(List.copyOf(rakaat));
    }

    /** Opens the wheels of one rak'a, counted from 0. The one after the last is new. */
    private void edit(int number) {
        boolean isNew = number == rakaat.size();
        // Short surahs are the last ones, and the first choice of a new rak'a is there.
        Surah last = index.surahs().get(index.surahs().size() - 1);
        Night.Part part = isNew ? new Night.Part(last.start(), last.end()) : rakaat.get(number);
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
                            Night.Part chosen =
                                    new Night.Part(start, Math.max(form.to.verse(), start + 1));
                            if (isNew) {
                                rakaat.add(chosen);
                            } else {
                                rakaat.set(number, chosen);
                            }
                            changed();
                        })
                .show();
    }
}
