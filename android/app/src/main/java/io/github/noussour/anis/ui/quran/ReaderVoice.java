package io.github.noussour.anis.ui.quran;

import android.Manifest;
import android.animation.ValueAnimator;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.os.IBinder;
import android.view.MenuItem;
import android.view.View;
import android.widget.AbsListView;
import android.widget.ListView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.Lifecycle;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.MushafIndex;
import io.github.noussour.anis.data.Verse;
import io.github.noussour.anis.databinding.ActivityReaderBinding;
import io.github.noussour.anis.domain.Band;
import io.github.noussour.anis.domain.Letters;
import io.github.noussour.anis.domain.Passage;
import io.github.noussour.anis.domain.PrayerFollower;
import io.github.noussour.anis.ui.Ask;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.voice.VoiceFollower;
import io.github.noussour.anis.ui.voice.VoiceService;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.IntConsumer;
import java.util.stream.Collectors;

/**
 * Follows a person who reads aloud from the reader (FR-043). The person starts at any verse of the
 * Quran, first looked for on the screen. The verse being recited has a band behind it, and the list
 * goes with it.
 */
final class ReaderVoice {
    /** The line being recited goes to the upper third when it is lower than this. */
    private static final float LOWEST = 0.75f;

    private final Screen screen;
    private final ActivityReaderBinding views;
    private final ListView list;
    private final ReaderAdapter adapter;
    private final List<Verse> verses;
    private final MushafIndex index;
    private final ActivityResultLauncher<String> permission;

    @Nullable private Passage passage;
    @Nullable private Session session;

    /** The verse being recited, or 0 before it is known. */
    private int recited;

    /** Called with the verse being recited, or with 0 when nobody is heard any more. */
    private final IntConsumer onRecited;

    /** The person left the last place, but an answer about it can still come. */
    private boolean leaves;

    private boolean byHand;

    /** One time of listening, from one tap on the microphone to the next. */
    private final class Session implements ServiceConnection {
        @Nullable private VoiceService.Ear ear;

        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            if (session != this || passage == null) {
                return;
            }
            ear = (VoiceService.Ear) service;
            ear.listen(
                    new PrayerFollower(passage),
                    answer -> {
                        if (session == this) { // An older one ends later.
                            onHeard(answer);
                        }
                    });
            look();
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            ear = null;
        }
    }

    ReaderVoice(
            Screen screen,
            ActivityReaderBinding views,
            ReaderAdapter adapter,
            List<Verse> verses,
            MushafIndex index,
            IntConsumer onRecited) {
        this.index = index;
        this.onRecited = onRecited;
        this.screen = screen;
        this.views = views;
        this.list = views.verses;
        this.adapter = adapter;
        this.verses = verses;
        permission =
                screen.getActivityResultRegistry()
                        .register(
                                "reader-voice",
                                new ActivityResultContracts.RequestPermission(),
                                granted -> {
                                    if (granted) {
                                        start();
                                    } else {
                                        explainRefusal();
                                    }
                                });
    }

    /** The verse being recited, or 0. */
    int recited() {
        return recited;
    }

    boolean isOn() {
        return session != null;
    }

    void toggle() {
        if (isOn()) {
            stop();
        } else if (ContextCompat.checkSelfPermission(screen, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
            start();
        } else {
            permission.launch(Manifest.permission.RECORD_AUDIO);
        }
    }

    private void start() {
        if (passage == null) {
            screen.load(
                    () -> {
                        List<String> letters = new ArrayList<>();
                        for (Verse verse : verses) {
                            letters.add(Letters.words(verse.text()));
                        }
                        Set<Integer> common =
                                index.saidBeforeReciting().stream()
                                        .map(verse -> verse - 1)
                                        .collect(Collectors.toSet());
                        return new Passage(letters, common);
                    },
                    made -> {
                        passage = made;
                        start();
                    });
            return;
        }
        // The person may have left, or tapped twice, while the letters were prepared.
        if (isOn() || !screen.getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED)) {
            return;
        }
        leaves = false;
        session = new Session();
        screen.bindService(
                new Intent(screen, VoiceService.class), session, Context.BIND_AUTO_CREATE);
        showState();
    }

    void stop() {
        if (session != null) {
            screen.unbindService(session);
            session = null;
            show(0, null);
            showState();
        }
    }

    private void showState() {
        list.setKeepScreenOn(isOn());
        MenuItem item = views.toolbar.getMenu().findItem(R.id.voice);
        item.setTitle(isOn() ? R.string.reader_voice_stop : R.string.reader_voice);
        if (isOn()) {
            item.setIcon(iconWhileOn());
        } else {
            item.setIcon(R.drawable.ic_voice);
        }
        views.voiceHint.setVisibility(isOn() && recited == 0 ? View.VISIBLE : View.GONE);
    }

    /** On a full circle, so that it does not differ by its colour only. */
    private Drawable iconWhileOn() {
        Drawable circle = AppCompatResources.getDrawable(screen, R.drawable.bg_circle).mutate();
        circle.setTint(screen.getColor(R.color.anis_primary));
        Drawable icon = AppCompatResources.getDrawable(screen, R.drawable.ic_voice).mutate();
        icon.setTint(screen.getColor(R.color.anis_on_primary));
        LayerDrawable whole = new LayerDrawable(new Drawable[] {circle, icon});
        int margin = screen.getResources().getDimensionPixelSize(R.dimen.space_1);
        whole.setLayerInset(1, margin, margin, margin, margin);
        return whole;
    }

    private void explainRefusal() {
        Ask.tell(screen, R.string.microphone_refused_title, R.string.reader_voice_refused);
    }

    // The voice

    /** Null: there is no microphone. */
    private void onHeard(@Nullable VoiceFollower.Answer answer) {
        if (answer == null) {
            stop();
            explainRefusal();
            return;
        }
        if (leaves && answer.place() >= 0) {
            return;
        }
        leaves = false;
        if (answer.place() >= 0) {
            int verse = passage.verseAt(answer.band().from());
            int start = passage.startOf(verse);
            show(verse + 1, answer.band().after(start));
            int last = answer.band().until() - 1;
            follow((float) (last - start) / Math.max(passage.endOf(verse) - start, 1));
        }
    }

    private void show(int verse, @Nullable Band letters) {
        recited = verse;
        adapter.setRecited(verse, letters);
        adapter.showStates(list);
        onRecited.accept(verse);
        views.voiceHint.setVisibility(isOn() && recited == 0 ? View.VISIBLE : View.GONE);
    }

    /** The list rests while the line is well inside the screen. {@code part} is from 0 to 1. */
    private void follow(float part) {
        if (byHand) {
            return;
        }
        int row = adapter.rowOf(recited);
        View verse = list.getChildAt(row - list.getFirstVisiblePosition());
        int height = list.getHeight();
        int down = verse == null ? 0 : Math.round(part * verse.getHeight());
        if (verse != null
                && verse.getTop() + down >= 0
                && verse.getTop() + down <= height * LOWEST) {
            return;
        }
        boolean near =
                row >= list.getFirstVisiblePosition() - 1
                        && row <= list.getLastVisiblePosition() + 1;
        if (near && ValueAnimator.areAnimatorsEnabled()) {
            int time = screen.getResources().getInteger(R.integer.motion_calm);
            list.smoothScrollToPositionFromTop(row, height / 3 - down, time);
        } else {
            list.setSelectionFromTop(row, height / 3 - down);
        }
    }

    // The hand

    void onScroll(int state) {
        if (state == AbsListView.OnScrollListener.SCROLL_STATE_TOUCH_SCROLL) {
            byHand = true;
        } else if (state == AbsListView.OnScrollListener.SCROLL_STATE_IDLE && byHand) {
            byHand = false;
            onMovedByHand();
        }
    }

    /** Away from the verse being recited, the person starts again anywhere on the screen. */
    void onMovedByHand() {
        if (!isOn()) {
            return;
        }
        int row = recited == 0 ? -1 : adapter.rowOf(recited);
        if (row < list.getFirstVisiblePosition() || row > list.getLastVisiblePosition()) {
            leaves = true;
            show(0, null);
            look();
        }
    }

    /** Looks for the person, first in the verses on the screen. */
    private void look() {
        if (session != null && session.ear != null && passage != null) {
            int first = adapter.verseAt(list.getFirstVisiblePosition());
            int last = adapter.verseAt(list.getLastVisiblePosition());
            session.ear.look(passage.startOf(first - 1), passage.endOf(last - 1));
        }
    }
}
