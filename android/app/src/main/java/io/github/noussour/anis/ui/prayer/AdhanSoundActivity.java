package io.github.noussour.anis.ui.prayer;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.content.IntentCompat;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ActivityAdhanSoundBinding;
import io.github.noussour.anis.databinding.ViewAdhanSourcesBinding;
import io.github.noussour.anis.domain.AdhanVoice;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.Words;
import java.util.ArrayList;
import java.util.List;

/**
 * The recording that announces the prayers (FR-067). A touch chooses a voice and plays it, and
 * another touch stops it. The last row opens the sounds of the phone.
 */
public class AdhanSoundActivity extends Screen {
    private ActivityAdhanSoundBinding views;
    private ViewAdhanSourcesBinding sources;
    private List<AdhanVoice> voices;
    private ArrayAdapter<String> rows;
    private ActivityResultLauncher<Intent> picker;
    private MediaPlayer player;
    private AdhanVoice playing;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityAdhanSoundBinding.inflate(getLayoutInflater());
        show(views.getRoot(), views.toolbar);
        picker =
                registerForActivityResult(
                        new ActivityResultContracts.StartActivityForResult(),
                        result -> {
                            if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                                onPhoneSound(result.getData());
                            }
                            showChoice();
                        });
        Words words = new Words(this);
        voices = app.voices().choices();
        List<String> names = new ArrayList<>();
        voices.forEach(voice -> names.add(words.voice(voice)));
        names.add(getString(R.string.adhan_voice_phone));
        rows = new Rows(names);
        showSources(words);
        views.voices.setAdapter(rows);
        views.voices.setOnItemClickListener((list, row, position, id) -> choose(position));
        showChoice();
    }

    @Override
    protected void onStop() {
        super.onStop();
        stop();
    }

    private void showSources(Words words) {
        sources = ViewAdhanSourcesBinding.inflate(getLayoutInflater(), views.voices, false);
        AdhanVoice fajr = app.voices().fajr();
        sources.fajr.setText(getString(R.string.adhan_voice_fajr, words.voice(fajr)));
        sources.fajr.setOnClickListener(view -> play(fajr));
        StringBuilder credits = new StringBuilder(getString(R.string.adhan_voice_credits));
        for (AdhanVoice voice : app.voices().all()) {
            // Names, sites and licences stay as their owners wrote them.
            credits.append("\n\u2066")
                    .append(String.join(", ", voice.english(), voice.licence(), voice.site()))
                    .append("\u2069");
        }
        sources.credits.setText(credits);
        views.voices.addFooterView(sources.getRoot(), null, false);
    }

    private void choose(int position) {
        if (position == voices.size()) {
            stop();
            pickPhoneSound();
            return;
        }
        AdhanVoice voice = voices.get(position);
        app.settings().setCallVoice(voice.id());
        showChoice();
        play(voice);
    }

    private void showChoice() {
        String voice = app.settings().callVoice();
        int chosen = voice == null ? voices.size() : voices.indexOf(app.voices().voice(voice));
        views.voices.setItemChecked(chosen, true);
    }

    /** Starts this voice, or stops it when it is the one that plays. */
    private void play(AdhanVoice voice) {
        boolean again = voice.equals(playing);
        stop();
        if (again) {
            return;
        }
        player =
                MediaPlayer.create(
                        this,
                        Adhan.recording(app, voice),
                        null,
                        new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build(),
                        AudioManager.AUDIO_SESSION_ID_GENERATE);
        if (player != null) { // Null when the phone cannot play it now.
            playing = voice;
            player.setOnCompletionListener(ended -> stop());
            player.start();
        }
        showPlaying();
    }

    private void stop() {
        if (player != null) {
            player.release();
            player = null;
        }
        playing = null;
        showPlaying();
    }

    private void showPlaying() {
        rows.notifyDataSetChanged();
        sources.fajr.setIconResource(icon(app.voices().fajr()));
    }

    @DrawableRes
    private int icon(AdhanVoice voice) {
        return voice.equals(playing) ? R.drawable.ic_pause : R.drawable.ic_play;
    }

    /** The list of the phone, where the person can also add a recording of their own. */
    private void pickPhoneSound() {
        int kinds =
                RingtoneManager.TYPE_NOTIFICATION
                        | RingtoneManager.TYPE_ALARM
                        | RingtoneManager.TYPE_RINGTONE;
        Uri usual = Settings.System.DEFAULT_NOTIFICATION_URI;
        String chosen = app.settings().callSound();
        Intent pick =
                new Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, kinds)
                        .putExtra(
                                RingtoneManager.EXTRA_RINGTONE_TITLE,
                                getString(R.string.adhan_sound_title))
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, usual)
                        .putExtra(
                                RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                                chosen.isEmpty() ? usual : Uri.parse(chosen));
        try {
            picker.launch(pick);
        } catch (ActivityNotFoundException e) {
            showChoice();
            onFailure(e); // A few phones have no such list.
        }
    }

    private void onPhoneSound(Intent data) {
        Uri chosen =
                IntentCompat.getParcelableExtra(
                        data, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri.class);
        boolean usual = chosen == null || chosen.equals(Settings.System.DEFAULT_NOTIFICATION_URI);
        app.settings().setCallSound(usual ? "" : chosen.toString());
    }

    /** Names with a circle before them, and after them a sign that plays or stops. */
    private final class Rows extends ArrayAdapter<String> {
        Rows(List<String> names) {
            super(AdhanSoundActivity.this, R.layout.item_voice, names);
        }

        @NonNull
        @Override
        public View getView(int position, View old, @NonNull ViewGroup parent) {
            TextView row = (TextView) super.getView(position, old, parent);
            int sign = position < voices.size() ? icon(voices.get(position)) : R.drawable.ic_sound;
            Drawable circle = row.getCompoundDrawablesRelative()[0];
            row.setCompoundDrawablesRelativeWithIntrinsicBounds(
                    circle, null, AppCompatResources.getDrawable(getContext(), sign), null);
            return row;
        }
    }
}
