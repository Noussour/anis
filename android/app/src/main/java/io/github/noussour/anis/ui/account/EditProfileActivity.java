package io.github.noussour.anis.ui.account;

import android.os.Bundle;
import android.widget.Toast;
import com.google.android.material.textfield.TextInputLayout;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.AccountRepository.EmailTakenException;
import io.github.noussour.anis.databinding.ActivityEditProfileBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.domain.AccountForm;
import io.github.noussour.anis.domain.AccountForm.Field;
import io.github.noussour.anis.domain.City;
import io.github.noussour.anis.ui.Fields;
import io.github.noussour.anis.ui.MemberScreen;
import io.github.noussour.anis.ui.prayer.Reminder;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Changes the name, email, city and school of the person who is logged in. */
public class EditProfileActivity extends MemberScreen {
    private static final String FILLED = "filled";

    private final Map<Field, TextInputLayout> fields = new EnumMap<>(Field.class);
    private ActivityEditProfileBinding views;
    private List<City> cities;
    private Account account;
    private boolean filled;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityEditProfileBinding.inflate(getLayoutInflater());
        show(views.getRoot(), views.toolbar);
        fields.put(Field.NAME, views.nameLayout);
        fields.put(Field.EMAIL, views.emailLayout);
        cities = app.prayers().cities();
        Fields.fillCities(views.city, cities, app.settings().city());
        filled = savedInstanceState != null && savedInstanceState.getBoolean(FILLED);
        views.submit.setEnabled(false);
        views.submit.setOnClickListener(view -> submit());
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean(FILLED, filled);
    }

    @Override
    protected void onAccount(Account account) {
        this.account = account;
        views.submit.setEnabled(true);
        if (filled) {
            return; // Keep what the person is typing.
        }
        filled = true;
        views.name.setText(account.name());
        views.email.setText(account.email());
        Fields.fillCities(views.city, cities, account.city());
        SchoolChoice.select(views.school, account.school());
    }

    private void submit() {
        String name = Fields.text(views.name);
        String email = Fields.text(views.email);
        if (!Fields.report(fields, AccountForm.profile(name, email))) {
            return;
        }
        String city = cities.get(views.city.getSelectedItemPosition()).code();
        Account changed =
                new Account(account.id(), name, email, city, SchoolChoice.selected(views.school));
        load(
                () -> {
                    app.accounts().update(changed);
                    return changed;
                },
                saved -> {
                    // The city of the prayer times may be another one, chosen on their screen.
                    if (!saved.city().equals(account.city())) {
                        Reminder.useCity(app, saved.city());
                    }
                    Toast.makeText(this, R.string.profile_saved, Toast.LENGTH_SHORT).show();
                    finish();
                });
    }

    @Override
    protected void onFailure(Exception e) {
        if (e instanceof EmailTakenException) {
            views.emailLayout.setError(getString(R.string.problem_email_taken));
            views.emailLayout.requestFocus();
        } else {
            super.onFailure(e);
        }
    }
}
