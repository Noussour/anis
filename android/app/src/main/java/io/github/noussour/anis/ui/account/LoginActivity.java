package io.github.noussour.anis.ui.account;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import com.google.android.material.textfield.TextInputLayout;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ActivityLoginBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.domain.AccountForm;
import io.github.noussour.anis.domain.AccountForm.Field;
import io.github.noussour.anis.ui.Fields;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.prayer.Reminder;
import java.util.EnumMap;
import java.util.Map;

/** Answers RESULT_OK once someone is logged in, here or through a new account. */
public class LoginActivity extends Screen {
    private final Map<Field, TextInputLayout> fields = new EnumMap<>(Field.class);
    private ActivityLoginBinding views;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityLoginBinding.inflate(getLayoutInflater());
        show(views.getRoot(), views.toolbar);
        fields.put(Field.EMAIL, views.emailLayout);
        fields.put(Field.PASSWORD, views.passwordLayout);

        ActivityResultLauncher<Intent> signUp =
                registerForActivityResult(
                        new ActivityResultContracts.StartActivityForResult(),
                        result -> {
                            if (result.getResultCode() == RESULT_OK) {
                                setResult(RESULT_OK);
                                finish();
                            }
                        });
        views.signUp.setOnClickListener(
                view -> signUp.launch(new Intent(this, SignUpActivity.class)));
        views.submit.setOnClickListener(view -> submit());
        if (savedInstanceState != null) {
            leaveIfLoggedIn();
        }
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
        String email = Fields.text(views.email);
        char[] password = Fields.password(views.password);
        views.refused.setVisibility(View.GONE);
        if (!Fields.report(fields, AccountForm.logIn(email, password))) {
            return;
        }
        views.submit.setEnabled(false); // Checking a password takes about a second.
        load(
                () -> {
                    if (!app.accounts().logIn(email, password)) {
                        return null;
                    }
                    Account account = app.accounts().current();
                    if (!app.settings().cityFollows()) {
                        Reminder.useCity(app, account.city());
                    }
                    return account;
                },
                this::onAnswer);
    }

    private void onAnswer(Account account) {
        views.submit.setEnabled(true);
        if (account == null) {
            // One message for both cases: it must not reveal whether the email exists.
            views.refused.setVisibility(View.VISIBLE);
            return;
        }
        Toast.makeText(this, getString(R.string.login_done, account.name()), Toast.LENGTH_SHORT)
                .show();
        setResult(RESULT_OK);
        finish();
    }

    @Override
    protected void onFailure(Exception e) {
        views.submit.setEnabled(true);
        super.onFailure(e);
    }
}
