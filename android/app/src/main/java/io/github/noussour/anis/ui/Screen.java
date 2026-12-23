package io.github.noussour.anis.ui;

import android.content.Context;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import androidx.activity.EdgeToEdge;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.QuranDatabase;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** What every activity of Anis shares: edges, the Back arrow and work away from the main thread. */
public abstract class Screen extends AppCompatActivity {
    protected App app;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(Language.apply(base));
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // The window starts with the direction of the phone, which may speak another language.
        getWindow()
                .getDecorView()
                .setLayoutDirection(getResources().getConfiguration().getLayoutDirection());
        EdgeToEdge.enable(this);
        app = App.of(this);
    }

    /** Shows the layout of a screen that has a Back arrow. */
    protected final void show(View root, MaterialToolbar toolbar) {
        setContentView(root);
        Insets.pad(root);
        toolbar.setNavigationOnClickListener(view -> getOnBackPressedDispatcher().onBackPressed());
    }

    /** Like {@link #show}, for a screen that starts in the night sky and ends on {@code bottom}. */
    protected final void showSky(View root, MaterialToolbar toolbar, View bottom) {
        show(root, toolbar);
        Insets.pad(root, bottom);
        darkenStatusBar();
    }

    /** The sky is dark in both themes, so the clock and the battery are always light on it. */
    protected final void darkenStatusBar() {
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);
    }

    /** Shows the layout of one of the five main screens. */
    protected final void showSection(
            View root,
            com.google.android.material.bottomnavigation.BottomNavigationView bar,
            int section) {
        setContentView(root);
        Insets.pad(root, bar);
        Sections.attach(this, bar, section);
    }

    /**
     * Runs {@code work} in the background, then {@code then} on the main thread, unless the screen
     * was closed meanwhile.
     */
    protected final <T> void load(Callable<T> work, Consumer<T> then) {
        app.background()
                .execute(() -> {
                    T result;
                    try {
                        result = work.call();
                    } catch (Exception e) {
                        // The type is enough. A message could hold personal data.
                        Log.e(getLocalClassName(), "failed: " + e.getClass().getName());
                        runOnUiThread(() -> ifOpen(() -> onFailure(e)));
                        return;
                    }
                    runOnUiThread(() -> ifOpen(() -> then.accept(result)));
                });
    }

    /** Called on the main thread when the work of {@link #load} did not end well. */
    protected void onFailure(Exception e) {
        int title = R.string.failure_title;
        int message = R.string.failure_body;
        if (e instanceof SecurityException) {
            message = R.string.not_allowed;
        } else if (e instanceof QuranDatabase.TextMismatchException) { // AC-040-1.
            title = R.string.quran_failure_title;
            message = R.string.quran_failure_body;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(R.string.close, null)
                .show();
    }

    private void ifOpen(Runnable action) {
        if (!isDestroyed() && !isFinishing()) {
            action.run();
        }
    }
}
