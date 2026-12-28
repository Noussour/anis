package io.github.noussour.anis.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.SharedFiles;
import io.github.noussour.anis.domain.Khatma;
import io.github.noussour.anis.domain.KhatmaDraft;
import io.github.noussour.anis.domain.KhatmaKind;
import io.github.noussour.anis.domain.Mushaf;
import io.github.noussour.anis.domain.Night;
import io.github.noussour.anis.domain.NightLog;
import io.github.noussour.anis.domain.Planner;
import io.github.noussour.anis.domain.Schedule;
import io.github.noussour.anis.domain.School;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Replays the khatmas of shared/fixtures/stories.json on a real database, one day after the other.
 * The stories are written in shared/reference/stories.py.
 */
@RunWith(AndroidJUnit4.class)
public class StoriesTest {
    private UserDatabase database;
    private AccountRepository accounts;
    private GroupRepository groups;
    private KhatmaRepository khatmas;
    private Planner planner;

    @Before
    public void setUp() throws Exception {
        database = new UserDatabase(ApplicationProvider.getApplicationContext());
        accounts = new AccountRepository(database);
        groups = new GroupRepository(database);
        khatmas = new KhatmaRepository(database);
        JSONObject index = new JSONObject(SharedFiles.text("spec/warsh-index.json"));
        planner =
                new Planner(
                        new Mushaf(
                                SharedFiles.integers(index.getJSONArray("lettersUntil")),
                                SharedFiles.integers(index.getJSONArray("surahEnds")),
                                SharedFiles.integers(index.getJSONArray("divisionEnds"))));
    }

    @After
    public void tearDown() {
        database.close();
    }

    /** FR-012, FR-013, FR-015, AC-015-1, AC-016-1, FR-017. */
    @Test
    public void everyStoryGoesAsInTheReference() throws Exception {
        JSONArray stories = new JSONArray(SharedFiles.text("fixtures/stories.json"));
        assertTrue(stories.length() > 0);
        for (int i = 0; i < stories.length(); i++) {
            replay(stories.getJSONObject(i), i);
        }
    }

    private void replay(JSONObject story, int number) throws Exception {
        Map<String, Long> people = new LinkedHashMap<>();
        JSONArray names = story.getJSONArray("people");
        for (int i = 0; i < names.length(); i++) {
            String name = names.getString(i);
            String email = name + number + "@example.org";
            char[] password = "ramadan-2027".toCharArray();
            people.put(name, accounts.signUp(name, email, password, "16", School.MALIKI));
        }
        long owner = people.get(names.getString(0));
        long group = names.length() == 1 ? 0 : groups.create(owner, "Family");
        for (int i = 1; i < names.length(); i++) {
            groups.add(owner, group, names.getString(i) + number + "@example.org");
        }
        long id =
                khatmas.create(
                        owner,
                        new KhatmaDraft(
                                story.getString("name"),
                                KhatmaKind.valueOf(story.getString("kind")),
                                group,
                                LocalDate.parse(story.getString("firstEvening")),
                                story.getInt("nights"),
                                story.getInt("rakaat"),
                                story.getInt("start"),
                                story.getInt("target"),
                                ""));

        JSONArray steps = story.getJSONArray("steps");
        for (int i = 0; i < steps.length(); i++) {
            JSONObject step = steps.getJSONObject(i);
            String moment = story.getString("name") + ", " + step.getString("now") + ", step " + i;
            long person = people.get(step.getString("person"));
            Map<Long, List<NightLog>> before = logs(people, id);
            act(step, owner, person, id);
            checkThatTheOtherNightsStay(moment, step, person, before, logs(people, id));
            check(moment, step, person, id);
        }
        for (String name : people.keySet()) {
            List<List<Integer>> actual = new ArrayList<>();
            for (NightLog log : khatmas.logs(people.get(name), id)) {
                actual.add(List.of(log.night(), log.start(), log.end()));
            }
            JSONArray expected = story.getJSONObject("logs").getJSONArray(name);
            assertEquals(story.getString("name"), expected, new JSONArray(nested(actual)));
        }
    }

    private void act(JSONObject step, long owner, long person, long id) throws Exception {
        if (step.has("log")) {
            JSONArray log = step.getJSONArray("log");
            khatmas.logNight(person, id, log.getInt(0), log.getInt(1), null, List.of());
        } else if (step.has("pause")) {
            khatmas.setPaused(owner, id, step.getBoolean("pause"));
        } else if (step.has("edit")) {
            JSONObject edit = step.getJSONObject("edit");
            Khatma old = khatmas.find(owner, id);
            khatmas.update(
                    owner,
                    id,
                    new KhatmaDraft(
                            old.name(),
                            old.kind(),
                            old.groupId(),
                            LocalDate.parse(
                                    edit.optString("firstEvening", old.firstEvening().toString())),
                            edit.optInt("nights", old.nights()),
                            edit.optInt("rakaat", old.rakaat()),
                            old.start(),
                            old.target(),
                            old.note()));
        }
    }

    private void check(String moment, JSONObject step, long person, long id) throws Exception {
        JSONObject then = step.getJSONObject("then");
        Khatma khatma = khatmas.find(person, id);
        LocalDateTime now = LocalDateTime.parse(step.getString("now"));
        int today = Schedule.nightNumber(khatma.kind(), khatma.firstEvening(), now);
        List<NightLog> logs = khatmas.logs(person, id);
        Schedule schedule = Schedule.of(planner, khatma, logs, today);

        assertEquals(moment, then.getString("status"), khatma.status().name());
        assertEquals(moment, then.getInt("position"), khatma.position());
        assertEquals(moment, then.getInt("position"), schedule.position());
        assertEquals(moment, then.optInt("next", 0), schedule.next());
        assertEquals(moment, then.getInt("nightsLeft"), schedule.nightsLeft());
        assertEquals(moment, then.getInt("loadChange"), schedule.loadChange());
        assertEquals(moment, then.getString("nights"), summary(schedule));
        List<Integer> tonight = new ArrayList<>();
        if (schedule.nextEntry() != null) {
            tonight.add(schedule.nextEntry().verses().start());
            tonight.addAll(schedule.nextEntry().verses().rakaaEnds());
        }
        assertEquals(moment, then.getJSONArray("tonight"), new JSONArray(tonight));
        boolean open =
                khatma.status() == Khatma.Status.ACTIVE && khatma.position() < khatma.target();
        if (open) {
            assertEquals(moment, khatma, khatmas.current(person));
        } else {
            assertNull(moment, khatmas.current(person));
        }
        checkWhatAlwaysHolds(moment, khatma, logs, schedule);
    }

    /** The rules of docs/planner.md that do not depend on the story. */
    private static void checkWhatAlwaysHolds(
            String moment, Khatma khatma, List<NightLog> logs, Schedule schedule) {
        int position = khatma.start();
        for (NightLog log : logs) {
            assertEquals(moment + ": recited nights touch each other", position, log.start());
            assertTrue(moment, log.end() >= position);
            position = log.end();
        }
        for (Schedule.Entry entry : schedule.nights()) {
            boolean planned =
                    entry.state() == Schedule.State.NEXT || entry.state() == Schedule.State.LATER;
            if (planned) {
                Night night = entry.verses();
                assertEquals(moment + ": planned nights touch each other", position, night.start());
                assertEquals(moment, khatma.rakaat(), night.rakaaEnds().size());
                for (int end : night.rakaaEnds()) {
                    assertTrue(moment + ": rak'at are in order", end >= position);
                    position = end;
                }
                assertEquals(moment + ": the last rak'a ends the night", position, night.end());
            }
        }
        if (schedule.next() != 0) {
            assertEquals(moment + ": the plan ends at the target", khatma.target(), position);
        }
    }

    /** A step changes at most the night it names, and the start of the recited night after it. */
    private static void checkThatTheOtherNightsStay(
            String moment,
            JSONObject step,
            long person,
            Map<Long, List<NightLog>> before,
            Map<Long, List<NightLog>> after)
            throws Exception {
        int changed = step.has("log") ? step.getJSONArray("log").getInt(0) : 0;
        for (long user : before.keySet()) {
            boolean mayChange = changed > 0 && user == person;
            boolean isFollowing = true;
            List<NightLog> expected = new ArrayList<>();
            for (NightLog old : before.get(user)) {
                if (mayChange && old.night() == changed) {
                    continue;
                }
                if (mayChange && old.night() > changed && isFollowing) {
                    isFollowing = false;
                    int start = step.getJSONArray("log").getInt(1);
                    expected.add(new NightLog(old.night(), start, old.end(), old.minutes()));
                } else {
                    expected.add(old);
                }
            }
            List<NightLog> actual = new ArrayList<>(after.get(user));
            if (mayChange) {
                actual.removeIf(log -> log.night() == changed);
            }
            assertEquals(moment + ": the other nights stay", expected, actual);
        }
    }

    private Map<Long, List<NightLog>> logs(Map<String, Long> people, long id) {
        Map<Long, List<NightLog>> logs = new LinkedHashMap<>();
        for (long person : people.values()) {
            logs.put(person, khatmas.logs(person, id));
        }
        return logs;
    }

    /** For example "3R 1M 1N 25L": three nights recited, one missed, the next one, then 25. */
    private static String summary(Schedule schedule) {
        StringBuilder text = new StringBuilder();
        int same = 0;
        for (int i = 0; i < schedule.nights().size(); i++) {
            Schedule.State state = schedule.nights().get(i).state();
            same++;
            boolean last = i == schedule.nights().size() - 1;
            if (last || schedule.nights().get(i + 1).state() != state) {
                text.append(text.length() == 0 ? "" : " ")
                        .append(same)
                        .append(state.name().charAt(0));
                same = 0;
            }
        }
        return text.toString();
    }

    private static List<JSONArray> nested(List<List<Integer>> rows) {
        List<JSONArray> result = new ArrayList<>();
        for (List<Integer> row : rows) {
            result.add(new JSONArray(row));
        }
        return result;
    }
}
