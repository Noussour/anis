package io.github.noussour.anis.ui.khatma;

import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import androidx.core.os.BundleCompat;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.MushafIndex;
import io.github.noussour.anis.data.Surah;
import io.github.noussour.anis.databinding.ViewVersePickerBinding;
import io.github.noussour.anis.domain.NightForm;
import io.github.noussour.anis.ui.Words;

/**
 * Where did you stop? The wheels only offer verses that fit this night, so a wrong place cannot be
 * chosen.
 */
public final class VersePicker extends LinearLayout {
    private static final String PARENT = "parent";
    private static final String VERSE = "verse";
    private static final int TEXT_SIZE = 18;

    private final ViewVersePickerBinding views;
    private MushafIndex index;
    private int first;
    private int last;

    /** Whether another surah opens at its first verse, and not at its last one. */
    private boolean opensAtStart;

    private Runnable onChosen = () -> {};

    /** Chosen verse, by its place in the mushaf. 0 until {@link #show}. */
    private int verse;

    public VersePicker(Context context, AttributeSet attributes) {
        super(context, attributes);
        views = ViewVersePickerBinding.inflate(LayoutInflater.from(context), this);
        views.pickerSurah.setWrapSelectorWheel(false);
        setUp(views.pickerSurah);
        setUp(views.pickerVerse);
        views.pickerSurah.setContentDescription(context.getString(R.string.night_surah));
        views.pickerVerse.setContentDescription(context.getString(R.string.night_verse));
        views.pickerSurah.setOnValueChangedListener((picker, old, number) -> {
            // The end of the surah is the most common place to stop.
            Surah chosen = index.surahs().get(number - 1);
            select(opensAtStart ? chosen.firstVerse() : chosen.end());
            onChosen.run();
        });
        views.pickerVerse.setOnValueChangedListener((picker, old, number) -> {
            verse = surah().start() + number;
            onChosen.run();
        });
    }

    /** For the verse where something starts. {@code action} runs after each choice. */
    public void chooseStart(Runnable action) {
        opensAtStart = true;
        onChosen = action;
    }

    /** The chosen line is a field inside the wheel, which follows the alignment of the theme. */
    private static void setUp(NumberPicker wheel) {
        for (int i = 0; i < wheel.getChildCount(); i++) {
            wheel.getChildAt(i).setTextAlignment(TEXT_ALIGNMENT_CENTER);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            wheel.setTextSize(
                    TypedValue.applyDimension(
                            TypedValue.COMPLEX_UNIT_SP,
                            TEXT_SIZE,
                            wheel.getResources().getDisplayMetrics()));
        }
    }

    /** Offers the verses of a night. A choice made before the phone was turned stays. */
    public void show(MushafIndex index, NightForm limits, int proposed) {
        this.index = index;
        first = Math.min(limits.start() + 1, limits.limit());
        last = limits.limit();
        Words words = new Words(getContext());
        int from = index.surahOf(first).number();
        int to = index.surahOf(last).number();
        String[] names = new String[to - from + 1];
        for (int number = from; number <= to; number++) {
            names[number - from] = words.surah(index.surahs().get(number - 1));
        }
        NumberPicker picker = views.pickerSurah;
        picker.setDisplayedValues(null);
        picker.setMinValue(from);
        picker.setMaxValue(to);
        picker.setDisplayedValues(names);
        select(verse == 0 ? proposed : verse);
    }

    public int verse() {
        // A number still being typed counts.
        views.pickerVerse.clearFocus();
        return verse;
    }

    /** Moves both wheels, to the nearest verse that may be chosen. */
    public void select(int wanted) {
        verse = Math.max(first, Math.min(wanted, last));
        Surah surah = surah();
        views.pickerSurah.setValue(surah.number());
        views.pickerVerse.setMinValue(Math.max(first - surah.start(), 1));
        views.pickerVerse.setMaxValue(Math.min(last, surah.end()) - surah.start());
        views.pickerVerse.setValue(verse - surah.start());
        views.pickerVerse.setWrapSelectorWheel(false);
    }

    private Surah surah() {
        return index.surahOf(verse);
    }

    @Override
    protected Parcelable onSaveInstanceState() {
        Bundle state = new Bundle();
        state.putParcelable(PARENT, super.onSaveInstanceState());
        state.putInt(VERSE, verse);
        return state;
    }

    @Override
    protected void onRestoreInstanceState(Parcelable saved) {
        Bundle state = (Bundle) saved;
        super.onRestoreInstanceState(BundleCompat.getParcelable(state, PARENT, Parcelable.class));
        verse = state.getInt(VERSE);
    }
}
