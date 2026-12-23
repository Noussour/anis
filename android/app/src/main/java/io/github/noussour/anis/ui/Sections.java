package io.github.noussour.anis.ui;

import android.app.Activity;
import android.content.Intent;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import io.github.noussour.anis.R;
import io.github.noussour.anis.ui.account.ProfileActivity;
import io.github.noussour.anis.ui.home.HomeActivity;
import io.github.noussour.anis.ui.khatma.KhatmasActivity;
import io.github.noussour.anis.ui.prayer.PrayersActivity;
import io.github.noussour.anis.ui.quran.QuranActivity;

/** The five main screens. Back always returns to Home, then leaves the app. */
final class Sections {
    private Sections() {}

    static void attach(Activity from, BottomNavigationView bar, int section) {
        bar.setSelectedItemId(section);
        bar.setOnItemSelectedListener(item -> {
            if (item.getItemId() == section) {
                return true;
            }
            Intent intent = new Intent(from, screen(item.getItemId()));
            intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
            if (item.getItemId() == R.id.section_home) {
                // Home is already below: go back to it instead of opening a second one.
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            }
            from.startActivity(intent);
            if (section != R.id.section_home) {
                from.finish();
            }
            return false; // This screen keeps its own item selected.
        });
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
