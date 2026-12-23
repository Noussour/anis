package io.github.noussour.anis.ui.welcome;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import io.github.noussour.anis.databinding.ActivityWelcomeBinding;
import io.github.noussour.anis.ui.Insets;
import io.github.noussour.anis.ui.plan.PlanActivity;

/** First screen. Later launches go straight to the plan. */
public class WelcomeActivity extends AppCompatActivity {
    private static final String PREFERENCES = "app";
    private static final String KEY_SEEN = "welcomeSeen";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SharedPreferences preferences = getSharedPreferences(PREFERENCES, MODE_PRIVATE);
        if (preferences.getBoolean(KEY_SEEN, false)) {
            openPlan();
            return;
        }
        EdgeToEdge.enable(this);
        ActivityWelcomeBinding views = ActivityWelcomeBinding.inflate(getLayoutInflater());
        setContentView(views.getRoot());
        Insets.padForSystemBars(views.getRoot());
        views.start.setOnClickListener(view -> {
            preferences.edit().putBoolean(KEY_SEEN, true).apply();
            openPlan();
        });
    }

    private void openPlan() {
        startActivity(new Intent(this, PlanActivity.class));
        finish();
    }
}
