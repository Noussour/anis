package io.github.noussour.anis.ui.welcome;

import android.content.Intent;
import android.os.Bundle;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import io.github.noussour.anis.databinding.ActivityWelcomeBinding;
import io.github.noussour.anis.ui.Insets;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.account.LoginActivity;
import io.github.noussour.anis.ui.home.HomeActivity;

/**
 * First screen, in one page: what Anis is for (FR-082). It asks for no permission. Later launches
 * go straight to Home.
 */
public class WelcomeActivity extends Screen {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (app.settings().welcomeSeen()) {
            openHome();
            return;
        }
        ActivityWelcomeBinding views = ActivityWelcomeBinding.inflate(getLayoutInflater());
        setContentView(views.getRoot());
        Insets.pad(views.getRoot());
        darkenStatusBar();
        ActivityResultLauncher<Intent> login =
                registerForActivityResult(
                        new ActivityResultContracts.StartActivityForResult(),
                        result -> {
                            if (result.getResultCode() == RESULT_OK) {
                                openHome();
                            }
                        });
        views.start.setOnClickListener(view -> openHome());
        views.login.setOnClickListener(view -> login.launch(new Intent(this, LoginActivity.class)));
    }

    private void openHome() {
        app.settings().setWelcomeSeen();
        startActivity(new Intent(this, HomeActivity.class));
        finish();
    }
}
