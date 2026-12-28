package io.github.noussour.anis.ui.group;

import static org.junit.Assert.assertEquals;
import static org.robolectric.Shadows.shadowOf;

import android.content.Intent;
import android.os.Looper;
import android.view.ViewGroup;
import android.widget.ListView;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import io.github.noussour.anis.App;
import io.github.noussour.anis.R;
import io.github.noussour.anis.domain.School;
import java.util.concurrent.CountDownLatch;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

/** Tests of the groups list screen on a real database. */
@RunWith(AndroidJUnit4.class)
@Config(qualifiers = "en-w411dp-h891dp")
public class GroupsActivityTest {
    private static final char[] PASSWORD = "correct horse".toCharArray();
    private App app;

    @Before
    public void setUp() {
        app = ApplicationProvider.getApplicationContext();
    }

    /** AC-020-2: each group row shows role, member count and up to three member initial badges. */
    @Test
    public void showsRoleCountAndOverlappingMemberBadges() throws Exception {
        long sara =
                app.accounts().signUp("Sara", "sara@example.org", PASSWORD, "16", School.MALIKI);
        long karim =
                app.accounts().signUp("Karim", "karim@example.org", PASSWORD, "16", School.MALIKI);
        app.accounts().signUp("Amina", "amina@example.org", PASSWORD, "16", School.MALIKI);
        app.accounts().signUp("Yacine", "yacine@example.org", PASSWORD, "16", School.MALIKI);
        app.accounts().signUp("Leila", "leila@example.org", PASSWORD, "16", School.MALIKI);
        app.accounts().signUp("Nadia", "nadia@example.org", PASSWORD, "16", School.MALIKI);

        long family = app.groups().create(sara, "Benali family");
        app.groups().add(sara, family, "amina@example.org");
        app.groups().add(sara, family, "yacine@example.org");

        long neighbours = app.groups().create(karim, "Neighbours");
        app.groups().add(karim, neighbours, "leila@example.org");
        app.groups().add(karim, neighbours, "nadia@example.org");
        app.groups().add(karim, neighbours, "sara@example.org");
        app.groups().add(karim, neighbours, "yacine@example.org");

        app.accounts().logIn("sara@example.org", PASSWORD);

        try (ActivityScenario<GroupsActivity> screen =
                ActivityScenario.launch(new Intent(app, GroupsActivity.class))) {
            waitForWork();
            screen.onActivity(activity -> {
                ListView list = activity.findViewById(R.id.groups);
                assertEquals(1, list.getHeaderViewsCount());
                // Row 0 is the header illustration, rows 1 and 2 are the two groups.
                ViewGroup first = (ViewGroup) list.getAdapter().getView(1, null, list);
                assertEquals(
                        "You lead it · 3 members",
                        first.<TextView>findViewById(R.id.subtitle).getText().toString());
                ViewGroup firstBadges = first.findViewById(R.id.badges);
                assertEquals(3, firstBadges.getChildCount());
                assertEquals("S", ((TextView) firstBadges.getChildAt(0)).getText().toString());
                assertEquals("A", ((TextView) firstBadges.getChildAt(1)).getText().toString());
                assertEquals("Y", ((TextView) firstBadges.getChildAt(2)).getText().toString());

                ViewGroup second = (ViewGroup) list.getAdapter().getView(2, null, list);
                assertEquals(
                        "Member · 5 members",
                        second.<TextView>findViewById(R.id.subtitle).getText().toString());
                ViewGroup secondBadges = second.findViewById(R.id.badges);
                assertEquals(3, secondBadges.getChildCount());
                assertEquals("K", ((TextView) secondBadges.getChildAt(0)).getText().toString());
                assertEquals("L", ((TextView) secondBadges.getChildAt(1)).getText().toString());
                assertEquals("+3", ((TextView) secondBadges.getChildAt(2)).getText().toString());
            });
        }
    }

    private void waitForWork() throws Exception {
        for (int i = 0; i < 4; i++) {
            CountDownLatch done = new CountDownLatch(1);
            app.background().execute(done::countDown);
            done.await();
            shadowOf(Looper.getMainLooper()).idle();
        }
    }
}
