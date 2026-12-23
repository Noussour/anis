package io.github.noussour.anis.domain;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;

/**
 * Prayer times of one day, computed on the phone. Same formulas as shared/reference/prayer.py, from
 * https://praytimes.org/calculation. shared/fixtures/prayer.json proves them.
 */
public record PrayerTimes(
        LocalTime fajr,
        LocalTime sunrise,
        LocalTime dhuhr,
        LocalTime asr,
        LocalTime maghrib,
        LocalTime isha) {
    /** Refraction and half of the sun's disc, in degrees. */
    private static final double HORIZON = 0.833;

    private static final long EPOCH_DAY_2000 = LocalDate.of(2000, 1, 1).toEpochDay();

    /** Values of shared/spec/prayer.json. */
    public record Method(
            double utcOffsetHours,
            double fajrAngle,
            double ishaAngle,
            double asrShadow,
            double maghribOffsetMinutes,
            boolean verified) {
        /** Algeria keeps the same offset all year. */
        public ZoneOffset zone() {
            return ZoneOffset.ofTotalSeconds((int) Math.round(utcOffsetHours * 3600));
        }
    }

    public LocalTime of(Prayer prayer) {
        return switch (prayer) {
            case FAJR -> fajr;
            case SUNRISE -> sunrise;
            case DHUHR -> dhuhr;
            case ASR -> asr;
            case MAGHRIB -> maghrib;
            case ISHA -> isha;
        };
    }

    private interface Altitude {
        double at(double declination);
    }

    public static PrayerTimes of(LocalDate date, double latitude, double longitude, Method method) {
        Day day =
                new Day(
                        date.toEpochDay() - EPOCH_DAY_2000 - 0.5,
                        latitude,
                        longitude,
                        method.utcOffsetHours());
        double maghrib = day.hour(18, 1, sun -> -HORIZON) * 60 + method.maghribOffsetMinutes();
        return new PrayerTimes(
                nearest(day.hour(5, -1, sun -> -method.fajrAngle())),
                nearest(day.hour(6, -1, sun -> -HORIZON)),
                nearest(day.hour(12, 0, sun -> 0)),
                nearest(day.hour(15, 1, sun -> asrAltitude(latitude - sun, method.asrShadow()))),
                // Never early: people break their fast at Maghrib.
                clock((int) Math.ceil(maghrib)),
                nearest(day.hour(19, 1, sun -> -method.ishaAngle())));
    }

    /**
     * Height of the sun when a shadow reaches {@code length} times its object, plus the noon
     * shadow.
     */
    private static double asrAltitude(double noonDistance, double length) {
        double noonShadow = Math.tan(Math.toRadians(Math.abs(noonDistance)));
        return Math.toDegrees(Math.atan(1 / (length + noonShadow)));
    }

    private static LocalTime nearest(double hours) {
        return clock((int) Math.floor(hours * 60 + 0.5));
    }

    private static LocalTime clock(int minutes) {
        return LocalTime.ofSecondOfDay(Math.floorMod(minutes, 24 * 60) * 60L);
    }

    /**
     * The sun over one place on one day. {@code midnight} counts days from 2000-01-01 12:00 UTC.
     */
    private record Day(double midnight, double latitude, double longitude, double utcOffset) {
        /** Side is -1 before noon, 1 after noon and 0 for noon itself. */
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
