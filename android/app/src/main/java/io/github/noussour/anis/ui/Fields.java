package io.github.noussour.anis.ui;

import android.text.Editable;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import com.google.android.material.slider.Slider;
import com.google.android.material.textfield.TextInputLayout;
import io.github.noussour.anis.R;
import io.github.noussour.anis.domain.City;
import io.github.noussour.anis.domain.Problem;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;

/** Small helpers for forms. */
public final class Fields {
    private Fields() {}

    public static String text(EditText field) {
        Editable text = field.getText();
        return text == null ? "" : text.toString();
    }

    /** Passwords stay out of strings, which would live in memory until the system cleans it. */
    public static char[] password(EditText field) {
        Editable text = field.getText();
        char[] password = new char[text == null ? 0 : text.length()];
        if (text != null) {
            text.getChars(0, password.length, password, 0);
        }
        return password;
    }

    /**
     * Shows each problem under its field, clears the others and moves to the first wrong one.
     * Returns true when there is no problem. {@code fields} is in the order of the screen.
     */
    public static <F> boolean report(Map<F, TextInputLayout> fields, Map<F, Problem> problems) {
        TextInputLayout first = null;
        for (Map.Entry<F, TextInputLayout> field : fields.entrySet()) {
            Problem problem = problems.get(field.getKey());
            TextInputLayout layout = field.getValue();
            if (problem == null) {
                layout.setError(null);
                continue;
            }
            layout.setError(new Words(layout.getContext()).problem(problem));
            if (first == null) {
                first = layout;
            }
        }
        if (first != null) {
            first.requestFocus();
        }
        return problems.isEmpty();
    }

    public static void fill(Spinner spinner, List<String> choices, int selected) {
        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(spinner.getContext(), R.layout.item_choice, choices);
        adapter.setDropDownViewResource(R.layout.item_choice);
        spinner.setAdapter(adapter);
        spinner.setSelection(selected);
    }

    /** Whole values only. {@code onChange} runs while the person moves the slider. */
    public static void slide(Slider slider, int from, int to, int value, IntConsumer onChange) {
        slider.setValueFrom(from);
        slider.setValueTo(to);
        slider.setStepSize(1);
        slider.setValue(value);
        slider.addOnChangeListener((view, chosen, byPerson) -> onChange.accept((int) chosen));
    }

    public static void fillCities(Spinner spinner, List<City> cities, String selected) {
        Words words = new Words(spinner.getContext());
        List<String> names = new ArrayList<>();
        int position = 0;
        for (City city : cities) {
            if (city.code().equals(selected)) {
                position = names.size();
            }
            names.add(city.code() + "  " + words.city(city));
        }
        fill(spinner, names, position);
    }
}
