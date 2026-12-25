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
 * rak'a (QR-007). Each account has at most one, and 0 is a guest.
 */
public final class PrayerDraftStore {
    private final Context context;

    public PrayerDraftStore(Context context) {
        this.context = context;
    }

    private SharedPreferences store(long userId) {
        return context.getSharedPreferences(name(userId), Context.MODE_PRIVATE);
    }

    private static String name(long userId) {
        return "prayer_" + userId;
    }

    public void save(PrayerDraft draft) {
        store(draft.userId())
                .edit()
                .putLong("khatmaId", draft.khatmaId())
                .putInt("night", draft.night())
                .putInt("start", draft.verses().start())
                .putInt("end", draft.verses().end())
                .putString("rakaaEnds", TextUtils.join(",", draft.verses().rakaaEnds()))
                .putString(
                        "rakaaStarts",
                        draft.verses().isChosen()
                                ? TextUtils.join(",", draft.verses().rakaaStarts())
                                : null)
                .putInt("row", draft.row())
                .putInt("rakaat", draft.rakaat())
                .putLong("started", draft.started().toEpochMilli())
                .putLong("seen", draft.seen().toEpochMilli())
                .putString(
                        "heard", draft.heard() == null ? null : TextUtils.join(",", draft.heard()))
                .apply();
    }

    /** Returns null when no prayer waits for a confirmation. */
    public PrayerDraft read(long userId) {
        SharedPreferences store = store(userId);
        String ends = store.getString("rakaaEnds", "");
        if (ends.isEmpty()) {
            return null;
        }
        String starts = store.getString("rakaaStarts", null);
        String heard = store.getString("heard", null);
        return new PrayerDraft(
                userId,
                store.getLong("khatmaId", 0),
                store.getInt("night", 1),
                new Night(
                        store.getInt("start", 0),
                        store.getInt("end", 0),
                        numbers(ends),
                        starts == null ? null : numbers(starts)),
                store.getInt("row", 0),
                store.getInt("rakaat", 0),
                Instant.ofEpochMilli(store.getLong("started", 0)),
                Instant.ofEpochMilli(store.getLong("seen", 0)),
                heard == null ? null : numbers(heard));
    }

    private static List<Integer> numbers(String text) {
        List<Integer> numbers = new ArrayList<>();
        for (String number : TextUtils.split(text, ",")) {
            numbers.add(Integer.parseInt(number));
        }
        return numbers;
    }

    public void clear(long userId) {
        context.deleteSharedPreferences(name(userId));
    }
}
