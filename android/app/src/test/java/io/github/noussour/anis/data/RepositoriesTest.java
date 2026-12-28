package io.github.noussour.anis.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import android.database.Cursor;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.domain.Group;
import io.github.noussour.anis.domain.Khatma;
import io.github.noussour.anis.domain.KhatmaDraft;
import io.github.noussour.anis.domain.KhatmaFilter;
import io.github.noussour.anis.domain.KhatmaFilter.Sort;
import io.github.noussour.anis.domain.KhatmaKind;
import io.github.noussour.anis.domain.Member;
import io.github.noussour.anis.domain.NightLog;
import io.github.noussour.anis.domain.Progress;
import io.github.noussour.anis.domain.Recall;
import io.github.noussour.anis.domain.Role;
import io.github.noussour.anis.domain.School;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Real SQLite database, no mock. */
@RunWith(AndroidJUnit4.class)
public class RepositoriesTest {
    private static final char[] PASSWORD = "ramadan-2027".toCharArray();
    private static final int LAST = 6214;

    private UserDatabase database;
    private AccountRepository accounts;
    private GroupRepository groups;
    private KhatmaRepository khatmas;

    @Before
    public void setUp() {
        database = new UserDatabase(ApplicationProvider.getApplicationContext());
        accounts = new AccountRepository(database);
        groups = new GroupRepository(database);
        khatmas = new KhatmaRepository(database);
    }

    @After
    public void tearDown() {
        database.close();
    }

    // Accounts

    /** AC-001-1, AC-002-1. */
    @Test
    public void signsUpLogsOutAndLogsIn() throws Exception {
        assertNull(accounts.current());
        long sara = signUp("Sara", "sara@example.org");
        assertEquals(
                new Account(sara, "Sara", "sara@example.org", "16", School.MALIKI),
                accounts.current());
        accounts.logOut();
        assertNull(accounts.current());

        assertFalse(accounts.logIn("sara@example.org", "wrong-password".toCharArray()));
        assertFalse(accounts.logIn("nobody@example.org", PASSWORD));
        assertNull(accounts.current());
        assertTrue(accounts.logIn(" SARA@example.org ", PASSWORD));
        assertEquals(sara, accounts.current().id());
    }

    /** AC-001-1. */
    @Test
    public void refusesAnEmailAlreadyUsed() throws Exception {
        signUp("Sara", "sara@example.org");
        assertThrows(
                AccountRepository.EmailTakenException.class,
                () -> signUp("Other", "Sara@Example.org"));
        assertEquals("Sara", accounts.current().name());
    }

    /** AC-003-1. */
    @Test
    public void editsTheProfile() throws Exception {
        signUp("Omar", "omar@example.org");
        long sara = signUp("Sara", "sara@example.org");
        accounts.update(new Account(sara, "Sara B", "sara.b@example.org", "31", School.HANAFI));
        assertEquals(
                new Account(sara, "Sara B", "sara.b@example.org", "31", School.HANAFI),
                accounts.current());
        assertThrows(
                AccountRepository.EmailTakenException.class,
                () ->
                        accounts.update(
                                new Account(
                                        sara, "Sara", "omar@example.org", "31", School.HANAFI)));
        assertEquals("sara.b@example.org", accounts.current().email());
    }

    /** AC-004-1. */
    @Test
    public void changesThePasswordOnlyWithTheCurrentOne() throws Exception {
        long sara = signUp("Sara", "sara@example.org");
        char[] next = "another-password".toCharArray();
        assertFalse(accounts.changePassword(sara, next, next));
        assertTrue(accounts.logIn("sara@example.org", PASSWORD));
        assertTrue(accounts.changePassword(sara, PASSWORD, next));
        assertFalse(accounts.logIn("sara@example.org", PASSWORD));
        assertTrue(accounts.logIn("sara@example.org", next));
    }

    /** AC-005-2. */
    @Test
    public void deletionLeavesNothingBehind() throws Exception {
        long omar = signUp("Omar", "omar@example.org");
        long circle = groups.create(omar, "Family");
        long sara = signUp("Sara", "sara@example.org");
        groups.add(omar, circle, "sara@example.org");
        groups.create(sara, "Only me");
        long own = khatmas.create(sara, draft("Mine", 0, "2027-02-07"));
        khatmas.logNight(sara, own, 1, 119, null, List.of(60, 119));
        long shared = khatmas.create(omar, draft("Ours", circle, "2027-02-07"));
        khatmas.logNight(sara, shared, 1, 119, null, List.of());

        assertEquals(
                AccountRepository.Deletion.WRONG_PASSWORD,
                accounts.delete(sara, "wrong-password".toCharArray()));
        assertEquals(AccountRepository.Deletion.DELETED, accounts.delete(sara, PASSWORD));
        assertNull(accounts.current());
        for (String table : List.of("session", "membership", "night_log", "rakaa_log")) {
            assertEquals(table, 0, count(table));
        }
        assertEquals("the khatma of the group stays", 1, count("khatma"));
        assertEquals("the empty group left with its leader", 1, count("khatma_group"));
    }

    /** AC-005-1. */
    @Test
    public void aLeaderHandsOverBeforeDeletingTheAccount() throws Exception {
        long sara = signUp("Sara", "sara@example.org");
        long omar = signUp("Omar", "omar@example.org");
        long circle = groups.create(omar, "Family");
        groups.add(omar, circle, "sara@example.org");
        groups.create(omar, "Empty");
        assertEquals(AccountRepository.Deletion.LEADS_A_GROUP, accounts.delete(omar, PASSWORD));
        assertEquals("nothing was deleted", 2, count("khatma_group"));
        groups.handOver(omar, circle, sara);
        assertEquals(AccountRepository.Deletion.DELETED, accounts.delete(omar, PASSWORD));
        assertEquals(Role.LEADER, groups.find(sara, circle).role());
    }

    // Groups

    /** FR-020, AC-020-1. */
    @Test
    public void managesAGroup() throws Exception {
        long sara = signUp("Sara", "sara@example.org");
        long omar = signUp("Omar", "omar@example.org");
        long circle = groups.create(omar, " Family ");
        assertEquals(
                GroupRepository.Addition.UNKNOWN_EMAIL,
                groups.add(omar, circle, "nobody@example.org"));
        assertEquals(GroupRepository.Addition.ADDED, groups.add(omar, circle, "Sara@example.org"));
        assertEquals(
                GroupRepository.Addition.ALREADY_MEMBER,
                groups.add(omar, circle, "sara@example.org"));
        assertEquals(
                GroupRepository.Addition.ALREADY_MEMBER,
                groups.add(omar, circle, "omar@example.org"));
        assertEquals(
                List.of(new Group(circle, "Family", Role.MEMBER, 2, List.of("Omar", "Sara"))),
                groups.all(sara));

        groups.handOver(omar, circle, sara);
        assertEquals(
                List.of(
                        new Member(sara, "Sara", Role.LEADER),
                        new Member(omar, "Omar", Role.MEMBER)),
                groups.people(omar, circle));
        groups.remove(omar, circle, omar);
        assertEquals(List.of(), groups.all(omar));
        assertNull(groups.find(omar, circle));
        groups.rename(sara, circle, "Home");
        assertEquals("Home", groups.find(sara, circle).name());
        groups.delete(sara, circle);
        assertEquals(List.of(), groups.all(sara));
    }

    /** AC-007-2. */
    @Test
    public void theRepositoryRefusesAMember() throws Exception {
        long sara = signUp("Sara", "sara@example.org");
        long omar = signUp("Omar", "omar@example.org");
        long circle = groups.create(omar, "Family");
        groups.add(omar, circle, "sara@example.org");
        long shared = khatmas.create(omar, draft("Ours", circle, "2027-02-07"));

        assertFalse(khatmas.find(sara, shared).editable());
        assertRefused(() -> groups.rename(sara, circle, "Mine"));
        assertRefused(() -> groups.delete(sara, circle));
        assertRefused(() -> groups.add(sara, circle, "omar@example.org"));
        assertRefused(() -> groups.remove(sara, circle, omar));
        assertRefused(() -> groups.handOver(sara, circle, sara));
        assertRefused(() -> khatmas.create(sara, draft("Second", circle, "2027-02-07")));
        assertRefused(() -> khatmas.update(sara, shared, draft("Mine", 0, "2027-02-07")));
        assertRefused(() -> khatmas.setPaused(sara, shared, true));
        assertRefused(() -> khatmas.delete(sara, shared));
        assertEquals("Ours", khatmas.find(omar, shared).name());

        khatmas.logNight(sara, shared, 1, 100, null, List.of());
        assertEquals("a member logs their own nights", 100, khatmas.find(sara, shared).position());
        assertEquals("each person has a position", 0, khatmas.find(omar, shared).position());
    }

    @Test
    public void aStrangerSeesNothing() throws Exception {
        long omar = signUp("Omar", "omar@example.org");
        long circle = groups.create(omar, "Family");
        long own = khatmas.create(omar, draft("Mine", 0, "2027-02-07"));
        long stranger = signUp("Sara", "sara@example.org");
        assertNull(khatmas.find(stranger, own));
        assertEquals(List.of(), khatmas.list(stranger, KhatmaFilter.ALL));
        assertRefused(() -> groups.people(stranger, circle));
        assertRefused(() -> khatmas.logNight(stranger, own, 1, 10, null, List.of()));
        assertRefused(() -> khatmas.delete(stranger, own));
    }

    // Khatmas

    /** FR-010 to FR-014. */
    @Test
    public void createsEditsPausesAndDeletes() throws Exception {
        long sara = signUp("Sara", "sara@example.org");
        long id = khatmas.create(sara, draft(" Ramadan ", 0, "2027-02-07"));
        Khatma khatma = khatmas.find(sara, id);
        assertEquals("Ramadan", khatma.name());
        assertEquals(Khatma.Status.ACTIVE, khatma.status());
        assertTrue(khatma.editable());
        assertFalse(khatma.isGroup());
        assertEquals(khatma, khatmas.current(sara));

        khatmas.update(
                sara,
                id,
                new KhatmaDraft(
                        "Second half",
                        KhatmaKind.TARAWIH,
                        0,
                        LocalDate.of(2027, 2, 9),
                        20,
                        12,
                        3000,
                        LAST,
                        "note"));
        khatma = khatmas.find(sara, id);
        assertEquals("Second half", khatma.name());
        assertEquals(20, khatma.nights());
        assertEquals("note", khatma.note());
        assertEquals("nothing recited yet", 3000, khatma.position());
        assertEquals(0, khatma.percent());

        khatmas.setPaused(sara, id, true);
        assertEquals(Khatma.Status.PAUSED, khatmas.find(sara, id).status());
        assertNull(khatmas.current(sara));
        khatmas.setPaused(sara, id, false);
        khatmas.logNight(sara, id, 1, 3100, null, List.of());
        khatmas.delete(sara, id);
        assertNull(khatmas.find(sara, id));
        assertEquals(0, count("night_log"));
    }

    /** AC-015-1. */
    @Test
    public void loggingANightTwiceKeepsOneEntryAndMovesTheNextOne() throws Exception {
        long sara = signUp("Sara", "sara@example.org");
        long id = khatmas.create(sara, draft("Ramadan", 0, "2027-02-07"));
        khatmas.logNight(sara, id, 1, 100, 45, List.of(50, 100));
        khatmas.logNight(sara, id, 2, 200, null, List.of());
        khatmas.logNight(sara, id, 1, 120, null, List.of(120));
        assertEquals(
                List.of(new NightLog(1, 0, 120, null), new NightLog(2, 120, 200, null)),
                khatmas.logs(sara, id));
        assertEquals(List.of(120), khatmas.rakaaEnds(sara, id, 1));
        assertThrows(
                IllegalArgumentException.class,
                () -> khatmas.logNight(sara, id, 1, 201, null, List.of()));
        assertEquals("a refused night changes nothing", 2, khatmas.logs(sara, id).size());
    }

    /** FR-015: a rak'a never ends before its night starts. */
    @Test
    public void aLongerNightTakesTheRakaatOfTheNextOne() throws Exception {
        long sara = signUp("Sara", "sara@example.org");
        long id = khatmas.create(sara, draft("Ramadan", 0, "2027-02-07"));
        khatmas.logNight(sara, id, 1, 100, null, List.of());
        khatmas.logNight(sara, id, 2, 200, null, List.of(125, 150, 175, 200));
        khatmas.logNight(sara, id, 1, 150, null, List.of());
        assertEquals(List.of(175, 200), khatmas.rakaaEnds(sara, id, 2));
        // A prayer planned before the night before was corrected.
        khatmas.logNight(sara, id, 2, 200, null, List.of(125, 150, 175, 200));
        assertEquals(List.of(175, 200), khatmas.rakaaEnds(sara, id, 2));
    }

    /** FR-013. */
    @Test
    public void aKhatmaWithAReserveNightCanBeRenamed() throws Exception {
        long sara = signUp("Sara", "sara@example.org");
        long id = khatmas.create(sara, draft("Ramadan", 0, "2027-02-07"));
        khatmas.logNight(sara, id, 30, 100, null, List.of());
        khatmas.update(sara, id, draft("New name", 0, "2027-02-07"));
        assertEquals("New name", khatmas.find(sara, id).name());
    }

    /** FR-010, FR-013: a khatma of a year, and its kind is fixed once something is logged. */
    @Test
    public void aDailyKhatmaGoesOnAfterItsPlan() throws Exception {
        long sara = signUp("Sara", "sara@example.org");
        KhatmaDraft tarawih = draft("Ramadan", 0, "2027-02-07");
        KhatmaDraft daily =
                new KhatmaDraft(
                        "My khatma",
                        KhatmaKind.DAILY,
                        0,
                        LocalDate.of(2027, 5, 1),
                        365,
                        KhatmaKind.DAILY.defaultRakaat(),
                        0,
                        LAST,
                        "");
        long id = khatmas.create(sara, tarawih);
        khatmas.update(sara, id, daily);
        assertEquals(KhatmaKind.DAILY, khatmas.find(sara, id).kind());
        khatmas.logNight(sara, id, 1, 20, null, List.of());
        assertThrows(IllegalArgumentException.class, () -> khatmas.update(sara, id, tarawih));
        khatmas.logNight(sara, id, 999, 40, null, List.of());
        for (int day : new int[] {0, 1000}) {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> khatmas.logNight(sara, id, day, 40, null, List.of()));
        }
        long prayed = khatmas.create(sara, tarawih);
        assertThrows(
                IllegalArgumentException.class,
                () -> khatmas.logNight(sara, prayed, 31, 40, null, List.of()));
    }

    /** AC-015-2. */
    @Test
    public void aDeletedNightGivesItsVersesBack() throws Exception {
        long sara = signUp("Sara", "sara@example.org");
        long id = khatmas.create(sara, draft("Ramadan", 0, "2027-02-07"));
        khatmas.logNight(sara, id, 1, 100, null, List.of(50, 100));
        khatmas.logNight(sara, id, 2, 200, 40, List.of(150, 200));
        khatmas.logNight(sara, id, 3, LAST, null, List.of());
        assertEquals(Khatma.Status.FINISHED, khatmas.find(sara, id).status());
        khatmas.deleteNight(sara, id, 2);
        assertEquals(
                List.of(new NightLog(1, 0, 100, null), new NightLog(3, 100, LAST, null)),
                khatmas.logs(sara, id));
        assertEquals(List.of(), khatmas.rakaaEnds(sara, id, 2));
        assertEquals(List.of(50, 100), khatmas.rakaaEnds(sara, id, 1));
        khatmas.deleteNight(sara, id, 3);
        assertEquals(100, khatmas.find(sara, id).position());
        assertEquals(Khatma.Status.ACTIVE, khatmas.find(sara, id).status());
        long stranger = signUp("Omar", "omar@example.org");
        assertRefused(() -> khatmas.deleteNight(stranger, id, 1));
        assertEquals(1, khatmas.logs(sara, id).size());
    }

    /** FR-017. */
    @Test
    public void finishesWithTheLastVerse() throws Exception {
        long sara = signUp("Sara", "sara@example.org");
        long id = khatmas.create(sara, draft("Ramadan", 0, "2027-02-07"));
        khatmas.logNight(sara, id, 1, LAST, null, List.of());
        assertEquals(Khatma.Status.FINISHED, khatmas.find(sara, id).status());
        assertEquals(100, khatmas.find(sara, id).percent());
        khatmas.setPaused(sara, id, true);
        assertEquals(Khatma.Status.FINISHED, khatmas.find(sara, id).status());
        khatmas.logNight(sara, id, 1, 6000, null, List.of());
        assertEquals("corrected", Khatma.Status.ACTIVE, khatmas.find(sara, id).status());
    }

    /** FR-013: what a member recited stays inside the khatma that the leader changes. */
    @Test
    public void theLeaderKeepsTheNightsOfTheMembers() throws Exception {
        long sara = signUp("Sara", "sara@example.org");
        long omar = signUp("Omar", "omar@example.org");
        long circle = groups.create(omar, "Family");
        groups.add(omar, circle, "sara@example.org");
        long id = khatmas.create(omar, draft("Ours", circle, "2027-02-07"));
        khatmas.logNight(sara, id, 3, 500, null, List.of());

        LocalDate first = LocalDate.of(2027, 2, 7);
        for (KhatmaDraft wrong :
                List.of(
                        new KhatmaDraft(
                                "Ours", KhatmaKind.TARAWIH, circle, first, 29, 8, 0, 400, ""),
                        new KhatmaDraft(
                                "Ours", KhatmaKind.TARAWIH, circle, first, 29, 8, 600, LAST, ""),
                        new KhatmaDraft(
                                "Ours", KhatmaKind.TARAWIH, circle, first, 2, 8, 0, LAST, ""))) {
            assertThrows(IllegalArgumentException.class, () -> khatmas.update(omar, id, wrong));
        }
        assertEquals(1, khatmas.everyonesLogs(omar, id).size());
        assertRefused(() -> khatmas.everyonesLogs(sara, id));
        khatmas.update(
                omar,
                id,
                new KhatmaDraft("Ours", KhatmaKind.TARAWIH, circle, first, 20, 8, 0, 500, ""));
        assertEquals(100, khatmas.find(sara, id).percent());
    }

    /** FR-017: an account that is deleted no longer holds the group back. */
    @Test
    public void aDeletedAccountDoesNotHoldTheGroupBack() throws Exception {
        long omar = signUp("Omar", "omar@example.org");
        long sara = signUp("Sara", "sara@example.org");
        long circle = groups.create(omar, "Family");
        groups.add(omar, circle, "sara@example.org");
        long id = khatmas.create(omar, draft("Ours", circle, "2027-02-07"));
        khatmas.logNight(omar, id, 1, LAST, null, List.of());
        assertEquals(Khatma.Status.ACTIVE, khatmas.find(omar, id).status());
        assertEquals(AccountRepository.Deletion.DELETED, accounts.delete(sara, PASSWORD));
        assertEquals(Khatma.Status.FINISHED, khatmas.find(omar, id).status());
    }

    /** FR-017 in a group. */
    @Test
    public void aGroupFinishesWithItsLastMember() throws Exception {
        long sara = signUp("Sara", "sara@example.org");
        long omar = signUp("Omar", "omar@example.org");
        long circle = groups.create(omar, "Family");
        groups.add(omar, circle, "sara@example.org");
        long shared = khatmas.create(omar, draft("Ours", circle, "2027-02-07"));
        khatmas.logNight(sara, shared, 1, LAST, null, List.of());
        assertEquals(Khatma.Status.ACTIVE, khatmas.find(omar, shared).status());
        assertNull("nothing left for Sara", khatmas.current(sara));
        assertEquals(
                List.of(new Progress("Omar", 0), new Progress("Sara", 100)),
                khatmas.people(sara, shared));
        khatmas.logNight(omar, shared, 1, LAST, null, List.of());
        assertEquals(Khatma.Status.FINISHED, khatmas.find(sara, shared).status());

        long lina = signUp("Lina", "lina@example.org");
        assertThrows(SecurityException.class, () -> khatmas.people(lina, shared));
        groups.add(omar, circle, "lina@example.org");
        assertEquals(Khatma.Status.ACTIVE, khatmas.find(omar, shared).status());
        groups.remove(omar, circle, lina);
        assertEquals(Khatma.Status.FINISHED, khatmas.find(omar, shared).status());
    }

    /** FR-031 to FR-033. */
    @Test
    public void searchesFiltersAndSorts() throws Exception {
        long sara = signUp("Sara", "sara@example.org");
        long omar = signUp("Omar", "omar@example.org");
        long circle = groups.create(omar, "Family");
        groups.add(omar, circle, "sara@example.org");
        long ramadan = khatmas.create(omar, draft("Ramadan", 0, "2027-02-07"));
        khatmas.create(omar, draft("autumn 100%", 0, "2026-10-01"));
        khatmas.create(omar, draft("Together", circle, "2027-02-08"));
        khatmas.logNight(omar, ramadan, 1, 3000, null, List.of());
        khatmas.setPaused(omar, ramadan, true);

        assertEquals(List.of("Together", "Ramadan", "autumn 100%"), names(omar, KhatmaFilter.ALL));
        assertEquals(List.of("Together"), names(sara, KhatmaFilter.ALL));
        assertEquals("by name", List.of("Ramadan"), names(omar, text("ramad")));
        assertEquals("by member", List.of("Together"), names(omar, text("Sara")));
        assertEquals("by date", List.of("Together", "Ramadan"), names(omar, text("2027-02")));
        assertEquals("% is a character", List.of("autumn 100%"), names(omar, text("0%")));
        assertEquals(List.of(), names(omar, text("' OR 1=1 --")));
        assertEquals(
                List.of("Together"),
                names(omar, new KhatmaFilter("", true, null, null, null, Sort.NAME, false)));
        assertEquals(
                "filters combine",
                List.of("Ramadan"),
                names(
                        omar,
                        new KhatmaFilter(
                                "",
                                false,
                                Khatma.Status.PAUSED,
                                LocalDate.of(2027, 1, 1),
                                LocalDate.of(2027, 2, 7),
                                Sort.NAME,
                                false)));
        assertEquals(
                List.of("autumn 100%", "Ramadan", "Together"),
                names(omar, new KhatmaFilter("", null, null, null, null, Sort.NAME, false)));
        assertEquals(
                "Ramadan",
                names(omar, new KhatmaFilter("", null, null, null, null, Sort.PROGRESS, true))
                        .get(0));
    }

    // Quran

    /** AC-030-1: names in both alphabets, with or without the word "surah", and numbers. */
    @Test
    public void findsSurahsByNameAndNumber() throws Exception {
        MushafIndex index = new QuranDatabase(ApplicationProvider.getApplicationContext()).index();
        for (String query : List.of("البقرة", "سورة البقرة", "al baqarah", "Baqara", "2")) {
            assertEquals(query, 2, index.search(query).get(0).number());
            assertEquals(query, 1, index.search(query).size());
        }
        assertEquals(List.of(), index.search("xyz"));
        assertEquals(List.of(), index.search("  "));
        assertEquals(604, index.pages());
    }

    /** AC-030-1. */
    @Test
    public void findsVersesWithoutTheirMarks() throws Exception {
        QuranDatabase quran = new QuranDatabase(ApplicationProvider.getApplicationContext());
        MushafIndex index = quran.index();
        List<Surah> surahs = index.surahs();
        assertEquals(114, surahs.size());
        assertEquals(LAST, surahs.get(113).end());
        assertEquals(-1, surahs.get(0).endOf(8));
        assertEquals(7, surahs.get(0).endOf(7));

        // Uses the name of a surah from the database, so that no verse is written here.
        String word = surahs.get(18).nameArabic();
        List<Verse> found = quran.search(word, 500);
        assertFalse(found.isEmpty());
        for (Verse verse : found) {
            assertEquals("shows the original text", quran.verse(verse.id()), verse);
        }
        assertEquals(3, quran.search(word, 3).size());
        assertEquals(List.of(), quran.search("%", 10));
        assertEquals(List.of(), quran.search("  ", 10));

        for (int id : new int[] {1, 7, 8, 292, 293, LAST}) {
            Verse verse = quran.verse(id);
            assertEquals(verse.surah(), index.surahOf(id).number());
            assertEquals(verse.number(), index.numberOf(id));
            assertEquals(verse.pageLast(), index.lastPageOf(id));
        }
        // FR-040: a verse is found by its number, in both kinds of digits.
        assertEquals(262, index.verseAt("2:255"));
        assertEquals(262, index.verseAt("٢:٢٥٥"));
        assertEquals(262, index.verseAt("البقرة 255"));
        assertEquals(262, index.verseAt("Al-Baqarah 255"));
        assertEquals(0, index.verseAt("2:286"));
        assertEquals(0, index.verseAt("255"));
        assertEquals("١٨", 18, index.search("١٨").get(0).number());
        assertEquals(7, quran.between(0, 7).size());
        assertEquals(1, quran.firstVerseOfPage(1));
        assertEquals(604, quran.verse(quran.firstVerseOfPage(604)).pageLast());
    }

    private interface Change {
        void run();
    }

    private static void assertRefused(Change change) {
        assertThrows(SecurityException.class, change::run);
    }

    /** FR-058: the same steps as in RecallTests.swift. */
    @Test
    public void eachPersonAndTheGuestHaveTheirOwnList() throws Exception {
        RecallRepository recalls = new RecallRepository(database);
        long sara = signUp("Sara", "sara@example.org");
        Instant now = Instant.ofEpochSecond(1_800_000_000);
        for (long user : new long[] {Settings.GUEST, sara}) {
            assertTrue(recalls.all(user).isEmpty());
            recalls.set(user, 112, true);
            recalls.set(user, 113, true);
            recalls.set(user, 113, false);
            recalls.rate(user, List.of(112, 114, 111), Map.of(112, true, 114, false), now);
            assertEquals(
                    Map.of(
                            111, new Recall(0, 1_800_000_000),
                            112, new Recall(4, 1_800_000_000),
                            114, new Recall(0, 1_800_000_000)),
                    recalls.all(user));
        }
        accounts.delete(sara, PASSWORD);
        assertTrue(recalls.all(sara).isEmpty());
        assertEquals(3, recalls.all(Settings.GUEST).size());
    }

    private long signUp(String name, String email) throws Exception {
        return accounts.signUp(name, email, PASSWORD, "16", School.MALIKI);
    }

    private static KhatmaDraft draft(String name, long groupId, String firstEvening) {
        return new KhatmaDraft(
                name,
                KhatmaKind.TARAWIH,
                groupId,
                LocalDate.parse(firstEvening),
                29,
                8,
                0,
                LAST,
                "");
    }

    private static KhatmaFilter text(String text) {
        return new KhatmaFilter(text, null, null, null, null, Sort.START_DATE, true);
    }

    private List<String> names(long userId, KhatmaFilter filter) {
        return khatmas.list(userId, filter).stream().map(Khatma::name).collect(Collectors.toList());
    }

    private int count(String table) {
        try (Cursor c = database.getReadableDatabase().rawQuery("SELECT * FROM " + table, null)) {
            return c.getCount();
        }
    }
}
