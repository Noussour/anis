package io.github.noussour.anis.ui;

import android.content.Context;
import android.content.res.TypedArray;
import android.os.Bundle;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import androidx.core.os.BundleCompat;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ViewStepperBinding;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;

/** A number with a button to lower it and one to raise it. It never leaves its limits. */
public final class StepperView extends LinearLayout {
    private static final String PARENT = "parent";
    private static final String VALUE = "value";
    private static final int REPEAT_MILLIS = 80;

    private final ViewStepperBinding views;
    private final int from;
    private final int to;
    private final int step;
    private IntFunction<String> words;
    private IntConsumer onChange = value -> {};
    private int value;

    public StepperView(Context context, AttributeSet attributes) {
        super(context, attributes);
        views = ViewStepperBinding.inflate(LayoutInflater.from(context), this);
        words = new Words(context)::number;
        TypedArray values = context.obtainStyledAttributes(attributes, R.styleable.StepperView);
        CharSequence label = values.getText(R.styleable.StepperView_android_text);
        from = values.getInt(R.styleable.StepperView_from, 0);
        to = values.getInt(R.styleable.StepperView_to, Integer.MAX_VALUE);
        step = values.getInt(R.styleable.StepperView_step, 1);
        views.stepperLabel.setText(label);
        views.stepperLabel.setCompoundDrawablesRelativeWithIntrinsicBounds(
                values.getResourceId(R.styleable.StepperView_icon, 0), 0, 0, 0);
        values.recycle();
        views.stepperLess.setContentDescription(context.getString(R.string.less, label));
        views.stepperMore.setContentDescription(context.getString(R.string.more, label));
        views.stepperLess.setOnClickListener(view -> move(-step));
        views.stepperMore.setOnClickListener(view -> move(step));
        repeat(views.stepperLess, -step);
        repeat(views.stepperMore, step);
        setGravity(Gravity.CENTER_VERTICAL);
        setMinimumHeight(getResources().getDimensionPixelSize(R.dimen.size_row));
        LargeText.wrap(this, views.stepperLabel);
        setValue(from);
    }

    /** How to write a value, when a plain number is not enough. */
    public void setWords(IntFunction<String> words) {
        this.words = words;
        setValue(value);
    }

    /** Runs after each change by the person. */
    public void setOnChange(IntConsumer onChange) {
        this.onChange = onChange;
    }

    public int value() {
        return value;
    }

    public void setValue(int value) {
        this.value = Math.max(from, Math.min(value, to));
        views.stepperValue.setText(words.apply(this.value));
        views.stepperLess.setEnabled(this.value > from);
        views.stepperMore.setEnabled(this.value < to);
    }

    private void move(int by) {
        // From 47 minutes, one step goes to 45 or 50.
        int next = by > 0 ? (value - from) / step + 1 : (value - from - 1) / step;
        setValue(from + next * step);
        onChange.accept(value);
    }

    /** A finger that stays on the button goes on, as far as a year of days. */
    private void repeat(View button, int by) {
        Runnable next =
                new Runnable() {
                    @Override
                    public void run() {
                        if (button.isPressed()) {
                            move(by);
                            button.postDelayed(this, REPEAT_MILLIS);
                        }
                    }
                };
        button.setOnLongClickListener(view -> {
            next.run();
            return true;
        });
    }

    @Override
    protected Parcelable onSaveInstanceState() {
        Bundle state = new Bundle();
        state.putParcelable(PARENT, super.onSaveInstanceState());
        state.putInt(VALUE, value);
        return state;
    }

    @Override
    protected void onRestoreInstanceState(Parcelable saved) {
        Bundle state = (Bundle) saved;
        super.onRestoreInstanceState(BundleCompat.getParcelable(state, PARENT, Parcelable.class));
        setValue(state.getInt(VALUE));
    }
}
