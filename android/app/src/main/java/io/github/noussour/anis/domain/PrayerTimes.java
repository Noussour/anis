package io.github.noussour.anis.domain;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;

/**
 * Prayer times of one day, computed on the phone, in minutes after the midnight that starts it. Far
 * from the equator, Isha can be after the next midnight. Same formulas as
 * shared/reference/prayer.py, from https://praytimes.org/calculation. shared/fixtures/prayer.json
 * proves them.
 */
public record PrayerTimes(int fajr, int sunrise, int dhuhr, int asr, int maghrib, int isha) {
    /** Refraction and half of the sun's disc, in degrees. */
    private static final double HORIZON = 0.833;

    /** The sun rises and sets every day of the year up to this latitude. */
    private static final double FARTHEST = 65;

    private static final long EPOCH_DAY_2000 = LocalDate.of(2000, 1, 1).toEpochDay();

    /**
     * How one country computes the times, from shared/spec/prayer.json.
     *
     * @param maghribAngle 0 when Maghrib is at sunset
     * @param ishaMinutes after Maghrib, 0 when {@code ishaAngle} tells Isha
     */
    public record Method(
            double fajrAngle,
            double maghribAngle,
            double maghribOffsetMinutes,
            double ishaAngle,
            double ishaMinutes,
            double ishaMinutesInRamadan,
            double asrShadow) {
        /** The same method with another length of the shadow at Asr. */
        public Method withAsrShadow(double length) {
            return new Method(
                    fajrAngle,
                    maghribAngle,
                    maghribOffsetMinutes,
                    ishaAngle,
                    ishaMinutes,
                    ishaMinutesInRamadan,
                    length);
        }
    }

    public int minutes(Prayer prayer) {
        return switch (prayer) {
            case FAJR -> fajr;
            case SUNRISE -> sunrise;
            case DHUHR -> dhuhr;
            case ASR -> asr;
            case MAGHRIB -> maghrib;
            case ISHA -> isha;
        };
    }

    /** What a clock shows. */
    public LocalTime of(Prayer prayer) {
        return LocalTime.ofSecondOfDay(Math.floorMod(minutes(prayer), 24 * 60) * 60L);
    }

    private interface Altitude {
        double at(double declination);
    }

    /** With the offset of the city at noon, because some countries change their clocks. */
    public static PrayerTimes of(LocalDate date, City city, Method method) {
        ZoneOffset offset = PrayerClock.offset(date, city.zone());
        Day day =
                new Day(
                        date.toEpochDay() - EPOCH_DAY_2000 - 0.5,
                        city.latitude(),
                        city.longitude(),
                        offset.getTotalSeconds() / 3600.0);
        double sunrise = day.sunrise();
        double sunset = day.sunset();
        if (Double.isNaN(sunrise + sunset)) {
            // The sun does not rise or set on this day, so the day of the nearest place where it
            // does is used.
            day =
                    new Day(
                            day.midnight(),
                            Math.copySign(FARTHEST, city.latitude()),
                            day.longitude(),
                            day.utcOffset());
            sunrise = day.sunrise();
            sunset = day.sunset();
        }
        double latitude = day.latitude();
        double night = 24 - (sunset - sunrise);
        double fajr = day.hour(5, -1, sun -> -method.fajrAngle());
        double dusk =
                method.maghribAngle() == 0
                        ? sunset
                        : day.hour(18, 1, sun -> -method.maghribAngle());
        double maghrib = (Double.isNaN(dusk) ? sunset : dusk) + method.maghribOffsetMinutes() / 60;
        double isha;
        if (method.ishaMinutes() == 0) {
            isha =
                    twilight(
                            day.hour(19, 1, sun -> -method.ishaAngle()),
                            sunset,
                            method.ishaAngle() / 60 * night);
        } else {
            boolean longer = KhatmaKind.isRamadan(date);
            isha = maghrib + (longer ? method.ishaMinutesInRamadan() : method.ishaMinutes()) / 60;
        }
        return new PrayerTimes(
                nearest(twilight(fajr, sunrise, -method.fajrAngle() / 60 * night)),
                nearest(sunrise),
                nearest(day.hour(12, 0, sun -> 0)),
                nearest(day.hour(15, 1, sun -> asrAltitude(latitude - sun, method.asrShadow()))),
                // Never early: people break their fast at Maghrib.
                (int) Math.ceil(maghrib * 60),
                nearest(isha));
    }

    /**
     * Far from the equator the sky may stay bright all night. Then the twilight is a part of the
     * night, {@code longest}, which is negative before sunrise.
     */
    private static double twilight(double hour, double edge, double longest) {
        // A comparison with NaN is false.
        return Math.abs(hour - edge) <= Math.abs(longest) ? hour : edge + longest;
    }

    /**
     * Height of the sun when a shadow reaches {@code length} times its object, plus the noon
     * shadow.
     */
    private static double asrAltitude(double noonDistance, double length) {
        double noonShadow = Math.tan(Math.toRadians(Math.abs(noonDistance)));
        return Math.toDegrees(Math.atan(1 / (length + noonShadow)));
    }

    private static int nearest(double hours) {
        return (int) Math.floor(hours * 60 + 0.5);
    }

    /**
     * The sun over one place on one day. {@code midnight} counts days from 2000-01-01 12:00 UTC.
     */
    private record Day(double midnight, double latitude, double longitude, double utcOffset) {
        double sunrise() {
            return hour(6, -1, sun -> -HORIZON);
        }

        double sunset() {
            return hour(18, 1, sun -> -HORIZON);
        }

        /** Side is -1 before noon, 1 after noon and 0 for noon itself. NaN for never. */
        double hour(double guess, int side, Altitude altitude) {
            double hour = guess;
            // The sun moves during the day, so its place is computed again at the time found.
            for (int pass = 0; pass < 3; pass++) {
                double day = midnight + (hour - utcOffset) / 24;
                double anomaly = Math.toRadians(357.529 + 0.98560028 * day);
                double mean = 280.459 + 0.98564736 * day;
                double ecliptic =
                        Math.toRadians(
                                mean + 1.915 * Math.sin(anomaly) + 0.020 * Math.sin(2 * anomaly));
                double tilt = Math.toRadians(23.439 - 0.00000036 * day);
                double declination = Math.asin(Math.sin(tilt) * Math.sin(ecliptic));
                double ascension =
                        Math.toDegrees(
                                Math.atan2(
                                        Math.cos(tilt) * Math.sin(ecliptic), Math.cos(ecliptic)));
                double equation = wrap((mean - ascension) / 15 + 12, 24) - 12;
                double noon = 12 + utcOffset - longitude / 15 - equation;
                double target = Math.toRadians(altitude.at(Math.toDegrees(declination)));
                hour = noon + side * fromNoon(target, declination);
            }
            return hour;
        }

        private double fromNoon(double altitude, double declination) {
            double phi = Math.toRadians(latitude);
            double cosine =
                    (Math.sin(altitude) - Math.sin(phi) * Math.sin(declination))
                            / (Math.cos(phi) * Math.cos(declination));
            return Math.toDegrees(Math.acos(cosine)) / 15;
        }

        private static double wrap(double value, double size) {
            return value - size * Math.floor(value / size);
        }
    }
}
