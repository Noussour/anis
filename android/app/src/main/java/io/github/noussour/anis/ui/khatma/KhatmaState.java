package io.github.noussour.anis.ui.khatma;

import io.github.noussour.anis.App;
import io.github.noussour.anis.data.MushafIndex;
import io.github.noussour.anis.domain.Khatma;
import io.github.noussour.anis.domain.KhatmaKind;
import io.github.noussour.anis.domain.Mushaf;
import io.github.noussour.anis.domain.NightLog;
import io.github.noussour.anis.domain.Planner;
import io.github.noussour.anis.domain.Schedule;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

/** Everything a screen needs to show one khatma for one person. Read it in the background. */
public record KhatmaState(
        Khatma khatma, List<NightLog> logs, Schedule schedule, int today, MushafIndex index) {

    /** Returns null when this person cannot see the khatma, for example after its deletion. */
    public static KhatmaState read(App app, long userId, long khatmaId) throws IOException {
        Khatma khatma = app.khatmas().find(userId, khatmaId);
        return khatma == null ? null : of(app, khatma, app.khatmas().logs(userId, khatmaId));
    }

    /** The active khatma of this person, or null. */
    public static KhatmaState current(App app, long userId) throws IOException {
        Khatma khatma = app.khatmas().current(userId);
        return khatma == null ? null : of(app, khatma, app.khatmas().logs(userId, khatma.id()));
    }

    /** The plan a guest sees: the whole Quran with the default values, starting today. */
    public static KhatmaState example(App app) throws IOException {
        KhatmaKind kind = KhatmaKind.usualOn(app.now().toLocalDate());
        Mushaf mushaf = app.quran().mushaf();
        Khatma khatma =
                new Khatma(
                        0,
                        "",
                        kind,
                        0,
                        null,
                        false,
                        kind.dateOf(app.now()),
                        kind.defaultNights(),
                        kind.defaultRakaat(),
                        0,
                        mushaf.last(),
                        Khatma.Status.ACTIVE,
                        "",
                        0);
        return of(app, khatma, List.of());
    }

    private static KhatmaState of(App app, Khatma khatma, List<NightLog> logs) throws IOException {
        int today = Schedule.nightNumber(khatma.kind(), khatma.firstEvening(), app.now());
        Schedule schedule = Schedule.of(new Planner(app.quran().mushaf()), khatma, logs, today);
        return new KhatmaState(khatma, logs, schedule, today, app.quran().index());
    }

    /** The plan of a guest belongs to nobody and is not saved. */
    public boolean isExample() {
        return khatma.id() == 0;
    }

    public LocalDate dateOf(int night) {
        return khatma.firstEvening().plusDays(night - 1L);
    }
}
