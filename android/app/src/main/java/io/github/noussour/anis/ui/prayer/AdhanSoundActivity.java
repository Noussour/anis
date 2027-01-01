package io.github.noussour.anis.ui.prayer;

import static android.provider.Settings.System.DEFAULT_NOTIFICATION_URI;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.content.IntentCompat;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.data.SoundFiles;
import io.github.noussour.anis.databinding.ActivityAdhanSoundBinding;
import io.github.noussour.anis.databinding.ViewAdhanSourcesBinding;
import io.github.noussour.anis.domain.AdhanVoice;
import io.github.noussour.anis.domain.OwnAdhan;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.Words;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * The recording that announces the prayers (FR-067). A touch chooses a voice and plays it, and
 * another touch stops it. The person can add one of their own, and another for Fajr. The last row
 * opens the sounds of the phone.
 */
public class AdhanSoundActivity extends Screen {
    private final List<Row> rows = new ArrayList<>();
    private ActivityAdhanSoundBinding views;
    private ViewAdhanSourcesBinding sources;
    private Rows list;
    private ActivityResultLauncher<Intent> picker;
    private ActivityResultLauncher<String[]> ownPicker;
    private ActivityResultLauncher<String[]> fajrPicker;
    private MediaPlayer player;
    private Uri playing;

    /** One line of the list. {@code sound} is null when a touch opens another screen. */
    private record Row(
            String name, @DrawableRes int icon, @Nullable Uri sound, String id, Runnable touch) {}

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
        ownPicker =
                registerForActivityResult(
                        new ActivityResultContracts.OpenDocument(), file -> add(file, false));
        fajrPicker =
                registerForActivityResult(
                        new ActivityResultContracts.OpenDocument(), file -> add(file, true));
        showSources();
        list = new Rows();
        views.voices.setAdapter(list);
        views.voices.setOnItemClickListener(
                (parent, view, position, id) -> rows.get(position).touch().run());
        showRows();
    }

    @Override
    protected void onStop() {
        super.onStop();
        stop();
    }

    private void showSources() {
        sources = ViewAdhanSourcesBinding.inflate(getLayoutInflater(), views.voices, false);
        sources.addOwn.setOnClickListener(view -> pickFile(ownPicker));
        sources.addFajr.setOnClickListener(view -> pickFile(fajrPicker));
        sources.removeFajr.setOnClickListener(view -> removeFajr());
        sources.ownPart.setVisibility(canAdd() ? View.VISIBLE : View.GONE);
        StringBuilder credits = new StringBuilder(getString(R.string.adhan_voice_credits));
        for (AdhanVoice voice : app.voices().all()) {
            // Names and sites stay as their owners wrote them.
            credits.append("\n\u2066")
                    .append(String.join(", ", voice.english(), voice.year(), voice.site()))
                    .append("\u2069");
        }
        sources.credits.setText(credits);
        views.voices.addFooterView(sources.getRoot(), null, false);
    }

    private void showRows() {
        rows.clear();
        Words words = new Words(this);
        for (AdhanVoice voice : app.voices().all()) {
            Uri sound = Adhan.recording(app, voice);
            rows.add(voiceRow(words.voice(voice), sound, voice.id()));
        }
        OwnAdhan own = app.settings().ownAdhan(false);
        if (own != null) {
            rows.add(voiceRow(own.name(), Uri.parse(own.address()), Settings.OWN));
        }
        rows.add(
                new Row(
                        getString(R.string.adhan_voice_phone),
                        R.drawable.ic_sound,
                        null,
                        null,
                        this::pickPhoneSound));
        list.notifyDataSetChanged();
        OwnAdhan fajr = app.settings().ownAdhan(true);
        sources.fajr.setVisibility(fajr == null ? View.GONE : View.VISIBLE);
        sources.removeFajr.setVisibility(fajr == null ? View.GONE : View.VISIBLE);
        sources.addFajr.setVisibility(fajr == null ? View.VISIBLE : View.GONE);
        sources.fajrWhy.setVisibility(fajr == null ? View.VISIBLE : View.GONE);
        if (fajr != null) {
            sources.fajr.setText(getString(R.string.adhan_voice_fajr, fajr.name()));
            sources.fajr.setOnClickListener(view -> play(Uri.parse(fajr.address())));
        }
        showChoice();
        showPlaying();
    }

    private Row voiceRow(String name, Uri sound, String id) {
        return new Row(
                name,
                R.drawable.ic_play,
                sound,
                id,
                () -> {
                    app.settings().setCallVoice(id);
                    showChoice();
                    play(sound);
                });
    }

    private void showChoice() {
        String voice = app.settings().callVoice();
        int chosen = rows.size() - 1;
        for (int i = 0; voice != null && i < rows.size(); i++) {
            if (voice.equals(rows.get(i).id())) {
                chosen = i;
            }
        }
        boolean known = voice == null || voice.equals(rows.get(chosen).id());
        views.voices.setItemChecked(known ? chosen : 0, true);
    }

    /** Older phones only let an app add a sound with a permission for every file. */
    private static boolean canAdd() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q;
    }

    private void pickFile(ActivityResultLauncher<String[]> picker) {
        stop();
        showChoice();
        try {
            picker.launch(new String[] {"audio/*", "application/ogg"});
        } catch (ActivityNotFoundException e) {
            onFailure(e);
        }
    }

    /** Null when the person chose no file. */
    private void add(@Nullable Uri file, boolean fajr) {
        if (file == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return;
        }
        load(
                () -> {
                    OwnAdhan old = app.settings().ownAdhan(fajr);
                    OwnAdhan own = SoundFiles.add(app, file);
                    app.settings().setOwnAdhan(fajr, own);
                    if (old != null) {
                        SoundFiles.remove(app, old);
                    }
                    return own;
                },
                own -> {
                    if (!fajr) {
                        app.settings().setCallVoice(Settings.OWN);
                    }
                    showRows();
                });
    }

    private void removeFajr() {
        stop();
        OwnAdhan fajr = app.settings().ownAdhan(true);
        app.settings().setOwnAdhan(true, null);
        showRows();
        load(
                () -> {
                    SoundFiles.remove(app, fajr);
                    return fajr;
                },
                removed -> {});
    }

    @Override
    protected void onFailure(Exception e) {
        if (!(e instanceof IOException)) {
            super.onFailure(e);
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setMessage(R.string.adhan_own_refused)
                .setPositiveButton(R.string.close, null)
                .show();
    }

    /** Starts this recording, or stops it when it is the one that plays. */
    private void play(Uri sound) {
        boolean again = sound.equals(playing);
        stop();
        if (again) {
            return;
        }
        player =
                MediaPlayer.create(
                        this,
                        sound,
                        null,
                        new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build(),
                        AudioManager.AUDIO_SESSION_ID_GENERATE);
        if (player != null) { // Null when the phone cannot play it now.
            playing = sound;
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
        list.notifyDataSetChanged();
        OwnAdhan fajr = app.settings().ownAdhan(true);
        boolean heard = fajr != null && Uri.parse(fajr.address()).equals(playing);
        sources.fajr.setIconResource(heard ? R.drawable.ic_pause : R.drawable.ic_play);
    }

    /** The list of the phone, where the person can also add a recording of their own. */
    private void pickPhoneSound() {
        stop();
        int kinds =
                RingtoneManager.TYPE_NOTIFICATION
                        | RingtoneManager.TYPE_ALARM
                        | RingtoneManager.TYPE_RINGTONE;
        Uri usual = DEFAULT_NOTIFICATION_URI;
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
        boolean usual = chosen == null || chosen.equals(DEFAULT_NOTIFICATION_URI);
        app.settings().setCallSound(usual ? "" : chosen.toString());
    }

    /** Names with a circle before them, and after them a sign that says what a touch does. */
    private final class Rows extends ArrayAdapter<Row> {
        Rows() {
            super(AdhanSoundActivity.this, R.layout.item_voice, rows);
        }

        @NonNull
        @Override
        public View getView(int position, View old, @NonNull ViewGroup parent) {
            TextView view = (TextView) super.getView(position, old, parent);
            Row row = rows.get(position);
            boolean heard = row.sound() != null && row.sound().equals(playing);
            view.setText(row.name());
            Drawable circle = view.getCompoundDrawablesRelative()[0];
            view.setCompoundDrawablesRelativeWithIntrinsicBounds(
                    circle,
                    null,
                    AppCompatResources.getDrawable(
                            getContext(), heard ? R.drawable.ic_pause : row.icon()),
                    null);
            return view;
        }
    }
}
