package io.github.noussour.anis.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import org.junit.Test;

public class PrayerClockTest {
    private static final LocalDate DAY = LocalDate.of(2027, 2, 11);

    private final PrayerClock clock =
            new PrayerClock(
                    new City("16", "", "Algiers", 36.7538, 3.0588, 2.2),
                    new PrayerTimes.Method(1, 18, 17, 1, 3, false));

    private static Instant at(LocalDate day, int hour, int minute) {
        return day.atTime(hour, minute).toInstant(ZoneOffset.ofHours(1));
    }

    @Test
    public void theNextPrayerSkipsSunriseAndCrossesMidnight() {
        PrayerTimes today = clock.times(DAY);
        PrayerClock.Next afterFajr = clock.next(at(DAY, 7, 0));
        assertTrue(today.fajr().isBefore(LocalTime.of(7, 0)));
        assertEquals(Prayer.DHUHR, afterFajr.prayer());

        PrayerClock.Next atNight = clock.next(at(DAY, 23, 0));
        assertEquals(Prayer.FAJR, atNight.prayer());
        assertEquals(clock.times(DAY.plusDays(1)).fajr(), atNight.time());
        assertEquals(
                Duration.ofHours(1).plusSeconds(atNight.time().toSecondOfDay()), atNight.left());
    }

    /** FR-061. */
    @Test
    public void theReminderComesOnceEachEvening() {
        Instant isha = DAY.atTime(clock.times(DAY).isha()).toInstant(ZoneOffset.ofHours(1));
        Instant first = clock.nextReminder(at(DAY, 12, 0), 15);
        assertEquals(isha.minus(Duration.ofMinutes(15)), first);
        // When the alarm rings, the next one is tomorrow, not now.
        Instant second = clock.nextReminder(first, 15);
        assertEquals(DAY.plusDays(1), clock.today(second));
    }

    /** FR-070: the shortest way to turn, on both sides of north. */
    @Test
    public void turnsTheShortestWay() {
        assertEquals(30, Qibla.turn(105, 75), 1e-9);
        assertEquals(-30, Qibla.turn(105, 135), 1e-9);
        assertEquals(125, Qibla.turn(105, -20), 1e-9);
        assertEquals(-20, Qibla.turn(350, 10), 1e-9);
        assertEquals(20, Qibla.turn(10, 350), 1e-9);
    }
}
