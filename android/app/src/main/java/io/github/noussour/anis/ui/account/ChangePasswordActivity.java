package io.github.noussour.anis.ui.account;

import android.os.Bundle;
import android.widget.Toast;
import com.google.android.material.textfield.TextInputLayout;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ActivityChangePasswordBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.domain.AccountForm;
import io.github.noussour.anis.domain.AccountForm.Field;
import io.github.noussour.anis.ui.Fields;
import io.github.noussour.anis.ui.MemberScreen;
import java.util.EnumMap;
import java.util.Map;

/** Replaces the password after checking the current one. */
public class ChangePasswordActivity extends MemberScreen {
    private final Map<Field, TextInputLayout> fields = new EnumMap<>(Field.class);
    private ActivityChangePasswordBinding views;
    private Account account;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityChangePasswordBinding.inflate(getLayoutInflater());
        show(views.getRoot(), views.toolbar);
        fields.put(Field.CURRENT_PASSWORD, views.currentLayout);
        fields.put(Field.PASSWORD, views.passwordLayout);
        fields.put(Field.CONFIRMATION, views.confirmationLayout);
        views.submit.setEnabled(false);
        views.submit.setOnClickListener(view -> submit());
    }

    @Override
    protected void onAccount(Account account) {
        this.account = account;
        views.submit.setEnabled(true);
    }

    private void submit() {
        char[] current = Fields.password(views.current);
        char[] password = Fields.password(views.password);
        char[] confirmation = Fields.password(views.confirmation);
        if (!Fields.report(fields, AccountForm.password(current, password, confirmation))) {
            return;
        }
        views.submit.setEnabled(false);
        load(
                () -> app.accounts().changePassword(account.id(), current, password),
                changed -> {
                    if (changed) {
                        Toast.makeText(this, R.string.password_done, Toast.LENGTH_SHORT).show();
                        finish();
                        return;
                    }
                    views.submit.setEnabled(true);
                    views.currentLayout.setError(getString(R.string.problem_wrong_password));
                    views.currentLayout.requestFocus();
                });
    }

    @Override
    protected void onFailure(Exception e) {
        views.submit.setEnabled(true);
        super.onFailure(e);
    }
}
