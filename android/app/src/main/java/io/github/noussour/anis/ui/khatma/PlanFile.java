package io.github.noussour.anis.ui.khatma;

import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import androidx.core.content.FileProvider;
import io.github.noussour.anis.R;
import io.github.noussour.anis.domain.Khatma;
import io.github.noussour.anis.domain.Schedule;
import io.github.noussour.anis.ui.Words;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/** Writes a plan to a text file and shares that file. It holds the plan, and no name or email. */
final class PlanFile {
    private static final String FOLDER = "plans";

    private PlanFile() {}

    static String text(Context context, KhatmaState state) {
        Words words = new Words(context);
        Khatma khatma = state.khatma();
        StringBuilder text =
                new StringBuilder(context.getString(R.string.share_heading, khatma.name()))
                        .append('\n')
                        .append(
                                context.getString(
                                        R.string.share_facts, khatma.nights(), khatma.rakaat()))
                        .append("\n\n");
        for (Schedule.Entry entry : state.schedule().nights()) {
            if (entry.verses() == null || entry.verses().start() == entry.verses().end()) {
                continue;
            }
            String verses =
                    words.range(state.index(), entry.verses().start(), entry.verses().end());
            text.append(
                            context.getString(
                                    R.string.share_night,
                                    entry.night(),
                                    words.day(state.dateOf(entry.night())),
                                    verses))
                    .append('\n');
        }
        return text.append('\n')
                .append(context.getString(R.string.share_footer))
                .append('\n')
                .toString();
    }

    /** Replaces the file shared before, so that old plans do not stay in the cache. */
    static Uri write(Context context, KhatmaState state) throws IOException {
        File folder = new File(context.getCacheDir(), FOLDER);
        Files.createDirectories(folder.toPath());
        File file = new File(folder, "anis-khatma.txt");
        Files.write(file.toPath(), text(context, state).getBytes(StandardCharsets.UTF_8));
        return FileProvider.getUriForFile(context, context.getPackageName() + ".files", file);
    }

    static Intent share(Context context, Uri file) {
        Intent send =
                new Intent(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_STREAM, file)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        // The system reads the permission from here.
        send.setClipData(ClipData.newRawUri(null, file));
        return Intent.createChooser(send, context.getString(R.string.khatma_share));
    }
}
