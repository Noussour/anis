package io.github.noussour.anis.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.icu.text.MeasureFormat;
import android.icu.text.SimpleDateFormat;
import android.icu.util.Measure;
import android.icu.util.MeasureUnit;
import android.icu.util.TimeZone;
import android.icu.util.ULocale;
import android.text.format.DateFormat;
import android.view.View;
import android.widget.TextView;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.MushafIndex;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.data.Surah;
import io.github.noussour.anis.data.Verse;
import io.github.noussour.anis.domain.Call;
import io.github.noussour.anis.domain.CallMode;
import io.github.noussour.anis.domain.City;
import io.github.noussour.anis.domain.KhatmaKind;
import io.github.noussour.anis.domain.Night;
import io.github.noussour.anis.domain.Prayer;
import io.github.noussour.anis.domain.PrayerClock;
import io.github.noussour.anis.domain.Problem;
import java.text.NumberFormat;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Date;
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

    private boolean arabic() {
        return locale().getLanguage().equals("ar");
    }

    public String number(int value) {
        return NumberFormat.getIntegerInstance(locale()).format(value);
    }

    /** A place in a count, such as the second rak'a of eight. */
    public String of(int part, int total) {
        return context.getString(R.string.part_of, number(part), number(total));
    }

    /** The name of one part of a khatma: a night of tarawih, or a day of reading. */
    public String part(KhatmaKind kind, int number) {
        return context.getString(kind == KhatmaKind.DAILY ? R.string.day : R.string.night, number);
    }

    /** What the plan asks for each day or night, from one boundary to another. */
    public String pagesEach(KhatmaKind kind, MushafIndex index, int start, int end, int parts) {
        int pages = index.lastPageOf(end) - index.firstPageOf(start + 1) + 1;
        int each = (pages + parts - 1) / parts;
        int words =
                kind == KhatmaKind.DAILY ? R.plurals.khatma_pages_daily : R.plurals.khatma_pages;
        return context.getResources().getQuantityString(words, each, each);
    }

    /** A distance in a room, to ten centimetres. */
    public String metres(double metres) {
        android.icu.text.NumberFormat tenths = android.icu.text.NumberFormat.getInstance(locale());
        tenths.setMinimumFractionDigits(1);
        tenths.setMaximumFractionDigits(1);
        // The Arabic word for "two metres" would need another case after "from", so only its
        // letter.
        MeasureFormat.FormatWidth width =
                arabic() ? MeasureFormat.FormatWidth.NARROW : MeasureFormat.FormatWidth.SHORT;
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

    /** Day of the week and of the month, short. */
    public String shortDay(LocalDate date) {
        String pattern = DateFormat.getBestDateTimePattern(locale(), "EEEd");
        return DateTimeFormatter.ofPattern(pattern, locale()).format(date);
    }

    /** As the person chose, or as the phone writes it. */
    public String time(LocalTime time) {
        return time(time, App.of(context).settings().hours());
    }

    public String time(LocalTime time, Settings.Hours hours) {
        boolean whole =
                switch (hours) {
                    case TWENTY_FOUR -> true;
                    case TWELVE -> false;
                    case SYSTEM -> DateFormat.is24HourFormat(context);
                };
        return DateTimeFormatter.ofPattern(whole ? "HH:mm" : "h:mm a", locale()).format(time);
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

    public String call(Call call) {
        return context.getString(
                switch (call) {
                    case FAJR -> R.string.prayer_fajr;
                    case SUNRISE -> R.string.prayer_sunrise;
                    case DHUHR -> R.string.prayer_dhuhr;
                    case JUMUAH -> R.string.prayer_jumuah;
                    case ASR -> R.string.prayer_asr;
                    case MAGHRIB -> R.string.prayer_maghrib;
                    case ISHA -> R.string.prayer_isha;
                });
    }

    public String callMode(CallMode mode) {
        return context.getString(
                switch (mode) {
                    case SOUND -> R.string.adhan_sound;
                    case VIBRATE -> R.string.adhan_vibrate;
                    case OFF -> R.string.adhan_off;
                });
    }

    /** Until a prayer starts. */
    public String until(PrayerClock.Start start, Instant now) {
        return context.getString(
                R.string.prayers_in, duration(Duration.between(now, start.instant())));
    }

    /** Since a prayer started, in whole minutes. */
    public String since(PrayerClock.Start start, Instant now) {
        long minutes = Duration.between(start.instant(), now).toMinutes();
        return minutes == 0
                ? context.getString(R.string.prayers_now)
                : context.getString(R.string.prayers_since, duration(Duration.ofMinutes(minutes)));
    }

    /** Minus before the prayer, plus after its start. */
    public String countdown(PrayerClock.Countdown countdown) {
        long seconds = countdown.left().abs().getSeconds();
        return String.format(
                locale(),
                "%s%d:%02d:%02d",
                countdown.isAhead() ? "\u2212" : "+",
                seconds / 3600,
                seconds / 60 % 60,
                seconds % 60);
    }

    /** The same for a screen reader, to the minute. */
    public String spokenCountdown(PrayerClock.Countdown countdown) {
        return context.getString(
                countdown.isAhead() ? R.string.prayers_in : R.string.prayers_since,
                duration(countdown.left().abs()));
    }

    /** The day in the calendar of the phone, which can differ from the local moon by a day. */
    @SuppressLint("SimpleDateFormat") // It has a language, of a kind that Lint does not know.
    public String hijri(LocalDate day) {
        ULocale calendar =
                ULocale.forLocale(locale()).setKeywordValue("calendar", "islamic-umalqura");
        SimpleDateFormat format = new SimpleDateFormat("d MMMM y", calendar);
        format.setTimeZone(TimeZone.GMT_ZONE);
        return format.format(new Date(day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()));
    }

    public String surah(Surah surah) {
        return arabic() ? surah.nameArabic() : surah.nameLatin();
    }

    /** Surah and number of one verse. */
    public String place(MushafIndex index, int verse) {
        return context.getString(
                R.string.place, surah(index.surahOf(verse)), index.numberOf(verse));
    }

    public String place(Verse verse) {
        return context.getString(
                R.string.place,
                arabic() ? verse.surahNameArabic() : verse.surahNameLatin(),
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

    /** The pages of a night, next to their icon. A screen reader says the whole word. */
    public void showPages(TextView view, MushafIndex index, Night night) {
        int first = index.firstPageOf(night.start() + 1);
        int last = index.lastPageOf(night.end());
        String pages = first == last ? number(first) : numbers(first, last);
        view.setText(pages);
        view.setContentDescription(context.getString(R.string.night_pages, pages));
    }

    /** Digits have no direction: the mark keeps the first number on the right in Arabic. */
    public String numbers(int first, int last) {
        return (arabic() ? "\u200F" : "")
                + context.getString(R.string.from_to, number(first), number(last));
    }

    /** The number of rak'at, next to an arch. */
    public void showRakaat(TextView view, int rakaat) {
        view.setVisibility(rakaat == 0 ? View.GONE : View.VISIBLE);
        view.setText(number(rakaat));
        view.setContentDescription(
                context.getResources().getQuantityString(R.plurals.rakaat_count, rakaat, rakaat));
    }

    public String city(City city) {
        return switch (locale().getLanguage()) {
            case Language.ENGLISH -> city.english();
            case Language.FRENCH -> city.french();
            default -> city.arabic();
        };
    }

    public String problem(Problem problem, KhatmaKind kind) {
        if (kind == KhatmaKind.DAILY && problem == Problem.BAD_NIGHTS) {
            return context.getString(R.string.problem_bad_days);
        }
        if (kind == KhatmaKind.DAILY && problem == Problem.NIGHTS_ALREADY_RECITED) {
            return context.getString(R.string.problem_days_already_read);
        }
        return problem(problem);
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
