package io.github.noussour.anis.ui;

import android.content.Context;
import android.content.res.Resources;
import android.icu.text.MeasureFormat;
import android.icu.util.Measure;
import android.icu.util.MeasureUnit;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.format.DateFormat;
import android.text.style.TextAppearanceSpan;
import android.view.View;
import android.widget.TextView;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.MushafIndex;
import io.github.noussour.anis.data.Surah;
import io.github.noussour.anis.data.Verse;
import io.github.noussour.anis.domain.City;
import io.github.noussour.anis.domain.Night;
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

    /** A place in a count, such as the second rak'a of eight. */
    public String of(int part, int total) {
        return context.getString(R.string.part_of, number(part), number(total));
    }

    /** A distance in a room, to ten centimetres. */
    public String metres(double metres) {
        android.icu.text.NumberFormat tenths = android.icu.text.NumberFormat.getInstance(locale());
        tenths.setMinimumFractionDigits(1);
        tenths.setMaximumFractionDigits(1);
        // The Arabic word for "two metres" would need another case after "from", so only its
        // letter.
        boolean arabic = locale().getLanguage().equals("ar");
        MeasureFormat.FormatWidth width =
                arabic ? MeasureFormat.FormatWidth.NARROW : MeasureFormat.FormatWidth.SHORT;
        return MeasureFormat.getInstance(locale(), width, tenths)
                .format(new Measure(metres, MeasureUnit.METER));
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

    /** Day of the week and number, where the month is known. */
    public String shortDay(LocalDate date) {
        return DateTimeFormatter.ofPattern("EEE d", locale()).format(date);
    }

    /** Without morning or afternoon, next to the name of a prayer, which says it. */
    public String shortTime(LocalTime time) {
        return DateTimeFormatter.ofPattern(
                        DateFormat.is24HourFormat(context) ? "HH:mm" : "h:mm", locale())
                .format(time);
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

    /** For the length of a prayer, which the person may leave out. */
    public String minutes(int minutes) {
        return minutes == 0 ? "–" : duration(Duration.ofMinutes(minutes));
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

    public String place(Verse verse) {
        return context.getString(
                R.string.place,
                english() ? verse.surahNameLatin() : verse.surahNameArabic(),
                verse.number());
    }

    /**
     * From the first verse of a night to its last one. The surah is written again if it changes.
     */
    public String range(MushafIndex index, Night night) {
        if (night.isEmpty()) {
            return context.getString(R.string.night_nothing);
        }
        String first = place(index, night.start() + 1);
        if (night.start() + 1 == night.end()) {
            return first;
        }
        boolean oneSurah = index.surahOf(night.start() + 1).equals(index.surahOf(night.end()));
        return context.getString(
                R.string.from_to,
                first,
                oneSurah ? number(index.numberOf(night.end())) : place(index, night.end()));
    }

    /** The same as {@link #range}, with the verses smaller than the surah when there is one. */
    public CharSequence tonight(MushafIndex index, Night night) {
        int first = night.start() + 1;
        Surah surah = index.surahOf(first);
        if (first == night.end() || !surah.equals(index.surahOf(night.end()))) {
            return range(index, night);
        }
        String verses =
                context.getString(
                                R.string.verses_from_to,
                                index.numberOf(first),
                                index.numberOf(night.end()))
                        .replace(' ', '\u00A0'); // One line keeps both numbers.
        return new SpannableStringBuilder(surah(surah))
                .append(" ")
                .append(
                        verses,
                        new TextAppearanceSpan(context, R.style.TextAppearance_Anis_Heading),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    /** How long a night is: its pages, then its rak'at. */
    public String length(MushafIndex index, Night night) {
        int pages = index.lastPageOf(night.end()) - index.firstPageOf(night.start() + 1) + 1;
        int rakaat = night.rakaaEnds().size();
        Resources resources = context.getResources();
        String pagesCount = resources.getQuantityString(R.plurals.pages_count, pages, pages);
        return rakaat == 0
                ? pagesCount
                : context.getString(
                        R.string.two_facts,
                        pagesCount,
                        resources.getQuantityString(R.plurals.rakaat, rakaat, rakaat));
    }

    /** The pages of a night, next to their icon. A screen reader says the whole word. */
    public void showPages(TextView view, MushafIndex index, Night night) {
        int first = index.firstPageOf(night.start() + 1);
        int last = index.lastPageOf(night.end());
        // Digits have no direction: the mark keeps the first page on the right in Arabic.
        String pages =
                first == last
                        ? number(first)
                        : (english() ? "" : "\u200F")
                                + context.getString(R.string.from_to, number(first), number(last));
        view.setText(pages);
        view.setContentDescription(context.getString(R.string.night_pages, pages));
    }

    /** The number of rak'at, next to an arch. */
    public void showRakaat(TextView view, int rakaat) {
        view.setVisibility(rakaat == 0 ? View.GONE : View.VISIBLE);
        view.setText(number(rakaat));
        view.setContentDescription(
                context.getResources().getQuantityString(R.plurals.rakaat, rakaat, rakaat));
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
