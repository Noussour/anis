package io.github.noussour.anis.ui.tarawih;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.data.Surah;
import io.github.noussour.anis.databinding.ActivityKnownSurahsBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.domain.Recall;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.Words;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The person marks what they know by heart, from the short surahs at the end of the mushaf
 * (FR-058).
 */
public class KnownSurahsActivity extends Screen {
    private ActivityKnownSurahsBinding views;

    private record State(long userId, List<Surah> surahs, Map<Integer, Recall> memory) {}

    public static void open(Context from) {
        from.startActivity(new Intent(from, KnownSurahsActivity.class));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityKnownSurahsBinding.inflate(getLayoutInflater());
        show(views.getRoot(), views.toolbar);
        load(this::read, this::show);
    }

    private State read() throws Exception {
        Account account = app.accounts().current();
        long userId = account == null ? Settings.GUEST : account.id();
        List<Surah> surahs = new ArrayList<>();
        // Al-Fatiha is in every rak'a, so nobody has to mark it.
        List<Surah> all = app.quran().index().surahs();
        for (int i = all.size() - 1; i > 0; i--) {
            surahs.add(all.get(i));
        }
        return new State(userId, surahs, app.recalls().all(userId));
    }

    private void show(State state) {
        Words words = new Words(this);
        List<String> names = new ArrayList<>();
        for (Surah surah : state.surahs()) {
            names.add(words.surah(surah));
        }
        views.surahs.setAdapter(new ArrayAdapter<>(this, R.layout.item_known_surah, names));
        for (int i = 0; i < names.size(); i++) {
            Recall recall = state.memory().get(state.surahs().get(i).number());
            views.surahs.setItemChecked(i, recall != null && recall.isKnown());
        }
        views.surahs.setOnItemClickListener((list, row, position, id) -> {
            int surah = state.surahs().get(position).number();
            boolean known = views.surahs.isItemChecked(position);
            load(
                    () -> {
                        app.recalls().set(state.userId(), surah, known);
                        return true;
                    },
                    done -> {});
        });
    }
}
