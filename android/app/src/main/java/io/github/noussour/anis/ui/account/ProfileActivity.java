package io.github.noussour.anis.ui.account;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ActivityProfileBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.ui.MemberScreen;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.group.GroupsActivity;
import io.github.noussour.anis.ui.home.HomeActivity;
import io.github.noussour.anis.ui.settings.SettingsActivity;
import java.util.List;

/** The person who is logged in and what they can do, or the way to an account for a guest. */
public class ProfileActivity extends MemberScreen {
    private ActivityProfileBinding views;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityProfileBinding.inflate(getLayoutInflater());
        showSection(views.getRoot(), R.id.section_profile);
        views.groups.setOnClickListener(view -> open(GroupsActivity.class));
        views.person.setOnClickListener(view -> open(EditProfileActivity.class));
        views.editBeside.setOnClickListener(view -> open(EditProfileActivity.class));
        views.password.setOnClickListener(view -> open(ChangePasswordActivity.class));
        views.settings.setOnClickListener(view -> open(SettingsActivity.class));
        views.logout.setOnClickListener(view -> logOut());
        views.signUp.setOnClickListener(view -> open(SignUpActivity.class));
        views.login.setOnClickListener(view -> open(LoginActivity.class));
    }

    @Override
    protected void onAccount(Account account) {
        for (TextView initial : List.of(views.initial, views.initialBeside)) {
            initial.setText(Words.initial(account.name()));
        }
        for (TextView name : List.of(views.name, views.nameBeside)) {
            name.setText(account.name());
        }
        for (TextView email : List.of(views.email, views.emailBeside)) {
            email.setText(account.email());
        }
        show(true);
    }

    /** A guest finds the settings here too. */
    @Override
    protected void onGuest() {
        show(false);
    }

    private void show(boolean member) {
        int shown = member ? View.VISIBLE : View.GONE;
        views.person.setVisibility(views.getRoot().isBeside() ? View.GONE : shown);
        views.underPerson.setVisibility(views.person.getVisibility());
        views.personBeside.setVisibility(shown);
        views.guestPicture.setVisibility(member ? View.GONE : View.VISIBLE);
        views.member.setVisibility(shown);
        views.logout.setVisibility(shown);
        views.guest.setVisibility(member ? View.GONE : View.VISIBLE);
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
                done -> leave(this, R.string.profile_logout_done));
    }

    /** Clears the screens below, so that Back cannot return to a restricted one. */
    static void leave(Activity screen, int message) {
        Toast.makeText(screen, message, Toast.LENGTH_SHORT).show();
        Intent home = new Intent(screen, HomeActivity.class);
        home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        screen.startActivity(home);
        screen.finish();
    }
}
