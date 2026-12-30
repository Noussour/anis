package io.github.noussour.anis.ui.quran;

import android.graphics.Typeface;
import android.view.KeyEvent;
import android.view.View;
import android.widget.AbsListView;
import androidx.annotation.StringRes;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.MushafIndex;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.data.Verse;
import io.github.noussour.anis.databinding.ActivityReaderBinding;
import io.github.noussour.anis.databinding.DialogPageBinding;
import io.github.noussour.anis.databinding.DialogSizeBinding;
import io.github.noussour.anis.domain.Account;
import io.github.noussour.anis.ui.Fields;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.khatma.VersePicker;
import java.util.List;

/**
 * The whole text, verse after verse. It fills its own screen, or the place beside the surahs in a
 * wide window.
 */
final class ReaderPane {
    private final Screen screen;
    private final App app;
    private final ActivityReaderBinding views;
    private MushafIndex index;
    private long userId;
    private ReaderAdapter adapter;
    private ReaderVoice voice;
    private ReaderRibbon ribbon;
    private Runnable onRibbon = () -> {};
    private boolean listens;
    private int asked;

    /** The verse, its surah and its page named at the top, 0 before the text is shown. */
    private int shownVerse;

    private int shownSurah;

    private int shownPage;

    private record Text(long userId, MushafIndex index, List<Verse> verses, Typeface font) {}

    ReaderPane(Screen screen, ActivityReaderBinding views) {
        this.screen = screen;
        this.app = App.of(screen);
        this.views = views;
        views.toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.size) {
                askForSize();
            } else if (adapter != null && item.getItemId() == R.id.ribbon) {
                ribbon.toggle();
            } else if (voice != null) {
                voice.toggle();
            }
            return true;
        });
        views.surah.setOnClickListener(view -> chooseSurah());
        views.page.setOnClickListener(view -> choosePage());
        name(views.surah, R.string.night_surah);
        name(views.page, R.string.reader_page);
        views.verses.setOnKeyListener((view, key, event) -> turn(event));
    }

    /** What a touch does, for a screen reader. */
    private static void name(View view, @StringRes int action) {
        ViewCompat.replaceAccessibilityAction(
                view,
                AccessibilityActionCompat.ACTION_CLICK,
                view.getContext().getString(action),
                null);
    }

    /** Called each time that the ribbon has another place. */
    void onRibbon(Runnable moved) {
        onRibbon = moved;
    }

    /** {@code verse} is 0 to continue where the ribbon is. */
    void open(int verse) {
        asked = verse;
        if (adapter != null) {
            goTo(verse);
            return;
        }
        screen.load(
                () -> {
                    Account account = app.accounts().current();
                    MushafIndex index = app.quran().index();
                    return new Text(
                            account == null ? 0 : account.id(),
                            index,
                            app.quran().between(0, index.verses()),
                            QuranFont.get(screen));
                },
                this::show);
    }

    boolean isListening() {
        return voice != null && voice.isOn();
    }

    /** Follows the voice again as soon as the text is shown, when the phone was turned. */
    void listen() {
        listens = true;
    }

    void stopListening() {
        if (voice != null) {
            voice.stop();
        }
    }

    private void show(Text text) {
        index = text.index();
        userId = text.userId();
        adapter =
                new ReaderAdapter(text.verses(), index, text.font(), app.settings().readingSize());
        views.loading.setVisibility(View.GONE);
        views.verses.setAdapter(adapter);
        ribbon = new ReaderRibbon(views, adapter, index, userId, () -> onRibbon.run());
        voice = new ReaderVoice(screen, views, adapter, text.verses(), index, this::onRecited);
        goTo(asked);
        views.verses.setOnScrollListener(
                new AbsListView.OnScrollListener() {
                    @Override
                    public void onScrollStateChanged(AbsListView list, int state) {
                        voice.onScroll(state);
                        ribbon.onScroll(state);
                    }

                    @Override
                    public void onScroll(AbsListView list, int top, int visible, int total) {
                        showPlace();
                        ribbon.showState();
                    }
                });
        if (listens) {
            voice.toggle();
        }
    }

    private void goTo(int verse) {
        int ribbonVerse = ribbon.verse();
        int place = Math.min(verse > 0 ? verse : Math.max(ribbonVerse, 1), index.verses());
        adapter.setOpened(verse > 0 ? 0 : ribbonVerse);
        views.verses.setSelection(adapter.positionOf(place));
        views.verses.post(() -> {
            voice.onMovedByHand();
            ribbon.open();
        });
    }

    /** The first verse on the screen, or the one asked for while the text is not there yet. */
    int place() {
        return adapter == null ? asked : adapter.verseAt(views.verses.getFirstVisiblePosition());
    }

    /** {@code verse} is 0 when nobody is heard. */
    private void onRecited(int verse) {
        if (verse > 0) {
            ribbon.onRecited(verse);
        }
        showPlace();
    }

    /**
     * The verse that the voice is at, or the first one on the screen. Called for every movement of
     * the list, so it changes nothing while the place is the same.
     */
    private void showPlace() {
        int verse = voice.recited() > 0 ? voice.recited() : place();
        int page = index.firstPageOf(verse);
        if (verse != shownVerse) {
            shownVerse = verse;
            shownSurah = index.surahOf(verse).number();
            views.surah.setText(new Words(screen).place(index, verse));
            views.toolbar.setTitle(null);
            views.place.setVisibility(View.VISIBLE);
        }
        if (page != shownPage) {
            shownPage = page;
            views.page.setText(screen.getString(R.string.page, page));
        }
    }

    /** The person left before the new verses were read. */
    void leave() {
        if (ribbon != null) {
            ribbon.stop();
        }
    }

    /**
     * A keyboard moves by almost a screen, so that the last line is still there to read on, or by a
     * few lines with the arrows. At the end of the text, the key keeps its usual meaning.
     */
    boolean turn(KeyEvent event) {
        int fifths =
                switch (event.getKeyCode()) {
                    case KeyEvent.KEYCODE_PAGE_DOWN, KeyEvent.KEYCODE_SPACE -> 4;
                    case KeyEvent.KEYCODE_PAGE_UP -> -4;
                    case KeyEvent.KEYCODE_DPAD_DOWN -> 1;
                    case KeyEvent.KEYCODE_DPAD_UP -> -1;
                    default -> 0;
                };
        if (fifths == 0 || !views.verses.canScrollList(fifths)) {
            return false;
        }
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            views.verses.scrollListBy(fifths * views.verses.getHeight() / 5);
        }
        return true;
    }

    /** The list opens at the surah that is on the screen. */
    private void chooseSurah() {
        new MaterialAlertDialogBuilder(screen)
                .setTitle(R.string.night_surah)
                .setSingleChoiceItems(
                        new SurahChoice(screen, index.surahs(), shownSurah),
                        shownSurah - 1,
                        (dialog, position) -> {
                            dialog.dismiss();
                            open(index.surahs().get(position).firstVerse());
                        })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void choosePage() {
        DialogPageBinding form = DialogPageBinding.inflate(screen.getLayoutInflater());
        VersePicker.setUp(form.number);
        form.number.setMinValue(1);
        form.number.setMaxValue(index.pages());
        form.number.setValue(shownPage);
        new MaterialAlertDialogBuilder(screen)
                .setTitle(R.string.reader_page)
                .setView(form.getRoot())
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(
                        R.string.reader_open,
                        (dialog, button) -> {
                            form.number.clearFocus(); // A number still being typed counts.
                            int page = form.number.getValue();
                            screen.load(() -> app.quran().firstVerseOfPage(page), this::open);
                        })
                .show();
    }

    private void askForSize() {
        if (adapter == null) {
            return;
        }
        DialogSizeBinding form = DialogSizeBinding.inflate(screen.getLayoutInflater());
        Fields.slide(
                form.size,
                Settings.READING_SIZE_MIN,
                Settings.READING_SIZE_MAX,
                app.settings().readingSize(),
                size -> {
                    int top = views.verses.getFirstVisiblePosition();
                    app.settings().setReadingSize(size);
                    adapter.setSize(size);
                    views.verses.setSelection(top);
                });
        new MaterialAlertDialogBuilder(screen)
                .setTitle(R.string.reader_size)
                .setView(form.getRoot())
                .setPositiveButton(R.string.close, null)
                .show();
    }

    /** AC-040-1. Nothing of a wrong text is shown. */
    void hide() {
        views.loading.setVisibility(View.GONE);
        views.verses.setVisibility(View.GONE);
    }
}
