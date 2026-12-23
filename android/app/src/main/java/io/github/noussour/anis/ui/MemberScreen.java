package io.github.noussour.anis.ui;

import android.content.Intent;
import android.os.Bundle;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.ui.account.LoginActivity;

/**
 * A screen that needs an account. A guest sees the login screen first and comes back here after it,
 * or returns to the previous screen when they give up.
 */
public abstract class MemberScreen extends Screen {
    private ActivityResultLauncher<Intent> login;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        login =
                registerForActivityResult(
                        new ActivityResultContracts.StartActivityForResult(),
                        result -> {
                            if (result.getResultCode() != RESULT_OK) {
                                finish();
                            }
                        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isFinishing()) {
            return;
        }
        load(
                () -> app.accounts().current(),
                account -> {
                    if (account == null) {
                        onGuest();
                    } else {
                        onAccount(account);
                    }
                });
    }

    /** A screen that has something to show without an account does it here. */
    protected void onGuest() {
        login.launch(new Intent(this, LoginActivity.class));
    }

    /** Called every time the screen appears, with the person who is logged in. */
    protected abstract void onAccount(Account account);
}
