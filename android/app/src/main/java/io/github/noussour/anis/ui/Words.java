package io.github.noussour.anis.ui;

import android.content.Context;
import android.text.format.DateFormat;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.MushafIndex;
import io.github.noussour.anis.data.Surah;
import io.github.noussour.anis.data.Verse;
import io.github.noussour.anis.domain.City;
import io.github.noussour.anis.domain.Prayer;
import io.github.noussour.anis.domain.Problem;
import io.github.noussour.anis.domain.School;
import java.text.NumberFormat;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Turns values into words in the language of the interface. */
public final class Words {
    private final Context context;

    public Words(Context context) {
        this.context = context;
    }

    public Locale locale() {
        return context.getResources().getConfiguration().getLocales().get(0);
    }

    private boolean english() {
        return locale().getLanguage().equals("en");
    }

    public String number(int value) {
        return NumberFormat.getIntegerInstance(locale()).format(value);
    }

    public String percent(int value) {
        return context.getString(R.string.percent, value);
    }

    public String date(LocalDate date) {
        String pattern = DateFormat.getBestDateTimePattern(locale(), "dMMMMy");
        return DateTimeFormatter.ofPattern(pattern, locale()).format(date);
    }

    /** Day of the week, day and month. */
    public String day(LocalDate date) {
        String pattern = DateFormat.getBestDateTimePattern(locale(), "EEEEdMMMM");
        return DateTimeFormatter.ofPattern(pattern, locale()).format(date);
    }

    public String time(LocalTime time) {
        return DateTimeFormatter.ofPattern(
                        DateFormat.is24HourFormat(context) ? "HH:mm" : "h:mm a", locale())
                .format(time);
    }

    /** First letter of a name, for its badge. */
    public static String initial(String name) {
        return name.isEmpty()
                ? ""
                : name.substring(0, name.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT);
    }

    public String duration(Duration duration) {
        long minutes = duration.plusSeconds(59).toMinutes(); // "0 min" would mean now.
        return minutes < 60
                ? context.getString(R.string.duration_minutes, minutes)
                : context.getString(R.string.duration_hours, minutes / 60, minutes % 60);
    }

    public String prayer(Prayer prayer) {
        return context.getString(
                switch (prayer) {
                    case FAJR -> R.string.prayer_fajr;
                    case SUNRISE -> R.string.prayer_sunrise;
                    case DHUHR -> R.string.prayer_dhuhr;
                    case ASR -> R.string.prayer_asr;
                    case MAGHRIB -> R.string.prayer_maghrib;
                    case ISHA -> R.string.prayer_isha;
                });
    }

    public String surah(Surah surah) {
        return english() ? surah.nameLatin() : surah.nameArabic();
    }

    /** Surah and number of one verse. */
    public String place(MushafIndex index, int verse) {
        return context.getString(
                R.string.place, surah(index.surahOf(verse)), index.numberOf(verse));
    }

    /** Where a recitation stops, for the boundary after {@code verse}. */
    public String placeTo(MushafIndex index, int verse) {
        return context.getString(
                R.string.place_to, surah(index.surahOf(verse)), index.numberOf(verse));
    }

    public String place(Verse verse) {
        return context.getString(
                R.string.place,
                english() ? verse.surahNameLatin() : verse.surahNameArabic(),
                verse.number());
    }

    /** The verses after boundary {@code start} up to boundary {@code end}. */
    public String range(MushafIndex index, int start, int end) {
        if (start == end) {
            return context.getString(R.string.night_nothing);
        }
        Surah first = index.surahOf(start + 1);
        if (first.number() == index.surahOf(end).number()) {
            return context.getString(
                    R.string.place_same_surah,
                    surah(first),
                    index.numberOf(start + 1),
                    index.numberOf(end));
        }
        return context.getString(
                R.string.place_from_to, place(index, start + 1), place(index, end));
    }

    /** Empty when there is no verse. */
    public String pages(MushafIndex index, int start, int end) {
        if (start == end) {
            return "";
        }
        int first = index.firstPageOf(start + 1);
        int last = index.lastPageOf(end);
        return first == last
                ? context.getString(R.string.page, first)
                : context.getString(R.string.pages, first, last);
    }

    public String city(City city) {
        return english() ? city.english() : city.arabic();
    }

    public String school(School school) {
        return context.getString(
                switch (school) {
                    case MALIKI -> R.string.school_maliki;
                    case HANAFI -> R.string.school_hanafi;
                    case SHAFII -> R.string.school_shafii;
                    case HANBALI -> R.string.school_hanbali;
                });
    }

    public String problem(Problem problem) {
        return context.getString(
                switch (problem) {
                    case REQUIRED -> R.string.problem_required;
                    case TOO_LONG -> R.string.problem_too_long;
                    case BAD_EMAIL -> R.string.problem_bad_email;
                    case SHORT_PASSWORD -> R.string.problem_short_password;
                    case DIFFERENT_PASSWORDS -> R.string.problem_different_passwords;
                    case BAD_NIGHTS -> R.string.problem_bad_nights;
                    case NIGHTS_ALREADY_RECITED -> R.string.problem_nights_already_recited;
                    case BAD_RAKAAT -> R.string.problem_bad_rakaat;
                    case NO_GROUP -> R.string.problem_no_group;
                    case EMPTY_RANGE -> R.string.problem_empty_range;
                    case RANGE_ALREADY_RECITED -> R.string.problem_range_already_recited;
                    case BAD_VERSE -> R.string.problem_bad_verse;
                    case BEFORE_NIGHT_START -> R.string.problem_before_night_start;
                    case AFTER_LIMIT -> R.string.problem_after_limit;
                    case BAD_MINUTES -> R.string.problem_bad_minutes;
                });
    }
}
