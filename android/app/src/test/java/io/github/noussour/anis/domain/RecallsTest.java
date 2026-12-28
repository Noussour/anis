package io.github.noussour.anis.domain;

import static org.junit.Assert.assertEquals;

import io.github.noussour.anis.SharedFiles;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/** FR-058, with the cases of shared/reference/recall.py. */
public class RecallsTest {
    @Test
    public void proposesLikeTheReference() throws Exception {
        JSONObject fixture = new JSONObject(SharedFiles.text("fixtures/recall.json"));
        JSONArray cases = fixture.getJSONArray("cases");
        for (int i = 0; i < cases.length(); i++) {
            JSONObject example = cases.getJSONObject(i);
            Map<Integer, Recall> memory = new HashMap<>();
            JSONArray known = example.getJSONArray("memory");
            for (int j = 0; j < known.length(); j++) {
                JSONArray row = known.getJSONArray(j);
                memory.put(row.getInt(0), new Recall(row.getInt(1), row.getLong(2)));
            }
            assertEquals(
                    "case " + i,
                    numbers(example.getJSONArray("expected")),
                    Recalls.suggest(
                            memory,
                            example.getLong("now"),
                            numbers(example.getJSONArray("shown"))));
        }
        JSONArray rates = fixture.getJSONArray("rates");
        for (int i = 0; i < rates.length(); i++) {
            JSONArray rate = rates.getJSONArray(i);
            Recall recall = new Recall(rate.getInt(0), 0);
            assertEquals(new Recall(rate.getInt(1), 9), recall.rated(true, 9));
            assertEquals(new Recall(rate.getInt(2), 9), recall.rated(false, 9));
        }
    }

    private static List<Integer> numbers(JSONArray array) throws Exception {
        List<Integer> numbers = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            numbers.add(array.getInt(i));
        }
        return numbers;
    }
}
