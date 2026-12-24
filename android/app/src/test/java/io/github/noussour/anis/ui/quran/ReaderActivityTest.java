package io.github.noussour.anis.ui.quran;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.database.sqlite.SQLiteDatabase;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ListView;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.slider.Slider;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.MushafIndex;
import io.github.noussour.anis.data.QuranDatabase;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.data.Surah;
import io.github.noussour.anis.ui.Words;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDialog;

@RunWith(AndroidJUnit4.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 37, qualifiers = "en-w411dp-h891dp-420dpi")
public class ReaderActivityTest {
    private App app;

    @Before
    public void setUp() {
        app = ApplicationProvider.getApplicationContext();
    }

    /** FR-040 and FR-041: any verse opens, and is the place found again without a verse. */
    @Test
    public void opensAtAVerseAndComesBackToIt() throws Exception {
        MushafIndex index = app.quran().index();
        int[] verses = {1, 2, 300, index.surahs().get(17).firstVerse(), 4000};
        for (int verse : verses) {
            try (ActivityScenario<Activity> screen = open(verse)) {
                screen.onActivity(activity -> assertPlace(activity, index, verse));
            }
            assertEquals(verse, app.settings().readingVerse(Settings.GUEST));
            try (ActivityScenario<Activity> screen = open(0)) {
                screen.onActivity(activity -> assertPlace(activity, index, verse));
            }
        }
    }

    /** The list reports every movement. The title follows the text, and rests in between. */
    @Test
    public void changesTheTitleOnlyWithTheSurahOrThePage() throws Exception {
        MushafIndex index = app.quran().index();
        try (ActivityScenario<Activity> screen = open(300)) {
            screen.onActivity(activity -> {
                MaterialToolbar toolbar = activity.findViewById(R.id.toolbar);
                List<String> titles = changes(toolbar, toolbar.getTitle());
                List<String> pages = changes(toolbar, toolbar.getSubtitle());
                ListView list = activity.findViewById(R.id.verses);
                for (int i = 0; i < 5; i++) {
                    list.scrollListBy(1);
                }
                assertEquals(List.of(), titles);
                assertEquals(List.of(), pages);
            });
            int next = index.surahOf(300).end() + 1;
            screen.onActivity(activity ->
                    activity.<ListView>findViewById(R.id.verses)
                            .setSelection(new RowOf(index).verse(next)));
            shadowOf(Looper.getMainLooper()).idle();
            screen.onActivity(activity -> assertPlace(activity, index, next));
        }
    }

    /** FR-041: another size of the text keeps the verse at the top. */
    @Test
    public void keepsThePlaceWhenTheSizeChanges() throws Exception {
        MushafIndex index = app.quran().index();
        try (ActivityScenario<Activity> screen = open(300)) {
            int[] height = new int[1];
            screen.onActivity(activity -> {
                height[0] = firstRow(activity).getHeight();
                activity.<MaterialToolbar>findViewById(R.id.toolbar)
                        .getMenu()
                        .performIdentifierAction(R.id.size, 0);
                Dialog dialog = ShadowDialog.getLatestDialog();
                dialog.<Slider>findViewById(R.id.size).setValue(Settings.READING_SIZE_MAX);
            });
            shadowOf(Looper.getMainLooper()).idle();
            screen.onActivity(activity -> {
                assertPlace(activity, index, 300);
                assertNotEquals(height[0], firstRow(activity).getHeight());
            });
            ShadowDialog.getLatestDialog().dismiss();
        }
        assertEquals(Settings.READING_SIZE_MAX, app.settings().readingSize());
        assertEquals(300, app.settings().readingVerse(Settings.GUEST));
    }

    /** AC-040-1. */
    @Test
    public void showsNoTextWhenTheDigestIsWrong() throws Exception {
        new QuranDatabase(app).mushaf(); // Makes the copy, before the app opens it.
        File copy =
                app.getDatabasePath("x")
                        .getParentFile()
                        .listFiles(
                                (dir, name) -> name.startsWith("quran-") && name.endsWith(".db"))[
                        0];
        try (SQLiteDatabase db =
                SQLiteDatabase.openDatabase(copy.getPath(), null, SQLiteDatabase.OPEN_READWRITE)) {
            db.execSQL("UPDATE verse SET text = text || ' ' WHERE id = 6214");
        }
        try (ActivityScenario<Activity> screen = open(1)) {
            screen.onActivity(activity -> {
                ListView list = activity.findViewById(R.id.verses);
                assertEquals(View.GONE, list.getVisibility());
                assertEquals(0, list.getChildCount());
                assertTrue(ShadowDialog.getLatestDialog().isShowing());
            });
            ShadowDialog.getLatestDialog().dismiss();
        }
    }

    private void assertPlace(Activity activity, MushafIndex index, int verse) {
        MaterialToolbar toolbar = activity.findViewById(R.id.toolbar);
        Surah surah = index.surahOf(verse);
        assertEquals(new Words(activity).surah(surah), toolbar.getTitle().toString());
        assertEquals(
                activity.getString(R.string.page, index.firstPageOf(verse)),
                toolbar.getSubtitle().toString());
        ListView list = activity.findViewById(R.id.verses);
        assertFalse(list.getChildCount() == 0);
        assertEquals(new RowOf(index).verse(verse), list.getFirstVisiblePosition());
    }

    private static View firstRow(Activity activity) {
        return activity.<ListView>findViewById(R.id.verses).getChildAt(0);
    }

    /** One row for each verse, and a title before each surah, which opens with it. */
    private record RowOf(MushafIndex index) {
        int verse(int verse) {
            Surah surah = index.surahOf(verse);
            return verse - 1 + surah.number() - (verse == surah.firstVerse() ? 1 : 0);
        }
    }

    /** Collects what is written from now on in the part of the toolbar that holds this text. */
    private static List<String> changes(MaterialToolbar toolbar, CharSequence text) {
        List<String> written = new ArrayList<>();
        for (int i = 0; i < toolbar.getChildCount(); i++) {
            if (toolbar.getChildAt(i) instanceof TextView part
                    && part.getText().toString().contentEquals(text)) {
                part.addTextChangedListener(
                        new TextWatcher() {
                            @Override
                            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

                            @Override
                            public void onTextChanged(CharSequence s, int a, int b, int c) {}

                            @Override
                            public void afterTextChanged(Editable s) {
                                written.add(s.toString());
                            }
                        });
                return written;
            }
        }
        throw new AssertionError("nothing shows " + text);
    }

    private ActivityScenario<Activity> open(int verse) throws Exception {
        ActivityScenario<Activity> screen =
                ActivityScenario.launch(
                        new Intent(app, ReaderActivity.class).putExtra("verse", verse));
        CountDownLatch done = new CountDownLatch(1);
        app.background().execute(done::countDown); // One thread: runs after the loading.
        done.await();
        shadowOf(Looper.getMainLooper()).idle();
        return screen;
    }
}
