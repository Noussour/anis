package io.github.noussour.anis.ui.prayer;

import android.widget.TextView;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.domain.PrayerClock;
import io.github.noussour.anis.ui.Words;

/**
 * The timer of the nearest prayer, second by second while its screen is visible: red with a plus
 * since its start, then green with a minus before the next one, from the middle of the time between
 * the two (AC-063-2). The sign says the same as the colour.
 */
public final class Countdown {
    private static final long SECOND = 1000;

    private final App app;
    private final Runnable onChange;
    private final Runnable tick = this::tick;
    private TextView view;
    private boolean onSky;
    private boolean running;
    private PrayerClock.Start shown;
    private boolean ahead;

    /**
     * {@code onChange} runs at the start, and each time that a prayer starts or the next one comes.
     */
    public Countdown(App app, Runnable onChange) {
        this.app = app;
        this.onChange = onChange;
    }

    /** Where to write it. On a sky, {@code view} has the background of {@code bg_countdown}. */
    public void into(TextView view, boolean onSky) {
        if (this.view != null) {
            this.view.removeCallbacks(tick);
        }
        this.view = view;
        this.onSky = onSky;
        write(Reminder.clock(app).countdown(app.instant()));
        plan();
    }

    /** {@code onChange} has to call {@link #into}. */
    public void start() {
        running = true;
        remember(Reminder.clock(app).countdown(app.instant()));
        onChange.run();
    }

    public void stop() {
        running = false;
        view.removeCallbacks(tick);
    }

    private void tick() {
        PrayerClock.Countdown now = Reminder.clock(app).countdown(app.instant());
        if (!now.start().equals(shown) || now.isAhead() != ahead) {
            remember(now);
            onChange.run();
            return;
        }
        write(now);
        plan();
    }

    private void remember(PrayerClock.Countdown now) {
        shown = now.start();
        ahead = now.isAhead();
    }

    private void plan() {
        view.removeCallbacks(tick);
        if (running) {
            view.postDelayed(tick, SECOND - app.instant().toEpochMilli() % SECOND);
        }
    }

    private void write(PrayerClock.Countdown now) {
        Words words = new Words(view.getContext());
        view.setText(words.countdown(now));
        String spoken = words.spokenCountdown(now);
        if (!spoken.contentEquals(String.valueOf(view.getContentDescription()))) {
            view.setContentDescription(spoken);
        }
        int colour =
                now.isAhead()
                        ? onSky ? R.color.anis_sky_ahead : R.color.anis_ahead
                        : onSky ? R.color.anis_sky_elapsed : R.color.anis_elapsed;
        view.setTextColor(view.getContext().getColor(colour));
    }
}
