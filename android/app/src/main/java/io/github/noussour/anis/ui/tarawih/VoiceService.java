package io.github.noussour.anis.ui.tarawih;

import android.Manifest;
import android.app.Service;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Binder;
import android.os.IBinder;
import android.util.Log;
import androidx.core.content.ContextCompat;
import io.github.noussour.anis.domain.VoiceActivity;

/**
 * Listens while the tarawih screen is bound to it, and only answers "is a voice heard". Each piece
 * of sound is measured and forgotten: nothing is written or sent. The work runs on its own thread,
 * because a service runs on the main one.
 */
public class VoiceService extends Service {
    private static final int RATE = 16_000;
    private static final int FRAME = RATE * VoiceActivity.FRAME_MILLIS / 1000;

    private final Ear ear = new Ear();
    private volatile boolean listening;
    private volatile boolean works;
    private volatile boolean voice;

    /** What the screen sees of the service. */
    public final class Ear extends Binder {
        /** False when the microphone is refused, missing or taken by a call. */
        boolean works() {
            return works;
        }

        boolean hearsVoice() {
            return voice;
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        if (!listening) {
            listening = true;
            new Thread(this::listen, "voice").start();
        }
        return ear;
    }

    @Override
    public boolean onUnbind(Intent intent) {
        listening = false;
        return false;
    }

    @Override
    public void onDestroy() {
        listening = false;
        super.onDestroy();
    }

    private void listen() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        int smallest =
                AudioRecord.getMinBufferSize(
                        RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        if (smallest <= 0) {
            return;
        }
        AudioRecord microphone =
                new AudioRecord(
                        // Without the automatic volume, which would make a quiet room loud.
                        MediaRecorder.AudioSource.VOICE_RECOGNITION,
                        RATE,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        Math.max(smallest, FRAME * 4));
        try {
            measure(microphone);
        } catch (IllegalStateException e) {
            Log.w("VoiceService", "the microphone did not start");
        } finally {
            works = false;
            voice = false;
            microphone.release();
        }
    }

    private void measure(AudioRecord microphone) {
        microphone.startRecording();
        VoiceActivity activity = new VoiceActivity();
        short[] samples = new short[FRAME];
        while (listening) {
            int count = microphone.read(samples, 0, FRAME);
            if (count <= 0) {
                return;
            }
            works = true;
            voice = activity.add(VoiceActivity.decibels(samples, count));
        }
        microphone.stop();
    }
}
