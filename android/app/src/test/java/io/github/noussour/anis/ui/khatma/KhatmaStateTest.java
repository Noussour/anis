package io.github.noussour.anis.ui.khatma;

import static org.junit.Assert.assertEquals;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.App;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class KhatmaStateTest {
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
}
