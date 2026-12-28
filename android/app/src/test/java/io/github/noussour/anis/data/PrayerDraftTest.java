package io.github.noussour.anis.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import android.content.Context;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.domain.KhatmaDraft;
import io.github.noussour.anis.domain.KhatmaKind;
import io.github.noussour.anis.domain.Night;
import io.github.noussour.anis.domain.NightForm;
import io.github.noussour.anis.domain.NightLog;
import io.github.noussour.anis.domain.PrayerDraft;
import io.github.noussour.anis.domain.PrayerText;
import io.github.noussour.anis.domain.School;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/** QR-007, FR-057: a prayer that was interrupted, from its first verse to its confirmation. */
@RunWith(AndroidJUnit4.class)
public class PrayerDraftTest {
    private static final char[] PASSWORD = "ramadan-2027".toCharArray();
    private static final Instant START = Instant.parse("2027-02-08T20:00:00Z");
    private static final Night NIGHT = new Night(100, 140, List.of(110, 120, 130, 140));

    private Context context;
    private UserDatabase database;
    private AccountRepository accounts;
    private KhatmaRepository khatmas;
    private PrayerDraftStore drafts;
    private long sara;
    private long khatma;

    @Before
    public void setUp() throws Exception {
        context = ApplicationProvider.getApplicationContext();
        open();
        sara = signUp("Sara");
        khatma = khatmas.create(sara, plan(6214));
        khatmas.logNight(sara, khatma, 1, 100, null, List.of());
    }

    @After
    public void tearDown() {
        database.close();
    }

    @Test
    public void thePlaceIsFoundAgainAfterARestart() {
        PrayerDraft draft = started(sara, khatma);
        drafts.save(draft);
        for (int rakaa = 1; rakaa <= 3; rakaa++) {
            draft = draft.at(11 * rakaa, rakaa, START.plusSeconds(300L * rakaa));
            drafts.save(draft);
            restart();
            assertEquals(draft, drafts.read(sara));
        }
        assertEquals(15, drafts.read(sara).minutes());
        assertEquals("nothing is saved before the person confirms", 1, logs().size());
    }

    /** The app may be closed after the night is saved and before the draft is dropped. */
    @Test
    public void aPrayerConfirmedTwiceIsOneNight() {
        drafts.save(started(sara, khatma).at(22, 2, START.plusSeconds(600)));
        confirm(drafts.read(sara));
        restart();
        confirm(drafts.read(sara));
        assertEquals(List.of(new NightLog(1, 0, 100, null), new NightLog(2, 100, 120, 10)), logs());
        assertEquals(List.of(110, 120), khatmas.rakaaEnds(sara, khatma, 2));
        drafts.clear(sara);
        restart();
        assertNull(drafts.read(sara));
        assertEquals(2, logs().size());
    }

    @Test
    public void aPrayerThatIsDroppedLeavesNothing() {
        drafts.save(started(sara, khatma).at(22, 2, START));
        drafts.clear(sara);
        restart();
        assertNull(drafts.read(sara));
        assertEquals(1, logs().size());
    }

    @Test
    public void twoAccountsNeverMixTheirPrayers() throws Exception {
        long omar = signUp("Omar");
        long other = khatmas.create(omar, plan(6214));
        PrayerDraft first = started(sara, khatma).at(11, 1, START);
        PrayerDraft second = started(omar, other).at(33, 3, START);
        PrayerDraft guest = started(0, 0);
        for (PrayerDraft draft : List.of(first, second, guest)) {
            drafts.save(draft);
        }
        restart();
        assertEquals(first, drafts.read(sara));
        assertEquals(second, drafts.read(omar));
        assertEquals(guest, drafts.read(0));
        drafts.clear(omar);
        assertEquals(first, drafts.read(sara));
        assertThrows(
                "nobody confirms in the khatma of another person",
                SecurityException.class,
                () -> khatmas.logNight(omar, khatma, 2, 120, null, List.of()));
    }

    /** An id is never used again, so a new khatma or account does not get an old prayer. */
    @Test
    public void aDeletedKhatmaTakesNoPrayer() throws Exception {
        drafts.save(started(sara, khatma).at(22, 2, START));
        khatmas.delete(sara, khatma);
        long next = khatmas.create(sara, plan(6214));
        restart();
        assertThrows(SecurityException.class, () -> confirm(drafts.read(sara)));
        assertEquals(List.of(), khatmas.logs(sara, next));

        assertEquals(AccountRepository.Deletion.DELETED, accounts.delete(sara, PASSWORD));
        assertNull("a new account", drafts.read(signUp("Sara")));
    }

    @Test
    public void aKhatmaThatBecameShorterRefusesVersesAfterItsEnd() {
        drafts.save(started(sara, khatma).at(33, 3, START));
        khatmas.update(sara, khatma, plan(125));
        restart();
        PrayerDraft draft = drafts.read(sara);
        assertThrows(IllegalArgumentException.class, () -> confirm(draft));
        assertEquals("a refused night changes nothing", 1, logs().size());
        // The form proposes the last verse that still fits.
        NightForm limits = NightForm.of(khatmas.find(sara, khatma), logs(), draft.night());
        assertEquals(new NightForm(100, 125), limits);
        List<Integer> ends = new PrayerText(draft.verses()).confirmed(3, limits.limit());
        khatmas.logNight(sara, khatma, draft.night(), limits.limit(), null, ends);
        assertEquals(List.of(110, 120, 125), khatmas.rakaaEnds(sara, khatma, 2));
        assertEquals(100, khatmas.find(sara, khatma).percent());
    }

    /**
     * The clock of the phone may move during a prayer, or the text is opened again the day after.
     */
    @Test
    public void theMinutesStayBetweenTheLimitsOfTheForm() {
        PrayerDraft draft = started(sara, khatma);
        assertEquals(0, draft.at(22, 2, START.minusSeconds(3600)).minutes());
        assertEquals(600, draft.at(22, 2, START.plusSeconds(86_400)).minutes());
    }

    /** What the summary does when the person accepts the estimate. */
    private void confirm(PrayerDraft draft) {
        PrayerText text = new PrayerText(draft.verses());
        int end = text.endAfter(draft.rakaat());
        khatmas.logNight(
                draft.userId(),
                draft.khatmaId(),
                draft.night(),
                end,
                draft.minutes(),
                text.confirmed(draft.rakaat(), end));
    }

    private static PrayerDraft started(long user, long khatma) {
        return new PrayerDraft(user, khatma, 2, NIGHT, 0, 0, START, START, null);
    }

    private List<NightLog> logs() {
        return khatmas.logs(sara, khatma);
    }

    private void restart() {
        database.close();
        open();
    }

    private void open() {
        database = new UserDatabase(context);
        accounts = new AccountRepository(database);
        khatmas = new KhatmaRepository(database);
        drafts = new PrayerDraftStore(context);
    }

    private long signUp(String name) throws Exception {
        return accounts.signUp(name, name + "@example.org", PASSWORD, "16", School.MALIKI);
    }

    private static KhatmaDraft plan(int target) {
        return new KhatmaDraft(
                "Ramadan", KhatmaKind.TARAWIH, 0, LocalDate.of(2027, 2, 7), 29, 8, 0, target, "");
    }
}
