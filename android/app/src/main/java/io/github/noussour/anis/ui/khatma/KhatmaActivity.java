package io.github.noussour.anis.ui.khatma;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import io.github.noussour.anis.databinding.ActivityKhatmaBinding;
import io.github.noussour.anis.ui.Screen;

/** The screen of one khatma. A guest sees the example plan. */
public class KhatmaActivity extends Screen {
    private static final String KHATMA_ID = "khatmaId";
    private static final String CHOSEN = "chosen";

    private KhatmaPane khatma;

    /** {@code khatmaId} is 0 for the example plan. */
    public static void open(Context from, long khatmaId) {
        from.startActivity(new Intent(from, KhatmaActivity.class).putExtra(KHATMA_ID, khatmaId));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ActivityKhatmaBinding views = ActivityKhatmaBinding.inflate(getLayoutInflater());
        show(views.getRoot(), views.toolbar);
        darkenStatusBar();
        khatma = new KhatmaPane(this, views, this::finish, () -> {});
        khatma.open(
                getIntent().getLongExtra(KHATMA_ID, 0),
                savedInstanceState == null ? 0 : savedInstanceState.getInt(CHOSEN));
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt(CHOSEN, khatma.chosen());
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        khatma.refresh();
    }
}
