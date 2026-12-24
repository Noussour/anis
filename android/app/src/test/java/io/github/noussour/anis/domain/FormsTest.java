package io.github.noussour.anis.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class FormsTest {
    private static final List<NightLog> TWO_NIGHTS =
            List.of(new NightLog(1, 0, 100, null), new NightLog(3, 100, 250, 40));

    /** AC-001-2. */
    @Test
    public void signUpReportsEveryProblemAtOnce() {
        assertEquals(
                Map.of(
                        AccountForm.Field.NAME, Problem.REQUIRED,
                        AccountForm.Field.EMAIL, Problem.BAD_EMAIL,
                        AccountForm.Field.PASSWORD, Problem.SHORT_PASSWORD),
                AccountForm.signUp("  ", "adel@", chars("1234567"), chars("1234567")));
        assertEquals(
                Map.of(AccountForm.Field.CONFIRMATION, Problem.DIFFERENT_PASSWORDS),
                AccountForm.signUp(
                        "Sara", "sara@example.org", chars("12345678"), chars("1234567")));
        assertEquals(
                Map.of(),
                AccountForm.signUp(
                        "سارة", " sara@example.org ", chars("12345678"), chars("12345678")));
    }

    @Test
    public void logInOnlyAsksForAnEmailAndAPassword() {
        assertEquals(
                Map.of(
                        AccountForm.Field.EMAIL, Problem.REQUIRED,
                        AccountForm.Field.PASSWORD, Problem.REQUIRED),
                AccountForm.logIn("", chars("")));
        assertEquals(Map.of(), AccountForm.logIn("sara@example.org", chars("x")));
    }

    /** AC-003-1. */
    @Test
    public void profileRefusesABadEmailAndALongName() {
        assertEquals(
                Map.of(
                        AccountForm.Field.NAME, Problem.TOO_LONG,
                        AccountForm.Field.EMAIL, Problem.BAD_EMAIL),
                AccountForm.profile("a".repeat(61), "sara example.org"));
    }

    @Test
    public void newPasswordNeedsTheCurrentOne() {
        assertEquals(
                Map.of(
                        AccountForm.Field.CURRENT_PASSWORD, Problem.REQUIRED,
                        AccountForm.Field.PASSWORD, Problem.REQUIRED),
                AccountForm.password(chars(""), chars(""), chars("")));
    }

    /** AC-010-2. */
    @Test
    public void khatmaReportsEachInvalidField() {
        assertEquals(
                Map.of(
                        KhatmaForm.Field.NAME, Problem.REQUIRED,
                        KhatmaForm.Field.GROUP, Problem.NO_GROUP,
                        KhatmaForm.Field.NIGHTS, Problem.BAD_NIGHTS,
                        KhatmaForm.Field.RAKAAT, Problem.BAD_RAKAAT,
                        KhatmaForm.Field.RANGE, Problem.EMPTY_RANGE),
                KhatmaForm.check(draft("", 31, 7, 100, 100), true, List.of(), 0));
        assertEquals(
                Map.of(), KhatmaForm.check(draft("Ramadan", 30, 40, 0, 6214), false, List.of(), 0));
        assertEquals(
                Map.of(
                        KhatmaForm.Field.NIGHTS, Problem.BAD_NIGHTS,
                        KhatmaForm.Field.RAKAAT, Problem.BAD_RAKAAT),
                KhatmaForm.check(draft("Ramadan", 0, 42, 0, 6214), false, List.of(), 0));
    }

    /** FR-010: a daily khatma lasts a year at most and has no rak'at. */
    @Test
    public void aDailyKhatmaHasItsOwnLimits() {
        assertEquals(Map.of(), KhatmaForm.check(daily(366, 1), false, List.of(), 0));
        assertEquals(Map.of(), KhatmaForm.check(daily(1, 1), false, List.of(), 0));
        assertEquals(
                Map.of(
                        KhatmaForm.Field.NIGHTS, Problem.BAD_NIGHTS,
                        KhatmaForm.Field.RAKAAT, Problem.BAD_RAKAAT),
                KhatmaForm.check(daily(367, 8), false, List.of(), 0));
    }

    /** FR-013: the 30th night is a reserve, and must not block a change of name. */
    @Test
    public void aReserveNightDoesNotBlockTheForm() {
        List<NightLog> reserve = List.of(new NightLog(30, 0, 250, null));
        assertEquals(
                Map.of(), KhatmaForm.check(draft("New name", 29, 8, 0, 250), false, reserve, 29));
        assertEquals(
                Map.of(KhatmaForm.Field.NIGHTS, Problem.NIGHTS_ALREADY_RECITED),
                KhatmaForm.check(draft("New name", 28, 8, 0, 250), false, reserve, 29));
    }

    /** FR-013. */
    @Test
    public void editingKeepsTheNightsAlreadyRecited() {
        assertEquals(
                Map.of(
                        KhatmaForm.Field.NIGHTS, Problem.NIGHTS_ALREADY_RECITED,
                        KhatmaForm.Field.RANGE, Problem.RANGE_ALREADY_RECITED),
                KhatmaForm.check(draft("Ramadan", 2, 8, 0, 249), false, TWO_NIGHTS, 3));
        assertEquals(
                Map.of(), KhatmaForm.check(draft("Ramadan", 3, 8, 0, 250), false, TWO_NIGHTS, 3));
    }

    @Test
    public void readsBothKindsOfDigits() {
        assertEquals(29, KhatmaForm.number(" 29 "));
        assertEquals(29, KhatmaForm.number("٢٩"));
        assertEquals(-1, KhatmaForm.number("2.5"));
        assertEquals(-1, KhatmaForm.number(""));
    }

    /** FR-015. */
    @Test
    public void aNightStaysBetweenItsNeighbours() {
        Khatma khatma =
                new Khatma(
                        1,
                        "Ramadan",
                        KhatmaKind.TARAWIH,
                        0,
                        null,
                        true,
                        LocalDate.of(2027, 2, 7),
                        29,
                        8,
                        0,
                        6214,
                        Khatma.Status.ACTIVE,
                        "",
                        250);
        assertEquals(new NightForm(0, 250), NightForm.of(khatma, TWO_NIGHTS, 1));
        assertEquals(new NightForm(100, 250), NightForm.of(khatma, TWO_NIGHTS, 2));
        assertEquals(new NightForm(100, 6214), NightForm.of(khatma, TWO_NIGHTS, 3));
        NightForm fourth = NightForm.of(khatma, TWO_NIGHTS, 4);
        assertEquals(new NightForm(250, 6214), fourth);
        assertEquals(Problem.BAD_VERSE, fourth.checkEnd(-1));
        assertEquals(Problem.BEFORE_NIGHT_START, fourth.checkEnd(249));
        assertEquals(Problem.AFTER_LIMIT, new NightForm(0, 250).checkEnd(251));
        assertNull(fourth.checkEnd(250));
    }

    @Test
    public void minutesAreOptional() {
        assertNull(NightForm.checkMinutes(" "));
        assertNull(NightForm.checkMinutes("45"));
        assertEquals(Problem.BAD_MINUTES, NightForm.checkMinutes("-3"));
        assertEquals(Problem.BAD_MINUTES, NightForm.checkMinutes("601"));
    }

    private static KhatmaDraft daily(int days, int rakaat) {
        LocalDate start = LocalDate.of(2027, 5, 1);
        return new KhatmaDraft("Mine", KhatmaKind.DAILY, 0, start, days, rakaat, 0, 6214, "");
    }

    private static KhatmaDraft draft(String name, int nights, int rakaat, int start, int target) {
        return new KhatmaDraft(
                name,
                KhatmaKind.TARAWIH,
                0,
                LocalDate.of(2027, 2, 7),
                nights,
                rakaat,
                start,
                target,
                "");
    }

    private static char[] chars(String text) {
        return text.toCharArray();
    }
}
