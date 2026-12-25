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
            verses.add(Letters.of(texts.getString(i)));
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
            boolean found = follower.hear(step.getString("heard"), step.getBoolean("pause"), now);
            assertEquals("at " + now, step.getBoolean("found"), found);
            assertEquals("at " + now, step.getInt("position"), follower.position());
            assertEquals("at " + now, step.getInt("verse"), follower.verse());
            assertEquals("at " + now, step.getInt("place"), follower.place());
            assertEquals("at " + now, step.getBoolean("looking"), follower.isLooking());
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
            assertEquals(level.getBoolean(1), pause.isPause());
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
    }
}
