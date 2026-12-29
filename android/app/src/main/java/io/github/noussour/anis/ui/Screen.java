package io.github.noussour.anis.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Rect;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import androidx.activity.EdgeToEdge;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;
import androidx.window.java.layout.WindowInfoTrackerCallbackAdapter;
import androidx.window.layout.WindowInfoTracker;
import androidx.window.layout.WindowLayoutInfo;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.QuranDatabase;
import io.github.noussour.anis.databinding.ScreenSectionsBinding;
import io.github.noussour.anis.ui.sky.WideScene;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** What every activity of Anis shares: edges, the Back arrow and work away from the main thread. */
public abstract class Screen extends AppCompatActivity {
    protected App app;

    private final androidx.core.util.Consumer<WindowLayoutInfo> onWindow =
            window -> setFold(Fold.in(window));
    private WindowInfoTrackerCallbackAdapter windows;
    private Rect fold;
    private int textSize;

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
        textSize = app.settings().textSize();
        windows = new WindowInfoTrackerCallbackAdapter(WindowInfoTracker.getOrCreate(this));
    }

    @Override
    protected void onPostCreate(@Nullable Bundle savedInstanceState) {
        super.onPostCreate(savedInstanceState);
        setFold(app.fold());
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (textSize != app.settings().textSize()) {
            recreate(); // Changed in the settings, above this screen.
        }
        windows.addWindowLayoutInfoListener(this, ContextCompat.getMainExecutor(this), onWindow);
    }

    @Override
    protected void onStop() {
        super.onStop();
        windows.removeWindowLayoutInfoListener(onWindow);
    }

    private void setFold(@Nullable Rect fold) {
        app.setFold(fold);
        if (!Objects.equals(fold, this.fold)) {
            this.fold = fold;
            ifOpen(() -> onFold(fold));
        }
    }

    @Nullable
    protected final Rect fold() {
        return fold;
    }

    /**
     * The phone was folded in half or opened flat. {@code fold} is null when nothing separates the
     * two halves.
     */
    protected void onFold(@Nullable Rect fold) {
        TwoPanes panes = findViewById(R.id.panes);
        if (panes != null) {
            panes.setFold(fold);
        }
        SceneList list = SceneList.in(getWindow().getDecorView());
        if (list != null) {
            list.requestLayout();
        }
    }

    /** Shows the layout of a screen that has a Back arrow. */
    protected final void show(View root, MaterialToolbar toolbar) {
        setContentView(root);
        if (showScene(root)) {
            toolbar.setBackgroundColor(Color.TRANSPARENT);
            toolbar.setTitleTextColor(getColor(R.color.anis_on_sky));
            toolbar.setNavigationIconTint(getColor(R.color.anis_on_sky));
        }
        Insets.pad(root);
        toolbar.setNavigationOnClickListener(view -> getOnBackPressedDispatcher().onBackPressed());
    }

    /** The sky is dark in both themes, so the clock and the battery are always light on it. */
    protected final void darkenStatusBar() {
        statusBarOnSky(true);
    }

    /** Switches the status bar icons for a dark sky or the screen's own theme. */
    protected final void statusBarOnSky(boolean onSky) {
        boolean light =
                !onSky
                        && (getResources().getConfiguration().uiMode
                                        & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                                != android.content.res.Configuration.UI_MODE_NIGHT_YES;
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(light);
    }

    /** Puts the night behind a list or a form that has a picture beside it. */
    private boolean showScene(View content) {
        SceneList list = SceneList.in(content);
        if (list == null || !list.isBeside()) {
            return false;
        }
        content.setBackground(new WideScene(this, true));
        darkenStatusBar();
        return true;
    }

    /** Shows the layout of one of the five main screens. */
    protected final void showSection(View content, int section) {
        ScreenSectionsBinding views = ScreenSectionsBinding.inflate(getLayoutInflater());
        // The sections keep their places in every language. Only the content follows it.
        views.sectionContent.setLayoutDirection(
                getResources().getConfiguration().getLayoutDirection());
        views.sectionContent.addView(content);
        setContentView(views.getRoot());
        showScene(content);
        Insets.pad(views.getRoot(), content, views.sections);
        Sections.attach(this, views.sections, section);
    }

    /** Goes to one of the five main screens, which is never opened twice. */
    protected final void openSection(int section) {
        Sections.open(this, section);
    }

    /**
     * Runs {@code work} in the background, then {@code then} on the main thread, unless the screen
     * was closed meanwhile.
     */
    public final <T> void load(Callable<T> work, Consumer<T> then) {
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
