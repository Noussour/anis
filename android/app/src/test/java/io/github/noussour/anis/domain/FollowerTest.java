package io.github.noussour.anis.domain;

import static org.junit.Assert.assertEquals;

import io.github.noussour.anis.SharedFiles;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;

/** FR-054, with the made-up cases of shared/reference/follower.py. */
public class FollowerTest {
    private JSONObject fixture;

    @Before
    public void setUp() throws Exception {
        fixture = new JSONObject(SharedFiles.text("fixtures/follower.json"));
    }

    @Test
    public void followsLikeTheReference() throws Exception {
        JSONArray cases = fixture.getJSONArray("cases");
        for (int i = 0; i < cases.length(); i++) {
            followsLikeTheReference(cases.getJSONObject(i));
        }
    }

    private static void followsLikeTheReference(JSONObject example) throws Exception {
        List<String> verses = new ArrayList<>();
        JSONArray texts = example.getJSONArray("verses");
        for (int i = 0; i < texts.length(); i++) {
            verses.add(Letters.words(texts.getString(i)));
        }
        Set<Integer> common = new HashSet<>(numbers(example.getJSONArray("common")));
        Follower follower =
                new Follower(
                        new Passage(
                                verses,
                                common,
                                example.getBoolean("searches"),
                                Letters.of(example.getString("opening")),
                                numbers(example.getJSONArray("parts"))));
        JSONArray steps = example.getJSONArray("steps");
        for (int i = 0; i < steps.length(); i++) {
            JSONObject step = steps.getJSONObject(i);
            double now = step.getDouble("now");
            if (step.has("move")) {
                follower.move(step.getInt("move"));
            }
            if (step.has("look")) {
                JSONArray look = step.getJSONArray("look");
                follower.look(look.getInt(0), look.getInt(1));
            }
            boolean found = follower.hear(heard(step), step.getBoolean("pause"), now);
            assertEquals("at " + now, step.getBoolean("found"), found);
            assertEquals("at " + now, step.getInt("position"), follower.position());
            assertEquals("at " + now, step.getInt("verse"), follower.verse());
            assertEquals("at " + now, step.getInt("place"), follower.place());
            assertEquals("at " + now, band(step.getJSONArray("band")), follower.band());
            assertEquals("at " + now, step.getBoolean("looking"), follower.isLooking());
        }
    }

    /** The person recites the proposed verses, or others. */
    @Test
    public void followsAnotherSurahLikeTheReference() throws Exception {
        JSONArray prayers = fixture.getJSONArray("prayers");
        for (int i = 0; i < prayers.length(); i++) {
            JSONObject example = prayers.getJSONObject(i);
            List<String> verses = new ArrayList<>();
            JSONArray texts = example.getJSONArray("whole");
            for (int j = 0; j < texts.length(); j++) {
                verses.add(Letters.words(texts.getString(j)));
            }
            Passage whole =
                    new Passage(verses, new HashSet<>(numbers(example.getJSONArray("common"))));
            List<String> proposed = new ArrayList<>();
            List<Integer> firsts = new ArrayList<>();
            List<Integer> starts = new ArrayList<>();
            JSONArray parts = example.getJSONArray("parts");
            for (int j = 0; j < parts.length(); j++) {
                List<Integer> part = numbers(parts.getJSONArray(j));
                firsts.add(proposed.size());
                starts.add(whole.startOf(part.get(0)));
                proposed.addAll(verses.subList(part.get(0), part.get(1)));
            }
            String opening = Letters.of(example.getString("opening"));
            Passage chosen = new Passage(proposed, Set.of(), false, opening, firsts);
            PrayerFollower follower = new PrayerFollower(chosen, whole, starts);
            JSONArray steps = example.getJSONArray("steps");
            for (int j = 0; j < steps.length(); j++) {
                JSONObject step = steps.getJSONObject(j);
                double now = step.getDouble("now");
                if (step.has("move")) {
                    follower.move(step.getInt("move"));
                }
                boolean found = follower.hear(heard(step), step.getBoolean("pause"), now);
                assertEquals("at " + now, step.getBoolean("found"), found);
                assertEquals("at " + now, step.getBoolean("left"), follower.hasLeft());
                assertEquals("at " + now, step.getInt("position"), follower.position());
                assertEquals("at " + now, step.getInt("place"), follower.place());
                assertEquals("at " + now, band(step.getJSONArray("band")), follower.band());
            }
        }
    }

    private static Transcript.Heard heard(JSONObject step) throws Exception {
        return new Transcript.Heard(step.getString("said"), step.getString("guess"));
    }

    private static Band band(JSONArray numbers) throws Exception {
        return new Band(numbers.getInt(0), numbers.getInt(1));
    }

    /** FR-054: only the words that were recited have the band. */
    @Test
    public void findsTheWordsOfTheBand() throws Exception {
        JSONObject words = fixture.getJSONObject("words");
        JSONArray bands = words.getJSONArray("bands");
        for (int i = 0; i < bands.length(); i++) {
            JSONObject example = bands.getJSONObject(i);
            Band found =
                    band(example.getJSONArray("band"))
                            .in(words.getString("text"), example.getInt("start"));
            JSONArray lit = example.optJSONArray("lit");
            assertEquals("band " + i, lit == null ? null : band(lit), found);
        }
    }

    /** FR-054: the end of a verse that nobody said yet does not count. */
    @Test
    public void countsOnlyTheLettersThatHoldStill() throws Exception {
        Transcript transcript = new Transcript();
        JSONArray windows = fixture.getJSONArray("windows");
        for (int i = 0; i < windows.length(); i++) {
            JSONObject window = windows.getJSONObject(i);
            JSONArray written = window.getJSONArray("written");
            String[] parts = new String[written.length()];
            float[] times = new float[parts.length];
            for (int j = 0; j < parts.length; j++) {
                parts[j] = written.getJSONArray(j).getString(0);
                times[j] = (float) written.getJSONArray(j).getDouble(1);
            }
            Transcript.Heard heard =
                    transcript.add(
                            parts, times, window.getDouble("start"), window.getDouble("now"));
            assertEquals("window " + i, heard(window), heard);
        }
    }

    private static List<Integer> numbers(JSONArray array) throws Exception {
        List<Integer> numbers = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            numbers.add(array.getInt(i));
        }
        return numbers;
    }

    @Test
    public void hearsThePauses() throws Exception {
        Pause pause = new Pause();
        JSONArray levels = fixture.getJSONArray("levels");
        for (int i = 0; i < levels.length(); i++) {
            JSONArray level = levels.getJSONArray(i);
            pause.add(level.getDouble(0));
            assertEquals("pause " + i, level.getBoolean(1), pause.isPause());
            assertEquals("voice " + i, level.getBoolean(2), pause.isVoice());
        }
        float[] samples = new float[10];
        assertEquals(-90, Pause.decibels(samples), 0);
        Arrays.fill(samples, 0.1f);
        assertEquals(-20, Pause.decibels(samples), 0.001);
    }

    @Test
    public void foldsTheLetters() throws Exception {
        JSONObject letters = fixture.getJSONObject("letters");
        assertEquals(letters.getString("output"), Letters.of(letters.getString("input")));
        String spaced = " " + letters.getString("input") + "  \u0661 ";
        assertEquals(letters.getString("words"), Letters.words(spaced));
    }
}
