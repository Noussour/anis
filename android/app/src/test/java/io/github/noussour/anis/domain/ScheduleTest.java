package io.github.noussour.anis.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import io.github.noussour.anis.SharedFiles;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

public class ScheduleTest {
    /** AC-016-1. */
    @Test
    public void matchesTheReferenceSchedules() throws Exception {
        JSONObject index = new JSONObject(SharedFiles.text("spec/warsh-index.json"));
        Planner planner =
                new Planner(
                        new Mushaf(
                                SharedFiles.integers(index.getJSONArray("lettersUntil")),
                                SharedFiles.integers(index.getJSONArray("surahEnds")),
                                SharedFiles.integers(index.getJSONArray("divisionEnds"))));
        JSONArray cases =
                new JSONObject(SharedFiles.text("fixtures/schedule.json")).getJSONArray("cases");
        for (int i = 0; i < cases.length(); i++) {
            JSONObject input = cases.getJSONObject(i);
            String name = input.getString("name");
            List<NightLog> logs = new ArrayList<>();
            for (int l = 0; l < input.getJSONArray("logs").length(); l++) {
                JSONArray log = input.getJSONArray("logs").getJSONArray(l);
                logs.add(new NightLog(log.getInt(0), log.getInt(1), log.getInt(2), null));
            }
            Schedule actual = Schedule.of(planner, khatma(input), logs, input.getInt("today"));

            JSONObject expected = input.getJSONObject("expected");
            assertEquals(name, expected.getInt("position"), actual.position());
            assertEquals(name, expected.optInt("next", 0), actual.next());
            assertEquals(name, expected.getInt("nightsLeft"), actual.nightsLeft());
            assertEquals(name, expected.getInt("loadChange"), actual.loadChange());
            JSONArray nights = expected.getJSONArray("nights");
            assertEquals(name, nights.length(), actual.nights().size());
            for (int n = 0; n < nights.length(); n++) {
                JSONObject night = nights.getJSONObject(n);
                Schedule.Entry entry = actual.nights().get(n);
                assertEquals(name, night.getInt("night"), entry.night());
                assertEquals(name, night.getString("state"), entry.state().name());
                if (night.isNull("start")) {
                    assertNull(name, entry.verses());
                    continue;
                }
                List<Integer> rakaat = new ArrayList<>();
                for (int end : SharedFiles.integers(night.getJSONArray("rakaat"))) {
                    rakaat.add(end);
                }
                assertEquals(
                        name,
                        new Night(night.getInt("start"), night.getInt("end"), rakaat),
                        entry.verses());
            }
        }
    }

    @Test
    public void aNightLastsUntilNoonAndADayUntilMidnight() throws Exception {
        JSONArray cases =
                new JSONObject(SharedFiles.text("fixtures/schedule.json"))
                        .getJSONArray("nightNumbers");
        for (int i = 0; i < cases.length(); i++) {
            JSONObject expected = cases.getJSONObject(i);
            assertEquals(
                    expected.getString("now"),
                    expected.getInt("night"),
                    Schedule.nightNumber(
                            KhatmaKind.valueOf(expected.getString("kind")),
                            LocalDate.parse(expected.getString("firstEvening")),
                            LocalDateTime.parse(expected.getString("now"))));
        }
    }

    /** A person who travels: the clock of the place decides. */
    @Test
    public void todayFollowsTheClockOfThePlace() throws Exception {
        JSONArray cases =
                new JSONObject(SharedFiles.text("fixtures/schedule.json")).getJSONArray("travels");
        for (int i = 0; i < cases.length(); i++) {
            JSONObject expected = cases.getJSONObject(i);
            ZoneOffset place = ZoneOffset.ofTotalSeconds(expected.getInt("minutesFromUtc") * 60);
            Clock clock = Clock.fixed(Instant.parse(expected.getString("instant")), place);
            assertEquals(
                    place.toString(),
                    expected.getInt("night"),
                    Schedule.nightNumber(
                            KhatmaKind.valueOf(expected.getString("kind")),
                            LocalDate.parse(expected.getString("firstEvening")),
                            LocalDateTime.now(clock)));
        }
    }

    /** FR-010: tarawih is only proposed in Sha'ban and in Ramadan. */
    @Test
    public void proposesTheKindOfTheSeason() throws Exception {
        JSONArray cases =
                new JSONObject(SharedFiles.text("fixtures/schedule.json"))
                        .getJSONArray("usualKinds");
        for (int i = 0; i < cases.length(); i++) {
            JSONObject expected = cases.getJSONObject(i);
            String date = expected.getString("date");
            assertEquals(
                    date,
                    KhatmaKind.valueOf(expected.getString("kind")),
                    KhatmaKind.usualOn(LocalDate.parse(date)));
        }
    }

    private static Khatma khatma(JSONObject input) throws Exception {
        return new Khatma(
                1,
                "test",
                KhatmaKind.valueOf(input.getString("kind")),
                0,
                null,
                true,
                LocalDate.of(2027, 2, 7),
                input.getInt("nights"),
                input.getInt("rakaat"),
                input.getInt("start"),
                input.getInt("target"),
                Khatma.Status.ACTIVE,
                "",
                input.getInt("start"));
    }
}
