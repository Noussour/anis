package io.github.noussour.anis.ui.account;

import android.os.Bundle;
import android.widget.Button;
import androidx.activity.result.ActivityResultLauncher;
import io.github.noussour.anis.App;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.prayer.CityActivity;

/** The city of a form: a button that names it and opens the list. Made in {@code onCreate}. */
final class CityField {
    private static final String STATE = "city";

    private final App app;
    private final Button button;
    private String code;

    CityField(Screen screen, Button button, Bundle state) {
        app = (App) screen.getApplication();
        this.button = button;
        ActivityResultLauncher<String> list =
                screen.registerForActivityResult(
                        new CityActivity.Pick(),
                        chosen -> {
                            if (chosen != null) {
                                set(chosen);
                            }
                        });
        button.setOnClickListener(view -> list.launch(code));
        set(state == null ? app.settings().city() : state.getString(STATE));
    }

    void set(String code) {
        this.code = code;
        button.setText(new Words(button.getContext()).city(app.prayers().city(code)));
    }

    String code() {
        return code;
    }

    void save(Bundle state) {
        state.putString(STATE, code);
    }
}
