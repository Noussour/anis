package io.github.noussour.anis.ui.khatma;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.App;
import io.github.noussour.anis.domain.Prayer;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.TimeZone;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class KhatmaStateTest {
    /** The clock of the phone changes its zone while the app is open. */
    @Test
    public void tonightFollowsAPersonWhoTravels() {
        TimeZone home = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Africa/Algiers"));
            App app = ApplicationProvider.getApplicationContext();
            assertEquals(1, offset(app), 0.1);
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"));
            assertEquals(9, offset(app), 0.1);
        } finally {
            TimeZone.setDefault(home);
        }
    }

    /** Hours between the clock of the app and UTC. */
    private static double offset(App app) {
        LocalDateTime utc = LocalDateTime.ofInstant(app.instant(), ZoneOffset.UTC);
        return Duration.between(utc, app.now()).toSeconds() / 3600.0;
    }

    /** FR-006: the example starts tonight, and after midnight tonight is still the same evening. */
    @Test
    public void theExampleStartsOnTheEveningOfThisNight() throws Exception {
        App app = ApplicationProvider.getApplicationContext();
        for (String now : new String[] {"2027-02-07T21:30:00Z", "2027-02-08T01:15:00Z"}) {
            app.setClock(Clock.fixed(Instant.parse(now), ZoneOffset.UTC));
            KhatmaState example = KhatmaState.example(app);
            assertEquals(now, LocalDate.of(2027, 2, 7), example.dateOf(1));
            assertEquals(now, 1, example.today());
            assertEquals(now, 1, example.schedule().next());
        }
    }

    /** AC-081-2: tarawih comes first only from Isha, on its own evening. */
    @Test
    public void tarawihComesFirstOnItsNight() throws Exception {
        App app = ApplicationProvider.getApplicationContext();
        app.setClock(Clock.fixed(Instant.parse("2027-02-07T20:30:00Z"), ZoneOffset.UTC));
        KhatmaState tonight = KhatmaState.example(app);
        assertTrue(tonight.comesFirst(Prayer.ISHA));
        assertFalse(tonight.comesFirst(Prayer.MAGHRIB));
        assertFalse(tonight.comesFirst(null));
        // The night is logged, so the next one is tomorrow. Or Ramadan has not started yet.
        for (int today : new int[] {0, 2}) {
            KhatmaState later =
                    new KhatmaState(
                            tonight.khatma(),
                            tonight.logs(),
                            tonight.schedule(),
                            today,
                            tonight.index());
            assertFalse(later.comesFirst(Prayer.ISHA));
        }
        app.setClock(Clock.fixed(Instant.parse("2027-06-07T20:30:00Z"), ZoneOffset.UTC));
        assertFalse("a daily khatma", KhatmaState.example(app).comesFirst(Prayer.ISHA));
    }
}
