package io.github.noussour.anis.data;

import android.content.Context;
import android.net.Uri;
import io.github.noussour.anis.domain.AdhanVoice;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** The recordings of the adhan. Read once, then kept. */
public final class AdhanVoices {
    private final Context context;
    private List<AdhanVoice> voices;

    public AdhanVoices(Context context) {
        this.context = context.getApplicationContext();
    }

    /** All of them, in the order of the file. */
    public synchronized List<AdhanVoice> all() {
        if (voices == null) {
            voices = read();
        }
        return voices;
    }

    /** What the person chooses from: every voice except the one of Fajr. */
    public List<AdhanVoice> choices() {
        List<AdhanVoice> choices = new ArrayList<>(all());
        choices.removeIf(AdhanVoice::fajr);
        return choices;
    }

    /** The adhan of Fajr has two more phrases, so no other recording can replace it. */
    public AdhanVoice fajr() {
        for (AdhanVoice voice : all()) {
            if (voice.fajr()) {
                return voice;
            }
        }
        throw new IllegalStateException("adhan.json has a voice for Fajr");
    }

    /** The first one when a later version no longer has this voice. */
    public AdhanVoice voice(String id) {
        List<AdhanVoice> choices = choices();
        for (AdhanVoice voice : choices) {
            if (voice.id().equals(id)) {
                return voice;
            }
        }
        return choices.get(0);
    }

    private List<AdhanVoice> read() {
        try {
            JSONArray array =
                    new JSONObject(Assets.text(context, "adhan.json")).getJSONArray("voices");
            List<AdhanVoice> voices = new ArrayList<>(array.length());
            for (int i = 0; i < array.length(); i++) {
                JSONObject voice = array.getJSONObject(i);
                voices.add(
                        new AdhanVoice(
                                voice.getString("id"),
                                voice.getString("ar"),
                                voice.getString("en"),
                                voice.getBoolean("fajr"),
                                voice.getString("licence"),
                                Uri.parse(voice.getString("page")).getHost()));
            }
            return Collections.unmodifiableList(voices);
        } catch (IOException | JSONException e) {
            throw new IllegalStateException("adhan.json is part of the app", e);
        }
    }
}
