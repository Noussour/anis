package io.github.noussour.anis.ui.voice;

import android.Manifest;
import android.app.Service;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Binder;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import com.k2fsa.sherpa.onnx.OfflineRecognizer;
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig;
import com.k2fsa.sherpa.onnx.OfflineRecognizerResult;
import com.k2fsa.sherpa.onnx.OfflineStream;
import io.github.noussour.anis.domain.PrayerFollower;
import java.util.function.Consumer;

/**
 * Follows the voice while a screen with the text is bound to it (FR-043 and FR-054). The model runs
 * on the phone, and the sound stays in memory for 4 seconds: nothing is written or sent. The work
 * runs on its own thread, because a service runs on the main one.
 */
public class VoiceService extends Service {
    /** Two seconds of sound wait here while the model works. */
    private static final int BYTES_KEPT = 2 * VoiceFollower.RATE * Float.BYTES;

    /** A piece that comes faster was already waiting, so the model is late. */
    private static final int WAITING_MILLIS = 10;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Ear ear = new Here();
    private volatile boolean listening;
    @Nullable private volatile VoiceFollower follower;

    /** What a screen sees of the service. Moving and looking work as soon as it listens. */
    public interface Ear extends IBinder {
        /**
         * {@code screen} gets an answer each half second on the main thread, and null when the
         * microphone is refused, missing or taken by a call.
         */
        void listen(PrayerFollower expected, Consumer<VoiceFollower.Answer> screen);

        /** The person is at this letter. */
        void move(int place);

        /** The person starts anywhere, probably between these letters. */
        void look(int from, int until);
    }

    private final class Here extends Binder implements Ear {
        @Override
        public void listen(PrayerFollower expected, Consumer<VoiceFollower.Answer> screen) {
            if (!listening) {
                listening = true;
                VoiceFollower made = new VoiceFollower(expected);
                follower = made;
                new Thread(() -> work(made, screen), "voice").start();
            }
        }

        @Override
        public void move(int place) {
            VoiceFollower current = follower;
            if (current != null) {
                current.move(place);
            }
        }

        @Override
        public void look(int from, int until) {
            VoiceFollower current = follower;
            if (current != null) {
                current.look(from, until);
            }
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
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

    private void work(VoiceFollower made, Consumer<VoiceFollower.Answer> screen) {
        AudioRecord microphone = microphone();
        OfflineRecognizer model = null;
        try {
            if (microphone != null) {
                model = new OfflineRecognizer(getAssets(), config());
                listen(microphone, writer(model), made, screen);
            }
        } catch (IllegalStateException | IllegalArgumentException e) {
            Log.w("VoiceService", "the voice cannot be followed");
        } finally {
            follower = null;
            if (microphone != null) {
                microphone.release();
            }
            if (model != null) {
                model.release();
            }
            main.post(() -> screen.accept(null));
        }
    }

    private static OfflineRecognizerConfig config() {
        OfflineRecognizerConfig config = new OfflineRecognizerConfig();
        config.getModelConfig().getZipformerCtc().setModel("voice.onnx");
        config.getModelConfig().setTokens("voice-tokens.txt");
        config.getModelConfig().setNumThreads(2);
        return config;
    }

    private static VoiceFollower.Recognizer writer(OfflineRecognizer model) {
        return sound -> {
            OfflineStream stream = model.createStream();
            try {
                stream.acceptWaveform(sound, VoiceFollower.RATE);
                model.decode(stream);
                OfflineRecognizerResult result = model.getResult(stream);
                return new VoiceFollower.Written(result.getTokens(), result.getTimestamps());
            } finally {
                stream.release();
            }
        };
    }

    @Nullable
    private AudioRecord microphone() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            return null;
        }
        int smallest =
                AudioRecord.getMinBufferSize(
                        VoiceFollower.RATE,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_FLOAT);
        if (smallest <= 0) {
            return null;
        }
        return new AudioRecord(
                // Without the automatic volume, which would make a quiet room loud.
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                VoiceFollower.RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_FLOAT,
                Math.max(smallest, BYTES_KEPT));
    }

    private void listen(
            AudioRecord microphone,
            VoiceFollower.Recognizer writer,
            VoiceFollower made,
            Consumer<VoiceFollower.Answer> screen) {
        microphone.startRecording();
        while (listening) {
            float[] piece = new float[VoiceFollower.PIECE];
            long start = SystemClock.elapsedRealtime();
            int count = microphone.read(piece, 0, piece.length, AudioRecord.READ_BLOCKING);
            if (count < piece.length) {
                return;
            }
            boolean late = SystemClock.elapsedRealtime() - start < WAITING_MILLIS;
            VoiceFollower.Answer answer = made.add(writer, piece, late);
            if (answer != null) {
                main.post(() -> screen.accept(answer));
            }
        }
        microphone.stop();
    }
}
