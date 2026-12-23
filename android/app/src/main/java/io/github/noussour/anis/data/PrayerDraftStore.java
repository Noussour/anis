package io.github.noussour.anis.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import io.github.noussour.anis.domain.Night;
import io.github.noussour.anis.domain.PrayerDraft;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Keeps the prayer that is not confirmed yet, so that closing the app loses at most the current
 * rak'a (QR-007). There is at most one.
 */
public final class PrayerDraftStore {
    private static final String NAME = "prayer";

    private final SharedPreferences store;

    public PrayerDraftStore(Context context) {
        store = context.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public void save(PrayerDraft draft) {
        store.edit()
                .putLong("userId", draft.userId())
                .putLong("khatmaId", draft.khatmaId())
                .putInt("night", draft.night())
                .putInt("start", draft.verses().start())
                .putInt("end", draft.verses().end())
                .putString("rakaaEnds", TextUtils.join(",", draft.verses().rakaaEnds()))
                .putInt("row", draft.row())
                .putInt("rakaat", draft.rakaat())
                .putLong("started", draft.started().toEpochMilli())
                .putLong("seen", draft.seen().toEpochMilli())
                .apply();
    }

    /** Returns null when no prayer waits for a confirmation. */
    public PrayerDraft read() {
        String ends = store.getString("rakaaEnds", "");
        if (ends.isEmpty()) {
            return null;
        }
        List<Integer> rakaaEnds = new ArrayList<>();
        for (String end : ends.split(",")) {
            rakaaEnds.add(Integer.parseInt(end));
        }
        return new PrayerDraft(
                store.getLong("userId", 0),
                store.getLong("khatmaId", 0),
                store.getInt("night", 1),
                new Night(store.getInt("start", 0), store.getInt("end", 0), rakaaEnds),
                store.getInt("row", 0),
                store.getInt("rakaat", 0),
                Instant.ofEpochMilli(store.getLong("started", 0)),
                Instant.ofEpochMilli(store.getLong("seen", 0)));
    }

    public void clear() {
        store.edit().clear().apply();
    }
}
