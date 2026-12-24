package io.github.noussour.anis.ui.tarawih;

import android.animation.ValueAnimator;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.res.Configuration;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.IBinder;
import android.text.Layout;
import android.view.Choreographer;
import android.view.GestureDetector;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.AbsListView;
import android.widget.TextView;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.QuranDatabase;
import io.github.noussour.anis.data.Settings.Advance;
import io.github.noussour.anis.data.Verse;
import io.github.noussour.anis.databinding.ActivityTarawihBinding;
import io.github.noussour.anis.databinding.ItemPrayerVerseBinding;
import io.github.noussour.anis.domain.Blocks;
import io.github.noussour.anis.domain.PrayerDraft;
import io.github.noussour.anis.domain.PrayerText;
import io.github.noussour.anis.domain.SlowScroll;
import io.github.noussour.anis.ui.Fold;
import io.github.noussour.anis.ui.Insets;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.quran.QuranFont;
import java.util.ArrayList;
import java.util.List;

/**
 * The text during the prayer (FR-051 to FR-053, FR-056). It keeps the screen on and shows nothing
 * but the text. It never makes a sound, vibrates or judges. Leaving it opens the summary.
 */
public class TarawihActivity extends Screen {
    private static final String USER_ID = "userId";
    private static final String TOUCHED = "touched";
    private static final int CALM_MILLIS = 320;

    private final Choreographer.FrameCallback onFrame = this::scrollABit;
    private final ServiceConnection connection =
            new ServiceConnection() {
                @Override
                public void onServiceConnected(ComponentName name, IBinder service) {
                    ear = (VoiceService.Ear) service;
                }

                @Override
                public void onServiceDisconnected(ComponentName name) {
                    ear = null;
                }
            };

    private ActivityTarawihBinding views;
    private GestureDetector taps;
    private PrayerDraft draft;
    private PrayerText text;
    private SlowScroll scroll;
    private VoiceService.Ear ear;
    private boolean bound;
    private boolean touched;
    private boolean moving;
    private long lastFrame;
    private int shownRakaa;

    private record Text(List<Verse> verses, Typeface font) {}

    static void open(Context from, long userId) {
        from.startActivity(new Intent(from, TarawihActivity.class).putExtra(USER_ID, userId));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        draft = app.drafts().read(getIntent().getLongExtra(USER_ID, 0));
        touched = savedInstanceState != null && savedInstanceState.getBoolean(TOUCHED);
        if (draft == null) {
            finish();
            return;
        }
        views = ActivityTarawihBinding.inflate(getLayoutInflater());
        setContentView(views.getRoot());
        Insets.pad(views.getRoot());
        Fold.keepInOneHalf(views.text, this::fold, this::keepPlace);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        hideBars();
        getOnBackPressedDispatcher()
                .addCallback(
                        this,
                        new OnBackPressedCallback(true) {
                            @Override
                            public void handleOnBackPressed() {
                                remember();
                                SummaryActivity.open(TarawihActivity.this, draft.userId());
                                finish();
                            }
                        });
        views.finish.setOnClickListener(view -> getOnBackPressedDispatcher().onBackPressed());
        taps =
                new GestureDetector(
                        this,
                        new GestureDetector.SimpleOnGestureListener() {
                            @Override
                            public boolean onSingleTapUp(MotionEvent event) {
                                if (isOnFinish(event)) {
                                    return false;
                                }
                                if (event.getY() > views.getRoot().getHeight() / 2f) {
                                    onLowerHalf();
                                } else {
                                    onUpperHalf();
                                }
                                return true;
                            }
                        });
        text = new PrayerText(draft.verses());
        load(
                () ->
                        new Text(
                                app.quran().between(draft.verses().start(), draft.verses().end()),
                                QuranFont.get(this)),
                this::show);
    }

    private boolean isOnFinish(MotionEvent event) {
        Rect place = new Rect();
        views.finish.getGlobalVisibleRect(place);
        return place.contains((int) event.getX(), (int) event.getY());
    }

    private void hideBars() {
        WindowInsetsControllerCompat bars =
                WindowCompat.getInsetsController(getWindow(), views.getRoot());
        bars.setAppearanceLightStatusBars(false);
        bars.setSystemBarsBehavior(
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        bars.hide(WindowInsetsCompat.Type.systemBars());
    }

    private void show(Text loaded) {
        views.text.setAdapter(
                new TarawihAdapter(
                        text, loaded.verses(), loaded.font(), app.settings().tarawihSize()));
        makeRoomBelow();
        int row = Math.min(draft.row(), text.rows().size() - 1);
        views.text.setSelection(row);
        showRakaa(text.rows().get(row).rakaa());
        views.text.setOnScrollListener(
                new AbsListView.OnScrollListener() {
                    @Override
                    public void onScrollStateChanged(AbsListView list, int state) {
                        if (state == SCROLL_STATE_TOUCH_SCROLL) {
                            touched = true; // Moved by hand.
                        }
                    }

                    @Override
                    public void onScroll(AbsListView list, int top, int visible, int total) {
                        onRakaaChanged();
                    }
                });
        ViewCompat.addAccessibilityAction(
                views.text,
                getString(R.string.prayer_forward),
                (view, arguments) -> {
                    onLowerHalf();
                    return true;
                });
        ViewCompat.addAccessibilityAction(
                views.text,
                getString(R.string.prayer_back),
                (view, arguments) -> {
                    onUpperHalf();
                    return true;
                });
    }

    /** Below the last mark, so that the end can also come to the middle of the screen. */
    private void makeRoomBelow() {
        int hidden = ((ViewGroup.MarginLayoutParams) views.text.getLayoutParams()).bottomMargin;
        int half = (getResources().getDisplayMetrics().heightPixels - hidden) / 2;
        views.text.setPadding(views.text.getPaddingLeft(), 0, views.text.getPaddingRight(), half);
    }

    /** The phone was turned. The screen is not created again, so the scrolling goes on. */
    @Override
    public void onConfigurationChanged(@NonNull Configuration change) {
        super.onConfigurationChanged(change);
        keepPlace();
    }

    @Override
    protected void onFold(@Nullable Rect fold) {
        if (views != null) {
            views.text.requestLayout();
        }
    }

    /** The text gets another size, so its lines change. The first of them stays at the top. */
    private void keepPlace() {
        View first = views.text.getChildAt(0);
        if (first == null) {
            return;
        }
        // The place inside the verse is kept as a part of its height.
        int row = views.text.getFirstVisiblePosition();
        float part = -first.getTop() / (float) Math.max(first.getHeight(), 1);
        makeRoomBelow();
        views.text.addOnLayoutChangeListener(
                new View.OnLayoutChangeListener() {
                    @Override
                    public void onLayoutChange(
                            View view, int l, int t, int r, int b, int a, int c, int d, int e) {
                        view.removeOnLayoutChangeListener(this);
                        view.post(() -> showPart(row, part));
                    }
                });
    }

    private void showPart(int row, float part) {
        View measured = views.text.getAdapter().getView(row, null, views.text);
        int width =
                views.text.getWidth() - views.text.getPaddingLeft() - views.text.getPaddingRight();
        measured.measure(
                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        views.text.setSelectionFromTop(row, -Math.round(part * measured.getMeasuredHeight()));
    }

    private void onRakaaChanged() {
        if (views.text.getChildCount() == 0) {
            return; // Nothing is drawn yet, so the first row would replace the saved place.
        }
        int rakaa = text.rows().get(topRow()).rakaa();
        if (rakaa != shownRakaa) {
            showRakaa(rakaa);
            remember();
        }
    }

    private void showRakaa(int rakaa) {
        shownRakaa = rakaa;
        views.rakaa.setText(new Words(this).of(rakaa, text.rakaat()));
        views.rakaa.setContentDescription(getString(R.string.prayer_rakaa, rakaa, text.rakaat()));
    }

    // Movement

    /**
     * Except the cross, the whole screen is one button, whatever is drawn under the finger. The
     * list handles the touch first, because it cancels a movement that starts before it sees the
     * finger leave.
     */
    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        boolean handled = super.dispatchTouchEvent(event);
        if (taps != null) {
            taps.onTouchEvent(event);
        }
        return handled;
    }

    /** A keyboard, or a page turner, which sends the same keys. The pages go to the left. */
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        boolean first = event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0;
        switch (event.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_DOWN,
                    KeyEvent.KEYCODE_PAGE_DOWN,
                    KeyEvent.KEYCODE_DPAD_LEFT,
                    KeyEvent.KEYCODE_SPACE -> {
                if (first) {
                    onLowerHalf();
                }
            }
            case KeyEvent.KEYCODE_DPAD_UP,
                    KeyEvent.KEYCODE_PAGE_UP,
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (first) {
                    onUpperHalf();
                }
            }
            case KeyEvent.KEYCODE_ESCAPE -> {
                if (first) {
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
            default -> {
                return super.dispatchKeyEvent(event);
            }
        }
        return true;
    }

    /** By taps, moves on. With slow scrolling, starts it, and moves on when it already runs. */
    private void onLowerHalf() {
        if (views.text.getAdapter() == null) {
            return;
        }
        boolean first = !touched;
        touched = true;
        int mark = visibleMark();
        boolean last = mark == text.rows().size() - 1;
        if (app.settings().advance() == Advance.TAP) {
            if (mark >= 0 && !last) {
                move(bottomOf(mark));
            } else if (!last) {
                move(Blocks.forward(lines(), views.text.getHeight()));
            }
        } else if (!moving) {
            // The first tap only starts: a short rak'a may already show its mark.
            if (!first && !last && isAtStop(mark)) {
                jump(bottomOf(mark));
            }
            startMoving();
        } else if (mark < 0) {
            // The person does not want to wait, or the microphone does not hear them.
            move(Blocks.forward(lines(), views.text.getHeight()));
        } else {
            move(topOf(mark) - views.text.getHeight() / 2); // Straight to the end of the rak'a.
        }
    }

    /** With slow scrolling, a rak'a is over when its mark reaches the middle of the screen. */
    private boolean isAtStop(int mark) {
        return mark >= 0 && topOf(mark) <= views.text.getHeight() / 2;
    }

    /** Stops the scrolling. When the text is still, goes back by one block. */
    private void onUpperHalf() {
        if (views.text.getAdapter() == null) {
            return;
        }
        touched = true;
        if (moving) {
            moving = false;
        } else {
            move(Blocks.back(lines(), views.text.getHeight()));
        }
    }

    private void move(int distance) {
        if (ValueAnimator.areAnimatorsEnabled()) {
            views.text.smoothScrollBy(distance, CALM_MILLIS);
        } else {
            jump(distance);
        }
    }

    /** A list moves at most by its height without the padding at once, so this goes in parts. */
    private void jump(int distance) {
        int part = views.text.getHeight() / 4;
        for (int left = distance; left != 0; ) {
            int step = Math.max(-part, Math.min(part, left));
            views.text.scrollListBy(step);
            left -= step;
        }
    }

    private void startMoving() {
        int lineHeight = 0;
        for (Blocks.Line line : lines()) {
            lineHeight = Math.max(lineHeight, line.bottom() - line.top());
        }
        scroll = new SlowScroll(app.settings().speed(), lineHeight);
        if (!moving) {
            moving = true;
            lastFrame = 0;
            Choreographer.getInstance().postFrameCallback(onFrame);
        }
    }

    private void scrollABit(long now) {
        if (!moving) {
            return;
        }
        if (isAtStop(visibleMark())) {
            moving = false; // The rak'a is over. A tap starts the next one.
            return;
        }
        long elapsed = lastFrame == 0 ? 0 : now - lastFrame;
        lastFrame = now;
        if (mayScroll()) {
            views.text.scrollListBy(scroll.pixels(elapsed));
        }
        Choreographer.getInstance().postFrameCallback(onFrame);
    }

    /** Without a working microphone, the scrolling is constant. */
    private boolean mayScroll() {
        return ear == null || !ear.works() || ear.hearsVoice();
    }

    // What is on the screen

    /** Position of the first whole mark on the screen, or -1. */
    private int visibleMark() {
        int first = views.text.getFirstVisiblePosition();
        for (int i = 0; i < views.text.getChildCount(); i++) {
            View child = views.text.getChildAt(i);
            boolean whole = child.getTop() >= 0 && child.getBottom() <= views.text.getHeight();
            if (whole && text.rows().get(first + i).isMark()) {
                return first + i;
            }
        }
        return -1;
    }

    /** Position of the first row to read. A mark cut by the top edge belongs to the past. */
    private int topRow() {
        int first = views.text.getFirstVisiblePosition();
        View child = views.text.getChildAt(0);
        boolean past =
                child != null
                        && (child.getBottom() <= 0
                                || child.getTop() < 0 && text.rows().get(first).isMark());
        return Math.min(past ? first + 1 : first, text.rows().size() - 1);
    }

    private int topOf(int visible) {
        return views.text.getChildAt(visible - views.text.getFirstVisiblePosition()).getTop();
    }

    /** Moving by this much brings the next rak'a to the top. */
    private int bottomOf(int visible) {
        return views.text.getChildAt(visible - views.text.getFirstVisiblePosition()).getBottom();
    }

    private List<Blocks.Line> lines() {
        List<Blocks.Line> lines = new ArrayList<>();
        for (int i = 0; i < views.text.getChildCount(); i++) {
            View child = views.text.getChildAt(i);
            if (child.getTag() instanceof ItemPrayerVerseBinding row) {
                TextView verse = row.verse;
                Layout layout = verse.getLayout();
                int top = child.getTop() + verse.getTop() + verse.getPaddingTop();
                for (int line = 0; line < layout.getLineCount(); line++) {
                    lines.add(
                            new Blocks.Line(
                                    top + layout.getLineTop(line),
                                    top + layout.getLineBottom(line)));
                }
            }
        }
        return lines;
    }

    // Life cycle

    @Override
    protected void onStart() {
        super.onStart();
        if (app.settings().advance() == Advance.SCROLL_WITH_VOICE) {
            bound =
                    bindService(
                            new Intent(this, VoiceService.class),
                            connection,
                            Context.BIND_AUTO_CREATE);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        app.setPraying(true);
    }

    /** The system may close the app after this, for example during a call. */
    @Override
    protected void onPause() {
        super.onPause();
        moving = false;
        app.setPraying(false);
        if (!isFinishing()) {
            remember();
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (bound) {
            unbindService(connection);
            bound = false;
            ear = null;
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean(TOUCHED, touched);
    }

    /** Before the first touch, the estimate of the last time stays. */
    private void remember() {
        if (views == null || views.text.getAdapter() == null) {
            return;
        }
        int top = topRow();
        int rakaat = touched ? text.finished(top, visibleMark()) : draft.rakaat();
        draft = draft.at(top, rakaat, app.instant());
        app.drafts().save(draft);
    }

    /**
     * AC-040-1. Nothing of a wrong text is shown, so there is no prayer to continue. After any
     * other failure the prayer stays, and home offers it again (QR-007).
     */
    @Override
    protected void onFailure(Exception e) {
        if (e instanceof QuranDatabase.TextMismatchException) {
            app.drafts().clear(draft.userId());
        }
        super.onFailure(e);
    }
}
