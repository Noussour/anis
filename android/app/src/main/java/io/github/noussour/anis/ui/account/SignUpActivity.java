package io.github.noussour.anis.ui.account;

import android.os.Bundle;
import android.widget.Toast;
import com.google.android.material.textfield.TextInputLayout;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.AccountRepository.EmailTakenException;
import io.github.noussour.anis.databinding.ActivitySignUpBinding;
import io.github.noussour.anis.domain.AccountForm;
import io.github.noussour.anis.domain.AccountForm.Field;
import io.github.noussour.anis.domain.City;
import io.github.noussour.anis.domain.School;
import io.github.noussour.anis.ui.Fields;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.prayer.Reminder;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Creates an account and logs in. */
public class SignUpActivity extends Screen {
    private final Map<Field, TextInputLayout> fields = new EnumMap<>(Field.class);
    private ActivitySignUpBinding views;
    private List<City> cities;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivitySignUpBinding.inflate(getLayoutInflater());
        show(views.getRoot(), views.toolbar);
        fields.put(Field.NAME, views.nameLayout);
        fields.put(Field.EMAIL, views.emailLayout);
        fields.put(Field.PASSWORD, views.passwordLayout);
        fields.put(Field.CONFIRMATION, views.confirmationLayout);
        cities = app.prayers().cities();
        Fields.fillCities(views.city, cities, app.settings().city());
        if (savedInstanceState == null) {
            SchoolChoice.select(views.school, School.MALIKI);
        } else {
            leaveIfLoggedIn();
        }
        views.submit.setOnClickListener(view -> submit());
    }

    /**
     * The phone may have been turned while the password was hashed. That work goes on, and this one
     * comes after it.
     */
    private void leaveIfLoggedIn() {
        load(
                () -> app.accounts().current() != null,
                loggedIn -> {
                    if (loggedIn) {
                        setResult(RESULT_OK);
                        finish();
                    }
                });
    }

    private void submit() {
        String name = Fields.text(views.name);
        String email = Fields.text(views.email);
        char[] password = Fields.password(views.password);
        char[] confirmation = Fields.password(views.confirmation);
        if (!Fields.report(fields, AccountForm.signUp(name, email, password, confirmation))) {
            return;
        }
        String city = cities.get(views.city.getSelectedItemPosition()).code();
        School school = SchoolChoice.selected(views.school);
        views.submit.setEnabled(false);
        load(
                () -> {
                    long id = app.accounts().signUp(name, email, password, city, school);
                    Reminder.useCity(app, city);
                    return id;
                },
                id -> {
                    Toast.makeText(this, R.string.sign_up_done, Toast.LENGTH_SHORT).show();
                    setResult(RESULT_OK);
                    finish();
                });
    }

    @Override
    protected void onFailure(Exception e) {
        views.submit.setEnabled(true);
        if (e instanceof EmailTakenException) {
            views.emailLayout.setError(getString(R.string.problem_email_taken));
            views.emailLayout.requestFocus();
        } else {
            super.onFailure(e);
        }
    }
}
