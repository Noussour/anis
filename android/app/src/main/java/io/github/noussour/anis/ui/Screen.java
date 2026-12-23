package io.github.noussour.anis.ui;

import android.os.Bundle;
import android.util.Log;
import android.view.View;
import androidx.activity.EdgeToEdge;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** What every activity of Anis shares: edges, the Back arrow and work away from the main thread. */
public abstract class Screen extends AppCompatActivity {
    protected App app;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        app = App.of(this);
    }

    /** Shows the layout of a screen that has a Back arrow. */
    protected final void show(View root, MaterialToolbar toolbar) {
        setContentView(root);
        Insets.pad(root);
        toolbar.setNavigationOnClickListener(view -> getOnBackPressedDispatcher().onBackPressed());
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
        int message = e instanceof SecurityException ? R.string.not_allowed : R.string.failure_body;
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.failure_title)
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
