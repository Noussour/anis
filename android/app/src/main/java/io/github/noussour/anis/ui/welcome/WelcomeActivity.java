package io.github.noussour.anis.ui.welcome;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.DrawableRes;
import androidx.annotation.StringRes;
import androidx.core.view.ViewCompat;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ActivityWelcomeBinding;
import io.github.noussour.anis.databinding.ItemPageBinding;
import io.github.noussour.anis.domain.Moon;
import io.github.noussour.anis.domain.PrayerClock;
import io.github.noussour.anis.domain.SkyHour;
import io.github.noussour.anis.ui.Insets;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.account.LoginActivity;
import io.github.noussour.anis.ui.home.HomeActivity;
import io.github.noussour.anis.ui.prayer.Countdown;
import io.github.noussour.anis.ui.prayer.Reminder;

/**
 * First screen: what Anis does, in five pages and one day of sky, from first light to night
 * (FR-082). It asks for no permission. Later launches go straight to Home, and the settings open it
 * again.
 */
public class WelcomeActivity extends Screen {
    private static final String TOUR = "tour";
    private static final String PAGE = "page";

    /** {@code art} is 0 for the page of the prayer times, which draws the real day. */
    private record Page(
            SkyHour sky, @DrawableRes int art, @StringRes int title, @StringRes int body) {}

    private static final Page[] PAGES = {
        new Page(SkyHour.DAWN, 0, R.string.welcome_title, R.string.welcome_body),
        new Page(
                SkyHour.DAY,
                R.drawable.art_mushaf,
                R.string.welcome_mushaf_title,
                R.string.welcome_mushaf_body),
        new Page(SkyHour.DAY, 0, R.string.welcome_times_title, R.string.welcome_times_body),
        new Page(
                SkyHour.DUSK,
                R.drawable.art_empty_khatma,
                R.string.welcome_khatma_title,
                R.string.welcome_khatma_body),
        new Page(
                SkyHour.NIGHT,
                R.drawable.art_group_khatma,
                R.string.welcome_group_title,
                R.string.welcome_group_body),
    };

    private static final int MOON = 0;

    private ActivityWelcomeBinding views;
    private Countdown countdown;
    private ActivityResultLauncher<Intent> login;
    private OnBackPressedCallback toPageBefore;
    private boolean tour;

    /** Shows the pages again to a person who knows the app already. */
    public static void showAgain(Context from) {
        from.startActivity(new Intent(from, WelcomeActivity.class).putExtra(TOUR, true));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        tour = getIntent().getBooleanExtra(TOUR, false);
        if (app.settings().welcomeSeen() && !tour) {
            openHome();
            return;
        }
        views = ActivityWelcomeBinding.inflate(getLayoutInflater());
        setContentView(views.getRoot());
        Insets.pad(views.getRoot());
        darkenStatusBar();
        login =
                registerForActivityResult(
                        new ActivityResultContracts.StartActivityForResult(),
                        result -> {
                            if (result.getResultCode() == RESULT_OK) {
                                openHome();
                            }
                        });
        toPageBefore =
                new OnBackPressedCallback(false) {
                    @Override
                    public void handleOnBackPressed() {
                        go(views.pages.page() - 1);
                    }
                };
        getOnBackPressedDispatcher().addCallback(this, toPageBefore);
        for (Page page : PAGES) {
            addPage(page);
        }
        views.pages.setOnMove(this::onMove);
        int first = savedInstanceState == null ? 0 : savedInstanceState.getInt(PAGE);
        views.pages.go(first, false);
        showButtons(first);
    }

    private void addPage(Page page) {
        ItemPageBinding view = ItemPageBinding.inflate(getLayoutInflater(), views.pages, true);
        view.title.setText(page.title());
        view.body.setText(page.body());
        if (page.art() != 0) {
            view.art.setVisibility(View.VISIBLE);
            view.art.setImageResource(page.art());
        } else if (page == PAGES[MOON]) {
            view.moon.setVisibility(View.VISIBLE);
            view.moon.show(Moon.ofEvening(app.now().toLocalDate()));
            view.moon.show(page.sky());
        } else {
            view.day.setVisibility(View.VISIBLE);
            countdown = new Countdown(app, () -> showDay(view));
        }
    }

    /** The real day of the city, and its real timer. */
    private void showDay(ItemPageBinding view) {
        Words words = new Words(this);
        PrayerClock clock = Reminder.clock(app);
        PrayerClock.Start start = clock.countdown(app.instant()).start();
        view.prayer.setText(
                getString(
                        R.string.next_prayer_name,
                        words.prayer(start.prayer()),
                        words.time(start.time())));
        view.arc.show(
                clock.times(clock.today(app.instant())),
                clock.hour(app.instant()),
                clock.next(app.instant()).prayer(),
                Moon.ofEvening(clock.today(app.instant())));
        countdown.into(view.left, true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (countdown != null) {
            countdown.start();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (countdown != null) {
            countdown.stop();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (views != null) {
            state.putInt(PAGE, views.pages.page());
        }
    }

    private void onMove(float position) {
        int from = Math.min((int) position, PAGES.length - 1);
        int to = Math.min(from + 1, PAGES.length - 1);
        views.panes.blendSky(PAGES[from].sky(), PAGES[to].sky(), position - from);
        views.dots.show(PAGES.length, position);
        if (position == Math.round(position)) {
            showButtons(Math.round(position));
        }
    }

    private void go(int page) {
        views.pages.go(page, true);
        showButtons(page);
    }

    private void showButtons(int page) {
        boolean last = page == PAGES.length - 1;
        toPageBefore.setEnabled(page > 0);
        views.dots.setContentDescription(new Words(this).of(page + 1, PAGES.length));
        ViewCompat.setAccessibilityPaneTitle(views.pages, getString(PAGES[page].title()));
        views.start.setText(
                !last ? R.string.welcome_next : tour ? R.string.close : R.string.welcome_start);
        views.start.setOnClickListener(view -> onNext(last, page));
        views.login.setText(last ? R.string.welcome_login : R.string.welcome_skip);
        // It keeps its room, so the button above does not move.
        views.login.setVisibility(last && tour ? View.INVISIBLE : View.VISIBLE);
        views.login.setOnClickListener(view -> {
            if (last) {
                login.launch(new Intent(this, LoginActivity.class));
            } else {
                openHome();
            }
        });
    }

    private void onNext(boolean last, int page) {
        if (last) {
            openHome();
        } else {
            go(page + 1);
        }
    }

    private void openHome() {
        app.settings().setWelcomeSeen();
        if (!tour) {
            startActivity(new Intent(this, HomeActivity.class));
        }
        finish();
    }
}
