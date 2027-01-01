package io.github.noussour.anis.data;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.annotation.Nullable;
import io.github.noussour.anis.domain.Call;
import io.github.noussour.anis.domain.CallMode;
import io.github.noussour.anis.domain.OwnAdhan;

/** Choices of this phone, kept in SharedPreferences. They exist without an account. */
public final class Settings {
    /** Among the voices of the adhan, the recording that the person added. */
    public static final String OWN = "own";

    /** Stands for nobody where an account is expected. */
    public static final long GUEST = 0;

    /** Size of the words of the app, in percent of the size of the phone. */
    public static final int TEXT_SIZE_MIN = 80;

    public static final int TEXT_SIZE_MAX = 160;
    public static final int TEXT_SIZE_STEP = 10;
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

    /** How the hours are written. */
    public enum Hours {
        TWENTY_FOUR,
        TWELVE,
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

    public Hours hours() {
        return Hours.valueOf(store.getString("hours", Hours.SYSTEM.name()));
    }

    public void setHours(Hours hours) {
        store.edit().putString("hours", hours.name()).apply();
    }

    /** Size of the words of the app, in percent. The Quran text has a size of its own. */
    public int textSize() {
        return store.getInt("textSize", 100);
    }

    public void setTextSize(int percent) {
        store.edit().putInt("textSize", percent).apply();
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

    /**
     * How the text moves in a prayer from any place, outside a khatma. The voice, until the person
     * chooses.
     */
    public Advance placeAdvance() {
        return Advance.valueOf(store.getString("placeAdvance", Advance.SCROLL_WITH_VOICE.name()));
    }

    public void setPlaceAdvance(Advance advance) {
        store.edit().putString("placeAdvance", advance.name()).apply();
    }

    /** From 1, slow, to 10. */
    public int speed() {
        return store.getInt("speed", 4);
    }

    public void setSpeed(int speed) {
        store.edit().putInt("speed", speed).apply();
    }

    /** The verse where the next reading from a chosen place starts. */
    public int startVerse() {
        return store.getInt("startVerse", 1);
    }

    public void setStartVerse(int verse) {
        store.edit().putInt("startVerse", verse).apply();
    }

    /** Code of a wilaya in cities.json. */
    public String city() {
        return store.getString("city", PrayerSpec.DEFAULT_CITY);
    }

    public void setCity(String code) {
        store.edit().putString("city", code).apply();
    }

    /** The city follows the person, until they choose one in the list. */
    public boolean cityFollows() {
        return store.getBoolean("cityFollows", false);
    }

    public void setCityFollows(boolean follows) {
        store.edit().putBoolean("cityFollows", follows).apply();
    }

    /** Asr at the time of the Hanafi school. Not before the person asks for it. */
    public boolean hanafiAsr() {
        return store.getBoolean("hanafiAsr", false);
    }

    public void setHanafiAsr(boolean hanafi) {
        store.edit().putBoolean("hanafiAsr", hanafi).apply();
    }

    /** How a prayer is announced. Nothing, until the person asks for it. */
    public CallMode callMode(Call call) {
        return CallMode.valueOf(store.getString("call_" + call.name(), CallMode.OFF.name()));
    }

    public void setCallMode(Call call, CallMode mode) {
        store.edit().putString("call_" + call.name(), mode.name()).apply();
    }

    /**
     * The recording of the adhan that announces the prayers, {@link #OWN} for the one that the
     * person added, or null for a sound of the phone. Empty until they choose, for the first one.
     */
    public String callVoice() {
        return store.getString("callVoice", store.contains("callSound") ? null : "");
    }

    public void setCallVoice(String id) {
        store.edit().putString("callVoice", id).remove("callSound").apply();
    }

    /** The recording that the person added, for Fajr or for the other prayers. Null without one. */
    @Nullable
    public OwnAdhan ownAdhan(boolean fajr) {
        String address = store.getString(ownKey(fajr) + "Address", null);
        return address == null
                ? null
                : new OwnAdhan(store.getString(ownKey(fajr) + "Name", ""), address);
    }

    public void setOwnAdhan(boolean fajr, @Nullable OwnAdhan own) {
        store.edit()
                .putString(ownKey(fajr) + "Name", own == null ? null : own.name())
                .putString(ownKey(fajr) + "Address", own == null ? null : own.address())
                .apply();
    }

    private static String ownKey(boolean fajr) {
        return fajr ? "ownFajr" : "ownAdhan";
    }

    /** Address of a sound of the phone, empty for its usual notification sound. */
    public String callSound() {
        return store.getString("callSound", "");
    }

    public void setCallSound(String address) {
        store.edit().putString("callSound", address).remove("callVoice").apply();
    }

    /** The next prayer stays among the notifications, unless the person removes it. */
    public boolean nextPrayerShown() {
        return store.getBoolean("nextPrayerShown", true);
    }

    public void setNextPrayerShown(boolean shown) {
        store.edit().putBoolean("nextPrayerShown", shown).apply();
    }

    /** Home asks once to show the next prayer among the notifications. */
    public boolean notificationsAsked() {
        return store.getBoolean("notificationsAsked", false);
    }

    public void setNotificationsAsked() {
        store.edit().putBoolean("notificationsAsked", true).apply();
    }

    /**
     * The verse with the ribbon, where the person stopped reading, 0 when nothing was read. A new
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

    /**
     * Minutes between the reminder of a prayer and its start, 0 for no reminder. The first versions
     * had one for Isha only.
     */
    public int reminderLead(Call call) {
        boolean had = call == Call.ISHA && store.getBoolean("reminder", false);
        return store.getInt("reminder_" + call.name(), had ? store.getInt("reminderLead", 15) : 0);
    }

    public void setReminderLead(Call call, int minutes) {
        store.edit().putInt("reminder_" + call.name(), minutes).apply();
    }
}
