package io.github.noussour.anis.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.function.ToIntFunction;
import org.junit.Test;

public class PrayerClockTest {
    private static final LocalDate DAY = LocalDate.of(2027, 2, 11);

    private final PrayerClock clock =
            new PrayerClock(
                    new City(
                            "16",
                            "",
                            "Algiers",
                            "Alger",
                            "DZ",
                            ZoneId.of("Africa/Algiers"),
                            36.7538,
                            3.0588,
                            2.2),
                    new PrayerTimes.Method(18, 0, 3, 17, 0, 0, 1));

    private static Instant at(LocalDate day, int hour, int minute) {
        return day.atTime(hour, minute).toInstant(ZoneOffset.ofHours(1));
    }

    @Test
    public void theNextPrayerSkipsSunriseAndCrossesMidnight() {
        PrayerTimes today = clock.times(DAY);
        assertTrue(today.of(Prayer.FAJR).isBefore(LocalTime.of(7, 0)));
        assertEquals(Prayer.DHUHR, clock.next(at(DAY, 7, 0)).prayer());

        PrayerClock.Start atNight = clock.next(at(DAY, 23, 0));
        assertEquals(Prayer.FAJR, atNight.prayer());
        assertEquals(clock.times(DAY.plusDays(1)).of(Prayer.FAJR), atNight.time());
        assertEquals(DAY.plusDays(1), atNight.day());
    }

    /** AC-063-2: since the last prayer, then ahead of the next one from the middle. */
    @Test
    public void theTimerTurnsInTheMiddleOfTwoPrayers() {
        Instant asr = DAY.atTime(clock.times(DAY).of(Prayer.ASR)).toInstant(ZoneOffset.ofHours(1));
        Instant maghrib =
                DAY.atTime(clock.times(DAY).of(Prayer.MAGHRIB)).toInstant(ZoneOffset.ofHours(1));
        PrayerClock.Countdown before = clock.countdown(maghrib.minusSeconds(1));
        assertTrue(before.isAhead());
        assertEquals(Duration.ofSeconds(1), before.left());
        PrayerClock.Countdown started = clock.countdown(maghrib);
        assertFalse(started.isAhead());
        assertEquals(Prayer.MAGHRIB, started.start().prayer());
        assertEquals(Prayer.ISHA, clock.next(maghrib).prayer());

        Duration half = Duration.between(asr, maghrib).dividedBy(2);
        PrayerClock.Countdown last = clock.countdown(asr.plus(half).minusSeconds(1));
        assertEquals(Prayer.ASR, last.start().prayer());
        assertEquals(half.minusSeconds(1).negated(), last.left());
        PrayerClock.Countdown next = clock.countdown(asr.plus(half));
        assertEquals(Prayer.MAGHRIB, next.start().prayer());
        assertTrue(next.isAhead());
    }

    /** AC-063-2: the night belongs to Isha of the day before, then to Fajr. */
    @Test
    public void theTimerCrossesMidnight() {
        PrayerClock.Countdown afterMidnight = clock.countdown(at(DAY, 0, 5));
        assertEquals(Prayer.ISHA, afterMidnight.start().prayer());
        assertEquals(DAY.minusDays(1), afterMidnight.start().day());
        assertEquals(Prayer.FAJR, clock.countdown(at(DAY, 4, 0)).start().prayer());
    }

    /** AC-064-1: the last prayer is maybe the one of yesterday, and sunrise is not a prayer. */
    @Test
    public void theLastPrayerSkipsSunriseAndCrossesMidnight() {
        PrayerTimes today = clock.times(DAY);
        PrayerClock.Start morning = clock.last(at(DAY, 9, 0));
        assertEquals(Prayer.FAJR, morning.prayer());
        assertEquals(today.of(Prayer.FAJR), morning.time());
        PrayerClock.Start atNight = clock.last(at(DAY, 0, 5));
        assertEquals(Prayer.ISHA, atNight.prayer());
        assertEquals(DAY.minusDays(1), atNight.day());
        Instant maghrib = DAY.atTime(today.of(Prayer.MAGHRIB)).toInstant(ZoneOffset.ofHours(1));
        assertEquals(Prayer.MAGHRIB, clock.last(maghrib).prayer());
        assertEquals(Prayer.ASR, clock.last(maghrib.minusSeconds(1)).prayer());
    }

    /** AC-062-3: the calls include sunrise, and Friday has its own. */
    @Test
    public void findsTheNextCallThatIsWanted() {
        PrayerClock.Start sunrise = clock.after(at(DAY, 7, 0), start -> true);
        assertEquals(Call.SUNRISE, sunrise.call());
        PrayerClock.Start friday = clock.after(at(DAY, 7, 0), one -> one.call() == Call.JUMUAH);
        assertEquals(LocalDate.of(2027, 2, 12), friday.day());
        assertEquals(Prayer.DHUHR, friday.prayer());
        PrayerClock.Start dhuhr =
                clock.after(friday.instant().minusSeconds(1), one -> one.call() == Call.DHUHR);
        assertEquals(LocalDate.of(2027, 2, 13), dhuhr.day());
        assertNull(clock.after(at(DAY, 7, 0), start -> false));
    }

    /** AC-063-2. */
    @Test
    public void theNotificationChangesWithThePrayerAndTheDay() {
        Instant isha =
                DAY.atTime(clock.times(DAY).of(Prayer.ISHA)).toInstant(ZoneOffset.ofHours(1));
        assertEquals(isha, clock.nextChange(isha.minusSeconds(60)));
        Instant midnight = DAY.plusDays(1).atStartOfDay().toInstant(ZoneOffset.ofHours(1));
        assertEquals(midnight, clock.nextChange(isha)); // Before the middle of the night.
        Instant middle = clock.nextChange(midnight);
        assertEquals(Prayer.ISHA, clock.countdown(middle.minusSeconds(1)).start().prayer());
        assertEquals(Prayer.FAJR, clock.countdown(middle).start().prayer());
    }

    /** FR-058, with the hours of Algiers on 11 February 2027. */
    @Test
    public void knowsWhichPrayerItIs() {
        PrayerTimes times = clock.times(DAY);
        Instant sunrise = DAY.atTime(times.of(Prayer.SUNRISE)).toInstant(ZoneOffset.ofHours(1));
        Instant dhuhr = DAY.atTime(times.of(Prayer.DHUHR)).toInstant(ZoneOffset.ofHours(1));
        assertEquals(Prayer.ISHA, clock.current(at(DAY, 0, 30)));
        assertEquals(Prayer.FAJR, clock.current(sunrise.minusSeconds(1)));
        assertNull(clock.current(sunrise));
        assertNull(clock.current(dhuhr.minusSeconds(1)));
        assertEquals(Prayer.DHUHR, clock.current(dhuhr));
        assertEquals(Prayer.ISHA, clock.current(at(DAY, 23, 0)));
    }

    /** AC-081-7. */
    @Test
    public void theSkyFollowsThePrayer() {
        PrayerTimes times = clock.times(DAY);
        assertEquals(SkyHour.NIGHT, skyAt(LocalTime.of(0, 30)));
        assertEquals(SkyHour.NIGHT, skyAt(times.of(Prayer.FAJR).minusSeconds(1)));
        assertEquals(SkyHour.DAWN, skyAt(times.of(Prayer.FAJR)));
        assertEquals(SkyHour.DAWN, skyAt(times.of(Prayer.SUNRISE).minusSeconds(1)));
        assertEquals(SkyHour.DAY, skyAt(times.of(Prayer.SUNRISE)));
        assertEquals(SkyHour.DAY, skyAt(times.of(Prayer.DHUHR)));
        assertEquals(SkyHour.DAY, skyAt(times.of(Prayer.MAGHRIB).minusSeconds(1)));
        assertEquals(SkyHour.DUSK, skyAt(times.of(Prayer.MAGHRIB)));
        assertEquals(SkyHour.DUSK, skyAt(times.of(Prayer.ISHA).minusSeconds(1)));
        assertEquals(SkyHour.NIGHT, skyAt(times.of(Prayer.ISHA)));
    }

    private SkyHour skyAt(LocalTime time) {
        return SkyHour.of(clock.current(DAY.atTime(time).toInstant(ZoneOffset.ofHours(1))));
    }

    /** AC-061-1: the first of the reminders that were chosen, once each day. */
    @Test
    public void theRemindersFollowTheirPrayers() {
        ToIntFunction<Call> lead = call -> call == Call.ISHA ? 15 : call == Call.MAGHRIB ? 30 : 0;
        Instant maghrib =
                DAY.atTime(clock.times(DAY).of(Prayer.MAGHRIB)).toInstant(ZoneOffset.ofHours(1));
        Instant isha =
                DAY.atTime(clock.times(DAY).of(Prayer.ISHA)).toInstant(ZoneOffset.ofHours(1));
        Instant first = clock.nextReminder(at(DAY, 12, 0), lead);
        assertEquals(maghrib.minus(Duration.ofMinutes(30)), first);
        assertEquals(Prayer.MAGHRIB, clock.toRemind(first, lead).prayer());
        assertNull(clock.toRemind(first.minusSeconds(1), lead));
        // When the alarm rings, the next one is another prayer, not now.
        Instant second = clock.nextReminder(first, lead);
        assertEquals(isha.minus(Duration.ofMinutes(15)), second);
        assertEquals(DAY.plusDays(1), clock.today(clock.nextReminder(second, lead)));
        assertNull(clock.nextReminder(first, call -> 0));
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
