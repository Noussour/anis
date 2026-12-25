package io.github.noussour.anis.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import io.github.noussour.anis.domain.Night;
import java.util.ArrayList;
import java.util.List;

/** Choices of this phone, kept in SharedPreferences. They exist without an account. */
public final class Settings {
    /** Stands for nobody where an account is expected. */
    public static final long GUEST = 0;

    public static final int READING_SIZE_MIN = 20;
    public static final int READING_SIZE_MAX = 48;
    public static final int TARAWIH_SIZE_MIN = 44;
    public static final int TARAWIH_SIZE_MAX = 174;

    /** Size of the text that is readable from one metre, see docs/design-system.md. */
    public static final int TARAWIH_SIZE_PER_METRE = 87;

    public static final int SPEED_MIN = 1;
    public static final int SPEED_MAX = 10;

    /** Order of the list on the settings screen. Dark is the first choice of Anis. */
    public enum Theme {
        DARK,
        LIGHT,
        SYSTEM
    }

    /** How the text moves in tarawih mode. */
    public enum Advance {
        TAP,
        SCROLL,
        SCROLL_WITH_VOICE
    }

    private static final String NAME = "app";

    private final SharedPreferences store;

    public Settings(Context context) {
        store = context.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public boolean welcomeSeen() {
        return store.getBoolean("welcomeSeen", false);
    }

    public void setWelcomeSeen() {
        store.edit().putBoolean("welcomeSeen", true).apply();
    }

    public Theme theme() {
        return Theme.valueOf(store.getString("theme", Theme.DARK.name()));
    }

    public void setTheme(Theme theme) {
        store.edit().putString("theme", theme.name()).apply();
    }

    /** Size of the mushaf text in the reader, in sp. */
    public int readingSize() {
        return store.getInt("readingSize", 28);
    }

    public void setReadingSize(int size) {
        store.edit().putInt("readingSize", size).apply();
    }

    /** Size of the mushaf text in tarawih mode, in sp. */
    public int tarawihSize() {
        return Math.max(store.getInt("tarawihSize", TARAWIH_SIZE_PER_METRE), TARAWIH_SIZE_MIN);
    }

    public void setTarawihSize(int size) {
        store.edit().putInt("tarawihSize", size).apply();
    }

    public Advance advance() {
        return Advance.valueOf(store.getString("advance", Advance.TAP.name()));
    }

    public void setAdvance(Advance advance) {
        store.edit().putString("advance", advance.name()).apply();
    }

    /** From 1, slow, to 10. */
    public int speed() {
        return store.getInt("speed", 4);
    }

    public void setSpeed(int speed) {
        store.edit().putInt("speed", speed).apply();
    }

    /**
     * The verses of each rak'a in the last prayer outside a khatma, because people often recite the
     * same ones.
     */
    public List<Night.Part> chosenRakaat() {
        List<Night.Part> rakaat = new ArrayList<>();
        for (String part : TextUtils.split(store.getString("chosenRakaat", ""), ",")) {
            String[] ends = part.split("-");
            rakaat.add(new Night.Part(Integer.parseInt(ends[0]), Integer.parseInt(ends[1])));
        }
        return rakaat;
    }

    public void setChosenRakaat(List<Night.Part> rakaat) {
        List<String> parts = new ArrayList<>();
        for (Night.Part part : rakaat) {
            parts.add(part.start() + "-" + part.end());
        }
        store.edit().putString("chosenRakaat", TextUtils.join(",", parts)).apply();
    }

    /** Code of a wilaya in cities.json. */
    public String city() {
        return store.getString("city", PrayerSpec.DEFAULT_CITY);
    }

    public void setCity(String code) {
        store.edit().putString("city", code).apply();
    }

    /**
     * First verse visible in the reader when it was closed, 0 when it was never opened. A new
     * account continues where the guest was.
     */
    public int readingVerse(long userId) {
        return store.getInt(reading(userId), store.getInt(reading(GUEST), 0));
    }

    public void setReadingVerse(long userId, int id) {
        store.edit().putInt(reading(userId), id).apply();
    }

    /** Removes what belongs to an account that was deleted. */
    public void forget(long userId) {
        store.edit().remove(reading(userId)).apply();
    }

    private static String reading(long userId) {
        return "readingVerse_" + userId;
    }

    /** Language chosen in the settings, empty for the one of the phone. */
    public String language() {
        return store.getString("language", "");
    }

    public void setLanguage(String tag) {
        store.edit().putString("language", tag).apply();
    }

    public boolean reminder() {
        return store.getBoolean("reminder", false);
    }

    public void setReminder(boolean on) {
        store.edit().putBoolean("reminder", on).apply();
    }

    /** Minutes between the reminder and Isha. */
    public int reminderLead() {
        return store.getInt("reminderLead", 15);
    }

    public void setReminderLead(int minutes) {
        store.edit().putInt("reminderLead", minutes).apply();
    }
}
