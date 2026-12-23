package io.github.noussour.anis.ui.account;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.AccountRepository.Deletion;
import io.github.noussour.anis.data.AccountRepository.EmailTakenException;
import io.github.noussour.anis.databinding.ActivityEditProfileBinding;
import io.github.noussour.anis.databinding.DialogPasswordBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.domain.AccountForm;
import io.github.noussour.anis.domain.AccountForm.Field;
import io.github.noussour.anis.domain.City;
import io.github.noussour.anis.ui.Fields;
import io.github.noussour.anis.ui.MemberScreen;
import io.github.noussour.anis.ui.group.GroupsActivity;
import io.github.noussour.anis.ui.prayer.Reminder;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Changes the details of the person who is logged in, or deletes the account. */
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
        views.delete.setOnClickListener(view -> askForPassword());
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

    private void askForPassword() {
        if (account == null) {
            return;
        }
        DialogPasswordBinding form = DialogPasswordBinding.inflate(getLayoutInflater());
        AlertDialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.delete_account_title)
                        .setMessage(R.string.delete_account_body)
                        .setView(form.getRoot())
                        .setNegativeButton(R.string.cancel, null)
                        .setPositiveButton(R.string.delete, null)
                        .show();
        // Replaces the default click, which closes the dialog even with a wrong password.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(button -> {
                    button.setEnabled(false);
                    char[] password = Fields.password(form.password);
                    load(
                            () -> app.accounts().delete(account.id(), password),
                            result -> {
                                button.setEnabled(true);
                                onDeletion(result, dialog, form);
                            });
                });
    }

    private void onDeletion(Deletion result, AlertDialog dialog, DialogPasswordBinding form) {
        if (result == Deletion.WRONG_PASSWORD) {
            form.passwordLayout.setError(getString(R.string.problem_wrong_password));
            return;
        }
        dialog.dismiss();
        if (result == Deletion.LEADS_A_GROUP) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.delete_account_leader_title)
                    .setMessage(R.string.delete_account_leader_body)
                    .setNegativeButton(R.string.close, null)
                    .setPositiveButton(
                            R.string.delete_account_leader_action,
                            (question, button) ->
                                    startActivity(new Intent(this, GroupsActivity.class)))
                    .show();
            return;
        }
        app.drafts().clear(account.id());
        app.settings().forget(account.id());
        ProfileActivity.leave(this, R.string.delete_account_done);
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
