package io.github.noussour.anis.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import io.github.noussour.anis.SharedFiles;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;

public class PlannerTest {
    private Planner planner;
    private JSONObject fixture;

    @Before
    public void setUp() throws Exception {
        JSONObject index = new JSONObject(SharedFiles.text("spec/warsh-index.json"));
        planner =
                new Planner(
                        new Mushaf(
                                SharedFiles.integers(index.getJSONArray("lettersUntil")),
                                SharedFiles.integers(index.getJSONArray("surahEnds")),
                                SharedFiles.integers(index.getJSONArray("divisionEnds"))));
        fixture = new JSONObject(SharedFiles.text("fixtures/planner.json"));
    }

    @Test
    public void matchesTheReferencePlans() throws Exception {
        JSONArray cases = fixture.getJSONArray("cases");
        for (int i = 0; i < cases.length(); i++) {
            JSONObject expected = cases.getJSONObject(i);
            List<Night> actual =
                    planner.plan(
                            expected.getInt("start"),
                            expected.getInt("target"),
                            expected.getInt("nights"),
                            expected.getInt("rakaat"));
            JSONArray nights = expected.getJSONArray("plan");
            assertEquals(expected.getString("name"), nights.length(), actual.size());
            for (int n = 0; n < nights.length(); n++) {
                JSONObject night = nights.getJSONObject(n);
                List<Integer> rakaat =
                        IntStream.of(SharedFiles.integers(night.getJSONArray("rakaat")))
                                .boxed()
                                .collect(Collectors.toList());
                assertEquals(
                        expected.getString("name") + ", night " + (n + 1),
                        new Night(night.getInt("start"), night.getInt("end"), rakaat),
                        actual.get(n));
            }
        }
    }

    @Test
    public void matchesTheReferenceLoadChanges() throws Exception {
        JSONArray changes = fixture.getJSONArray("loadChanges");
        for (int i = 0; i < changes.length(); i++) {
            JSONObject change = changes.getJSONObject(i);
            assertEquals(
                    change.getInt("percent"),
                    planner.loadChangePercent(
                            change.getInt("start"),
                            change.getInt("target"),
                            change.getInt("nights"),
                            change.getInt("position"),
                            change.getInt("nightsLeft")));
        }
    }

    @Test
    public void refusesAnInvalidRange() {
        assertThrows(IllegalArgumentException.class, () -> planner.plan(5, 4, 1, 8));
        assertThrows(IllegalArgumentException.class, () -> planner.plan(0, 10, 0, 8));
    }
}
