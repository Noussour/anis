package io.github.noussour.anis.ui;

import android.app.Activity;
import android.app.ActivityOptions;
import android.content.Intent;
import android.widget.EditText;
import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleEventObserver;
import com.google.android.material.navigation.NavigationBarView;
import io.github.noussour.anis.R;
import io.github.noussour.anis.ui.account.ProfileActivity;
import io.github.noussour.anis.ui.home.HomeActivity;
import io.github.noussour.anis.ui.khatma.KhatmasActivity;
import io.github.noussour.anis.ui.prayer.PrayersActivity;
import io.github.noussour.anis.ui.quran.QuranActivity;

/**
 * The five main screens. Each one stays open under the others and keeps its place, its search and
 * its filters. Back always returns to Home, then leaves the app.
 */
final class Sections {
    private Sections() {}

    static void attach(ComponentActivity from, NavigationBarView bar, int section) {
        bar.setSelectedItemId(section);
        bar.setOnItemSelectedListener(item -> {
            if (item.getItemId() == section) {
                return true;
            }
            open(from, item.getItemId());
            return false; // This screen keeps its own item selected.
        });
        if (section == R.id.section_home) {
            leaveOnBack(from);
        } else {
            onBack(from, () -> open(from, R.id.section_home));
        }
    }

    /** Brings the section to the front as it was left, or creates it the first time. */
    static void open(Activity from, int section) {
        if (from.getCurrentFocus() instanceof EditText field) {
            field.clearFocus(); // Or the keyboard could open again when the person comes back.
        }
        Intent intent = new Intent(from, screen(section));
        intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        // The system plays it, and skips it when the person turned animations off.
        ActivityOptions fade =
                ActivityOptions.makeCustomAnimation(
                        from, R.anim.section_enter, R.anim.section_exit);
        from.startActivity(intent, fade.toBundle());
    }

    /**
     * The other sections may be under Home, and Back must not show them. When Home is alone, the
     * system closes it, with its own preview of the gesture.
     */
    private static void leaveOnBack(ComponentActivity home) {
        OnBackPressedCallback leave = onBack(home, home::finishAffinity);
        LifecycleEventObserver whenShown =
                (owner, event) -> {
                    if (event == Lifecycle.Event.ON_RESUME) {
                        leave.setEnabled(!home.isTaskRoot());
                    }
                };
        home.getLifecycle().addObserver(whenShown);
    }

    private static OnBackPressedCallback onBack(ComponentActivity screen, Runnable action) {
        OnBackPressedCallback callback =
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        action.run();
                    }
                };
        screen.getOnBackPressedDispatcher().addCallback(screen, callback);
        return callback;
    }

    private static Class<? extends Activity> screen(int section) {
        if (section == R.id.section_khatmas) {
            return KhatmasActivity.class;
        } else if (section == R.id.section_quran) {
            return QuranActivity.class;
        } else if (section == R.id.section_prayers) {
            return PrayersActivity.class;
        } else if (section == R.id.section_profile) {
            return ProfileActivity.class;
        }
        return HomeActivity.class;
    }
}
