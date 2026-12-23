package io.github.noussour.anis.domain;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import io.github.noussour.anis.SharedFiles;
import java.math.BigInteger;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

public class SharedCasesTest {
    @Test
    public void normalizesSearchText() throws Exception {
        JSONArray cases = new JSONArray(SharedFiles.text("fixtures/search.json"));
        for (int i = 0; i < cases.length(); i++) {
            JSONObject expected = cases.getJSONObject(i);
            assertEquals(
                    expected.getString("output"),
                    SearchText.normalize(expected.getString("input")));
        }
    }

    @Test
    public void pointsToTheKaaba() throws Exception {
        JSONObject fixture = new JSONObject(SharedFiles.text("fixtures/qibla.json"));
        JSONArray cases = fixture.getJSONArray("cases");
        for (int i = 0; i < cases.length(); i++) {
            JSONObject city = cases.getJSONObject(i);
            assertEquals(
                    city.getString("city"),
                    city.getDouble("trueBearing"),
                    Qibla.trueBearing(city.getDouble("latitude"), city.getDouble("longitude")),
                    fixture.getDouble("toleranceDegrees"));
        }
    }

    @Test
    public void hashesPasswordsLikeIos() throws Exception {
        JSONObject fixture = new JSONObject(SharedFiles.text("fixtures/password.json"));
        char[] password = fixture.getString("password").toCharArray();
        byte[] salt = bytes(fixture.getString("saltHex"));
        byte[] key = bytes(fixture.getString("keyHex"));
        int iterations = fixture.getInt("iterations");
        assertArrayEquals(key, PasswordHasher.hash(password, salt, iterations));
        assertTrue(PasswordHasher.matches(password, salt, iterations, key));
        assertFalse(PasswordHasher.matches("wrong".toCharArray(), salt, iterations, key));
    }

    private static byte[] bytes(String hex) {
        byte[] result = new byte[hex.length() / 2];
        for (int i = 0; i < result.length; i++) {
            result[i] = new BigInteger(hex.substring(2 * i, 2 * i + 2), 16).byteValue();
        }
        return result;
    }
}
