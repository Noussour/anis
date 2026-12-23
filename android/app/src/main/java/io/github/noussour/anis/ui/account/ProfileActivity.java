package io.github.noussour.anis.ui.account;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.AccountRepository.Deletion;
import io.github.noussour.anis.databinding.ActivityProfileBinding;
import io.github.noussour.anis.databinding.DialogPasswordBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.ui.Fields;
import io.github.noussour.anis.ui.MemberScreen;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.group.GroupsActivity;
import io.github.noussour.anis.ui.home.HomeActivity;
import io.github.noussour.anis.ui.settings.SettingsActivity;

/** The account of the person who is logged in, and what they can do with it. */
public class ProfileActivity extends MemberScreen {
    private ActivityProfileBinding views;
    private Account account;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityProfileBinding.inflate(getLayoutInflater());
        showSection(views.getRoot(), views.sections.getRoot(), R.id.section_profile);
        views.groups.setOnClickListener(view -> open(GroupsActivity.class));
        views.edit.setOnClickListener(view -> open(EditProfileActivity.class));
        views.password.setOnClickListener(view -> open(ChangePasswordActivity.class));
        views.settings.setOnClickListener(view -> open(SettingsActivity.class));
        views.logout.setOnClickListener(view -> logOut());
        views.delete.setOnClickListener(view -> askForPassword());
    }

    @Override
    protected void onAccount(Account account) {
        this.account = account;
        Words words = new Words(this);
        views.name.setText(account.name());
        views.email.setText(account.email());
        views.details.setText(
                getString(
                        R.string.two_facts,
                        words.city(app.prayers().city(account.city())),
                        words.school(account.school())));
        views.person.setVisibility(View.VISIBLE);
    }

    private void open(Class<? extends Activity> screen) {
        startActivity(new Intent(this, screen));
    }

    private void logOut() {
        load(
                () -> {
                    app.accounts().logOut();
                    return true;
                },
                done -> leave(R.string.profile_logout_done));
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
                            (question, button) -> open(GroupsActivity.class))
                    .show();
            return;
        }
        app.drafts().clear(account.id());
        app.settings().forget(account.id());
        leave(R.string.delete_account_done);
    }

    /** Clears the screens below, so that Back cannot return to a restricted one. */
    private void leave(int message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        Intent home = new Intent(this, HomeActivity.class);
        home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(home);
        finish();
    }
}
