package io.github.noussour.anis.ui.prayer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;

/**
 * Runs something each minute, between {@link #start} and {@link #stop}. The system sends the
 * signal, only while the screen is on.
 */
public final class EveryMinute extends BroadcastReceiver {
    private final Context context;
    private final Runnable run;

    public EveryMinute(Context context, Runnable run) {
        this.context = context;
        this.run = run;
    }

    @Override
    public void onReceive(Context receiver, Intent intent) {
        run.run();
    }

    public void start() {
        // Only the system can send this one, so it needs no flag about other apps.
        context.registerReceiver(this, new IntentFilter(Intent.ACTION_TIME_TICK));
    }

    public void stop() {
        context.unregisterReceiver(this);
    }
}
