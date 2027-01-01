package io.github.noussour.anis.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.Manifest;
import android.app.Activity;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Binder;
import android.text.Layout;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ListView;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario.ActivityAction;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.google.android.material.appbar.MaterialToolbar;
import io.github.noussour.anis.R;
import io.github.noussour.anis.data.Settings;
import io.github.noussour.anis.data.Surah;
import io.github.noussour.anis.domain.Band;
import io.github.noussour.anis.domain.Call;
import io.github.noussour.anis.domain.CallMode;
import io.github.noussour.anis.domain.KhatmaDraft;
import io.github.noussour.anis.domain.KhatmaKind;
import io.github.noussour.anis.domain.Night;
import io.github.noussour.anis.domain.OwnAdhan;
import io.github.noussour.anis.domain.Passage;
import io.github.noussour.anis.domain.Prayer;
import io.github.noussour.anis.domain.PrayerClock;
import io.github.noussour.anis.domain.PrayerDraft;
import io.github.noussour.anis.domain.PrayerFollower;
import io.github.noussour.anis.ui.account.ChangePasswordActivity;
import io.github.noussour.anis.ui.account.EditProfileActivity;
import io.github.noussour.anis.ui.account.LoginActivity;
import io.github.noussour.anis.ui.account.ProfileActivity;
import io.github.noussour.anis.ui.account.SignUpActivity;
import io.github.noussour.anis.ui.group.GroupActivity;
import io.github.noussour.anis.ui.group.GroupsActivity;
import io.github.noussour.anis.ui.home.HomeActivity;
import io.github.noussour.anis.ui.khatma.KhatmaActivity;
import io.github.noussour.anis.ui.khatma.KhatmaFormActivity;
import io.github.noussour.anis.ui.khatma.KhatmasActivity;
import io.github.noussour.anis.ui.khatma.NightActivity;
import io.github.noussour.anis.ui.prayer.AdhanActivity;
import io.github.noussour.anis.ui.prayer.AdhanSoundActivity;
import io.github.noussour.anis.ui.prayer.CityActivity;
import io.github.noussour.anis.ui.prayer.FakeCompass;
import io.github.noussour.anis.ui.prayer.NextPrayer;
import io.github.noussour.anis.ui.prayer.PrayersActivity;
import io.github.noussour.anis.ui.prayer.QiblaActivity;
import io.github.noussour.anis.ui.prayer.Reminder;
import io.github.noussour.anis.ui.prayer.RemindersActivity;
import io.github.noussour.anis.ui.quran.QuranActivity;
import io.github.noussour.anis.ui.quran.ReaderActivity;
import io.github.noussour.anis.ui.settings.SettingsActivity;
import io.github.noussour.anis.ui.tarawih.KnownSurahsActivity;
import io.github.noussour.anis.ui.tarawih.PrepareActivity;
import io.github.noussour.anis.ui.tarawih.SummaryActivity;
import io.github.noussour.anis.ui.tarawih.TarawihActivity;
import io.github.noussour.anis.ui.voice.VoiceFollower;
import io.github.noussour.anis.ui.voice.VoiceService;
import io.github.noussour.anis.ui.welcome.WelcomeActivity;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.function.Consumer;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/**
 * Draws each screen without an emulator, in Arabic dark and in English light. `make
 * android-screens` writes the images; the other test runs only check that every screen opens.
 */
@RunWith(AndroidJUnit4.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 37)
public class ScreenshotTest extends ScreenDrawing {
    private static final String PHONE = "-w411dp-h891dp-420dpi";

    /** AC-082-1. */
    @Test
    public void welcome() throws Exception {
        draw("welcome", new Intent(app, WelcomeActivity.class));
    }

    @Test
    public void homeForAGuest() throws Exception {
        draw("home_guest", new Intent(app, HomeActivity.class));
    }

    @Test
    public void plan() throws Exception {
        draw("plan", new Intent(app, KhatmaActivity.class));
    }

    @Test
    public void login() throws Exception {
        draw("login", new Intent(app, LoginActivity.class));
    }

    @Test
    public void signUp() throws Exception {
        draw("sign_up", new Intent(app, SignUpActivity.class));
    }

    @Test
    public void profileForAGuest() throws Exception {
        draw("profile_guest", new Intent(app, ProfileActivity.class));
    }

    @Test
    public void khatmasForAGuest() throws Exception {
        draw("khatmas_guest", new Intent(app, KhatmasActivity.class));
    }

    @Test
    public void profile() throws Exception {
        demoAccount();
        draw("profile", new Intent(app, ProfileActivity.class));
    }

    @Test
    public void editProfile() throws Exception {
        demoAccount();
        draw("profile_edit", new Intent(app, EditProfileActivity.class));
    }

    @Test
    public void changePassword() throws Exception {
        demoAccount();
        draw("password", new Intent(app, ChangePasswordActivity.class));
    }

    @Test
    public void homeForAMember() throws Exception {
        demoKhatma();
        draw("home", new Intent(app, HomeActivity.class));
    }

    /** AC-081-2: after Isha, tarawih comes first. */
    @Test
    public void homeInANightOfTarawih() throws Exception {
        demoKhatma();
        app.setClock(
                Clock.fixed(Instant.parse("2027-02-11T20:30:00Z"), ZoneId.of("Africa/Algiers")));
        draw("home_tarawih", new Intent(app, HomeActivity.class));
    }

    /** AC-081-7. Maghrib, Isha and a morning are in the other images of home. */
    @Test
    public void homeAtDawn() throws Exception {
        demoKhatma();
        app.setClock(
                Clock.fixed(Instant.parse("2027-02-11T05:40:00Z"), ZoneId.of("Africa/Algiers")));
        draw("home_dawn", new Intent(app, HomeActivity.class));
    }

    @Test
    public void homeWithoutAKhatma() throws Exception {
        demoAccount();
        draw("home_empty", new Intent(app, HomeActivity.class));
    }

    @Test
    public void khatmas() throws Exception {
        demoKhatma();
        int last = app.quran().mushaf().last();
        long finished =
                app.khatmas()
                        .create(
                                me(),
                                new KhatmaDraft(
                                        "Ramadan 1447",
                                        KhatmaKind.TARAWIH,
                                        0,
                                        LocalDate.of(2026, 2, 18),
                                        29,
                                        8,
                                        0,
                                        last,
                                        ""));
        app.khatmas().logNight(me(), finished, 1, last, 45, List.of());
        draw("khatmas", new Intent(app, KhatmasActivity.class));
    }

    @Test
    public void khatmasFiltered() throws Exception {
        demoKhatma();
        draw(
                "khatmas_filter",
                new Intent(app, KhatmasActivity.class),
                screen -> screen.findViewById(R.id.filter).performClick());
    }

    @Test
    public void khatmasEmpty() throws Exception {
        demoAccount();
        draw("khatmas_empty", new Intent(app, KhatmasActivity.class));
    }

    @Test
    public void khatmaForm() throws Exception {
        demoAccount();
        draw("khatma_form", new Intent(app, KhatmaFormActivity.class));
    }

    @Test
    public void khatmaEdit() throws Exception {
        long khatma = demoKhatma();
        draw("khatma_edit", new Intent(app, KhatmaFormActivity.class).putExtra("khatmaId", khatma));
    }

    @Test
    public void khatma() throws Exception {
        long khatma = demoKhatma();
        draw("khatma", new Intent(app, KhatmaActivity.class).putExtra("khatmaId", khatma));
    }

    @Test
    public void night() throws Exception {
        long khatma = demoKhatma();
        draw(
                "night",
                new Intent(app, NightActivity.class)
                        .putExtra("khatmaId", khatma)
                        .putExtra("night", 5));
    }

    /** AC-015-2: only a night that was logged can be deleted. */
    @Test
    public void loggedNight() throws Exception {
        long khatma = demoKhatma();
        draw(
                "night_logged",
                new Intent(app, NightActivity.class)
                        .putExtra("khatmaId", khatma)
                        .putExtra("night", 4));
    }

    @Test
    public void groups() throws Exception {
        demoGroup();
        long karim =
                app.accounts()
                        .signUp(
                                "Karim Mansouri",
                                "karim@example.org",
                                "ramadan-2027".toCharArray(),
                                "16");
        app.accounts()
                .signUp("Leila Haddad", "leila@example.org", "ramadan-2027".toCharArray(), "16");
        app.accounts()
                .signUp("Nadia Toumi", "nadia@example.org", "ramadan-2027".toCharArray(), "16");
        app.accounts().signUp("Omar Ziani", "omar@example.org", "ramadan-2027".toCharArray(), "16");
        long neighbours = app.groups().create(karim, "Neighbours");
        app.groups().add(karim, neighbours, "leila@example.org");
        app.groups().add(karim, neighbours, "nadia@example.org");
        app.groups().add(karim, neighbours, "omar@example.org");
        app.groups().add(karim, neighbours, "sara@example.org");
        app.accounts().logIn("sara@example.org", "ramadan-2027".toCharArray());
        draw("groups", new Intent(app, GroupsActivity.class));
    }

    @Test
    public void groupsEmpty() throws Exception {
        demoAccount();
        draw("groups_empty", new Intent(app, GroupsActivity.class));
    }

    @Test
    public void group() throws Exception {
        long group = demoGroup();
        draw("group", new Intent(app, GroupActivity.class).putExtra("groupId", group));
    }

    @Test
    public void groupKhatma() throws Exception {
        long group = demoGroup();
        long leader = app.accounts().current().id();
        long khatma =
                app.khatmas()
                        .create(
                                leader,
                                new KhatmaDraft(
                                        "Family khatma",
                                        KhatmaKind.TARAWIH,
                                        group,
                                        LocalDate.of(2027, 2, 7),
                                        10,
                                        8,
                                        0,
                                        app.quran().mushaf().last(),
                                        "At home, after Isha"));
        app.khatmas().logNight(leader, khatma, 1, 1500, null, List.of());
        draw("khatma_group", new Intent(app, KhatmaActivity.class).putExtra("khatmaId", khatma));
    }

    @Test
    public void quran() throws Exception {
        app.settings().setReadingVerse(0, 300);
        draw("quran", new Intent(app, QuranActivity.class));
    }

    @Test
    public void quranSearch() throws Exception {
        draw(
                "quran_search",
                new Intent(app, QuranActivity.class),
                screen -> ((TextView) screen.findViewById(R.id.search)).setText("يوسف"));
    }

    @Test
    public void quranNothingFound() throws Exception {
        draw(
                "quran_nothing",
                new Intent(app, QuranActivity.class),
                screen -> ((TextView) screen.findViewById(R.id.search)).setText("xyz"));
    }

    @Test
    public void reader() throws Exception {
        draw("reader", new Intent(app, ReaderActivity.class).putExtra("verse", 8));
    }

    /** FR-041: the ribbon at one verse, and another one touched to put it there. */
    @Test
    public void readerRibbon() throws Exception {
        app.settings().setReadingVerse(0, 9);
        draw(
                "reader_ribbon",
                new Intent(app, ReaderActivity.class),
                screen -> {
                    ListView list = screen.findViewById(R.id.verses);
                    int row = list.getFirstVisiblePosition() + 2;
                    list.performItemClick(list.getChildAt(2), row, 0);
                });
    }

    /** FR-043: a band behind the verse being recited. */
    @Test
    public void readerWithTheVoice() throws Exception {
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO);
        shadowOf(app)
                .setComponentNameAndServiceForBindService(
                        new ComponentName(app, VoiceService.class), new EarAtTheThirdVerse());
        draw(
                "reader_voice",
                new Intent(app, ReaderActivity.class).putExtra("verse", 8),
                screen ->
                        screen.<MaterialToolbar>findViewById(R.id.toolbar)
                                .getMenu()
                                .performIdentifierAction(R.id.voice, 0));
    }

    /** Hears the third verse on the screen. The model itself only runs on a phone. */
    private static final class EarAtTheThirdVerse extends Binder implements VoiceService.Ear {
        private Passage passage;
        private Consumer<VoiceFollower.Answer> screen;

        @Override
        public void listen(PrayerFollower expected, Consumer<VoiceFollower.Answer> screen) {
            passage = expected.passage();
            this.screen = screen;
        }

        @Override
        public void move(int place) {}

        @Override
        public void look(int from, int until) {
            int verse = passage.verseAt(from) + 2;
            // The first half of the verse is recited.
            int start = passage.startOf(verse);
            int place = (start + passage.endOf(verse)) / 2;
            screen.accept(new VoiceFollower.Answer(place, new Band(start, place), true, false));
        }
    }

    @Test
    public void settings() throws Exception {
        draw("settings", new Intent(app, SettingsActivity.class));
        draw(
                "settings_sizes",
                new Intent(app, SettingsActivity.class),
                screen -> screen.findViewById(R.id.scroll).scrollTo(0, 100_000));
    }

    @Test
    public void prayers() throws Exception {
        app.settings().setCallMode(Call.FAJR, CallMode.SOUND);
        app.settings().setCallMode(Call.MAGHRIB, CallMode.VIBRATE);
        draw("prayers", new Intent(app, PrayersActivity.class));
    }

    /** AC-060-5. */
    @Test
    public void asrOfTheSchools() throws Exception {
        app.settings().setHanafiAsr(true);
        draw(
                "prayers_asr",
                new Intent(app, PrayersActivity.class),
                screen -> screen.findViewById(R.id.asr).performClick());
    }

    /** FR-066: the sheet of a prayer, and the one of sunrise without a reminder. */
    @Test
    public void callOfOnePrayer() throws Exception {
        app.settings().setCallMode(Call.FAJR, CallMode.SOUND);
        app.settings().setReminderLead(Call.FAJR, 30);
        Intent prayers = new Intent(app, PrayersActivity.class);
        draw("prayer_sheet", prayers, screen -> touchRow(screen, Prayer.FAJR));
        draw("prayer_sheet_sunrise", prayers, screen -> touchRow(screen, Prayer.SUNRISE));
    }

    static void touchRow(Activity screen, Prayer prayer) {
        screen.<ViewGroup>findViewById(R.id.times).getChildAt(prayer.ordinal()).performClick();
    }

    /** AC-064-1: a few minutes before Maghrib, then after it. */
    @Test
    public void beforeAndAfterAPrayer() throws Exception {
        PrayerClock clock = Reminder.clock(app);
        Instant noon = Instant.parse("2027-02-11T12:00:00Z");
        Instant maghrib = clock.after(noon, one -> one.prayer() == Prayer.MAGHRIB).instant();
        app.setClock(Clock.fixed(maghrib.minusSeconds(2833), ZoneId.of("Africa/Algiers")));
        draw("prayers_ahead", new Intent(app, PrayersActivity.class));
        draw("home_ahead", new Intent(app, HomeActivity.class));
        // AC-064-3: the sun does not hide the next prayer.
        app.setClock(Clock.fixed(maghrib.minusSeconds(900), ZoneId.of("Africa/Algiers")));
        draw("prayers_close", new Intent(app, PrayersActivity.class));
        app.setClock(Clock.fixed(maghrib.plusSeconds(312), ZoneId.of("Africa/Algiers")));
        draw("prayers_started", new Intent(app, PrayersActivity.class));
        draw("home_started", new Intent(app, HomeActivity.class));
    }

    /**
     * AC-064-5: in the morning, the line is wide at the sun and thin at Fajr. On Friday, the next
     * prayer is Jumu'ah.
     */
    @Test
    public void theSunGoesUp() throws Exception {
        Instant morning = Instant.parse("2027-02-12T09:10:00Z");
        app.setClock(Clock.fixed(morning, ZoneId.of("Africa/Algiers")));
        draw("prayers_morning", new Intent(app, PrayersActivity.class));
    }

    @Test
    public void adhan() throws Exception {
        draw("adhan_off", new Intent(app, AdhanActivity.class));
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS);
        app.settings().setCallMode(Call.FAJR, CallMode.SOUND);
        app.settings().setCallMode(Call.DHUHR, CallMode.VIBRATE);
        app.settings().setCallMode(Call.MAGHRIB, CallMode.SOUND);
        app.settings().setNextPrayerShown(true);
        draw("adhan", new Intent(app, AdhanActivity.class));
        draw("adhan_voices", new Intent(app, AdhanSoundActivity.class));
        app.settings().setOwnAdhan(false, new OwnAdhan("Masjid an-Nabawi", "content://media/1"));
        app.settings().setOwnAdhan(true, new OwnAdhan("Makkah, Fajr", "content://media/2"));
        app.settings().setCallVoice(Settings.OWN);
        draw("adhan_own", new Intent(app, AdhanSoundActivity.class));
    }

    @Test
    public void reminders() throws Exception {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS);
        app.settings().setReminderLead(Call.FAJR, 30);
        app.settings().setReminderLead(Call.MAGHRIB, 10);
        draw("reminders", new Intent(app, RemindersActivity.class));
    }

    /** AC-040-2. */
    @Test
    public void readerChoices() throws Exception {
        Intent reader = new Intent(app, ReaderActivity.class).putExtra("verse", 300);
        draw("reader_surahs", reader, screen -> screen.findViewById(R.id.surah).performClick());
        draw("reader_page", reader, screen -> screen.findViewById(R.id.page).performClick());
    }

    @Test
    public void city() throws Exception {
        draw("city", new Intent(app, CityActivity.class));
        draw(
                "city_none",
                new Intent(app, CityActivity.class),
                screen -> screen.<TextView>findViewById(R.id.search).setText("zzz"));
        draw(
                "city_world",
                new Intent(app, CityActivity.class),
                screen -> screen.<TextView>findViewById(R.id.search).setText("مك"));
    }

    /** FR-063, as Android puts it among the notifications. */
    @Test
    public void nextPrayerNotification() throws Exception {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS);
        app.settings().setNextPrayerShown(true);
        draw(
                "notification",
                new Intent(app, SettingsActivity.class),
                screen -> {
                    NextPrayer.refresh(app);
                    NotificationManager shown = app.getSystemService(NotificationManager.class);
                    Notification next = shadowOf(shown).getAllNotifications().get(0);
                    FrameLayout place = new FrameLayout(screen);
                    place.setPadding(48, 200, 48, 0);
                    place.addView(next.contentView.apply(screen, place));
                    screen.setContentView(place);
                });
    }

    @Test
    public void qiblaWithoutACompass() throws Exception {
        draw("qibla", new Intent(app, QiblaActivity.class));
    }

    /** AC-070-2: a rough compass says how wrong it may be, and a poor one never says ahead. */
    @Test
    public void qiblaWithACompass() throws Exception {
        FakeCompass compass = new FakeCompass(app);
        Intent qibla = new Intent(app, QiblaActivity.class);
        draw("qibla_rough", qibla, screen -> compass.read(30));
        draw("qibla_poor", qibla, screen -> compass.read(60, 103));
        draw("qibla_ahead", qibla, screen -> compass.read(10, 103));
    }

    @Test
    public void prepareTarawih() throws Exception {
        long khatma = demoKhatma();
        draw("prepare", new Intent(app, PrepareActivity.class).putExtra("khatmaId", khatma));
    }

    /** A prayer outside a khatma: a long surah in one rak'a, then a short one. */
    @Test
    public void prepareChosenVerses() throws Exception {
        app.recalls().set(Settings.GUEST, 112, true);
        Intent now = new Intent(app, PrepareActivity.class).putExtra("khatmaId", -1L);
        draw("prepare_chosen", now, screen -> screen.findViewById(R.id.mode_prayer).performClick());
        app.settings().setStartVerse(255);
        draw("prepare_place", now);
        draw("known_surahs", new Intent(app, KnownSurahsActivity.class));
    }

    /** AC-050-3, at Dhuhr, when there is one more thing to say. */
    @Test
    public void prepareInOneView() throws Exception {
        app.setClock(
                Clock.fixed(Instant.parse("2027-02-11T12:30:00Z"), ZoneId.of("Africa/Algiers")));
        Intent now = new Intent(app, PrepareActivity.class).putExtra("khatmaId", -1L);
        ActivityAction<Activity> bars = WindowScreenshotTest::showPhoneBars;
        ActivityAction<Activity> check = ScreenshotTest::seesTheNoticeWithoutScrolling;
        draw("prepare_dhuhr_ar_dark", now, bars, "ar-rDZ" + PHONE, Settings.Theme.DARK, check);
        draw("prepare_dhuhr_en_light", now, bars, "en" + PHONE, Settings.Theme.LIGHT, check);
    }

    /** AC-050-4, at two metres, with the verse whose first line has the lowest mark of all. */
    @Test
    public void prepareForALongDistance() throws Exception {
        app.settings().setTarawihSize(Settings.TARAWIH_SIZE_MAX);
        app.settings().setStartVerse(5262);
        draw(
                "prepare_far_en_light",
                new Intent(app, PrepareActivity.class).putExtra("khatmaId", -1L),
                screen -> {},
                "en" + PHONE,
                Settings.Theme.LIGHT,
                ScreenshotTest::seesAWholeLine);
    }

    private static void seesAWholeLine(Activity activity) {
        TextView verse = activity.findViewById(R.id.first_verse);
        Layout lines = verse.getLayout();
        Rect ink = new Rect();
        verse.getPaint()
                .getTextBounds(lines.getText(), 0, lines.getLineEnd(0), ink); // From the baseline.
        int lowest = lines.getLineBaseline(0) + ink.bottom;
        assertTrue(lowest <= activity.findViewById(R.id.preview).getHeight());
    }

    /** Between the bars of the phone. The notice is the last of the things to see. */
    private static void seesTheNoticeWithoutScrolling(Activity activity) {
        Rect notice = new Rect();
        Rect start = new Rect();
        View line = activity.findViewById(R.id.notice);
        assertTrue(line.getGlobalVisibleRect(notice));
        activity.findViewById(R.id.bottom).getGlobalVisibleRect(start);
        assertEquals(line.getHeight(), notice.height());
        assertTrue(notice.bottom <= start.top);
    }

    /** FR-058: during the prayer, and the two questions after it. */
    @Test
    public void everydayPrayer() throws Exception {
        List<Surah> surahs = app.quran().index().surahs();
        Night night = Night.chosen(List.of(surahs.get(112).part(), surahs.get(113).part()), 6214);
        app.drafts()
                .save(new PrayerDraft(0, 0, 0, night, 0, 0, app.instant(), app.instant(), null));
        draw("tarawih_everyday", new Intent(app, TarawihActivity.class).putExtra("userId", 0L));
        draw(
                "summary_everyday",
                new Intent(app, SummaryActivity.class).putExtra("userId", 0L),
                screen -> screen.findViewById(R.id.by_heart).performClick());
    }

    /** FR-058: after a reading from any place. */
    @Test
    public void summaryOfAPlace() throws Exception {
        Night night = Night.chosen(List.of(), app.quran().index().verses());
        app.drafts()
                .save(new PrayerDraft(0, 0, 0, night, 254, 0, app.instant(), app.instant(), null));
        draw("summary_place", new Intent(app, SummaryActivity.class).putExtra("userId", 0L));
    }

    @Test
    public void tarawih() throws Exception {
        startPrayer(demoKhatma(), 0, 0);
        draw("tarawih", new Intent(app, TarawihActivity.class).putExtra("userId", me()));
    }

    /** The steady pace: a band behind the verse to recite, and the mark where the rak'a stops. */
    @Test
    public void tarawihAtAMark() throws Exception {
        long khatma = demoKhatma();
        Night night = new Night(6208, 6214, List.of(6209, 6214));
        app.drafts()
                .save(
                        new PrayerDraft(
                                me(), khatma, 29, night, 0, 0, app.instant(), app.instant(), null));
        app.settings().setAdvance(Settings.Advance.SCROLL);
        draw("tarawih_mark", new Intent(app, TarawihActivity.class).putExtra("userId", me()));
    }

    @Test
    public void summary() throws Exception {
        startPrayer(demoKhatma(), 40, 6);
        draw("summary", new Intent(app, SummaryActivity.class).putExtra("userId", me()));
        draw("home_unconfirmed", new Intent(app, HomeActivity.class));
    }

    // A daily khatma: no night, no prayer and no rak'at anywhere.

    @Test
    public void dailyHomeForAGuest() throws Exception {
        aDayInJune();
        draw("daily_home_guest", new Intent(app, HomeActivity.class));
    }

    @Test
    public void dailyHome() throws Exception {
        demoDailyKhatma();
        draw("daily_home", new Intent(app, HomeActivity.class));
    }

    @Test
    public void dailyKhatma() throws Exception {
        long khatma = demoDailyKhatma();
        draw("daily_khatma", new Intent(app, KhatmaActivity.class).putExtra("khatmaId", khatma));
    }

    @Test
    public void dailyForm() throws Exception {
        aDayInJune();
        demoAccount();
        draw("daily_form", new Intent(app, KhatmaFormActivity.class));
    }

    @Test
    public void dailyPrepare() throws Exception {
        long khatma = demoDailyKhatma();
        draw("daily_prepare", new Intent(app, PrepareActivity.class).putExtra("khatmaId", khatma));
    }

    @Test
    public void dailySummary() throws Exception {
        startPrayer(demoDailyKhatma(), 9, 0);
        draw("daily_summary", new Intent(app, SummaryActivity.class).putExtra("userId", me()));
        draw("daily_home_unconfirmed", new Intent(app, HomeActivity.class));
    }

    private void draw(String name, Intent screen) throws Exception {
        draw(name, screen, activity -> {});
    }

    /** {@code action} does what the person does before the image is taken. */
    private void draw(String name, Intent screen, ActivityAction<Activity> action)
            throws Exception {
        draw(name + "_ar_dark", screen, action, "ar-rDZ" + PHONE, Settings.Theme.DARK);
        draw(name + "_en_light", screen, action, "en" + PHONE, Settings.Theme.LIGHT);
    }
}
