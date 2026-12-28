package io.github.noussour.anis.data;

import android.content.Context;
import android.database.SQLException;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.io.IOException;

/**
 * Accounts, groups, khatmas and logs. The schema is shared/db/user: file number N upgrades the
 * database to version N. A released file never changes, and no upgrade drops user data.
 */
public final class UserDatabase extends SQLiteOpenHelper {
    private static final String NAME = "user.db";
    private static final String[] MIGRATIONS = {
        "0001_init.sql", "0002_khatma_kind.sql", "0003_recall.sql"
    };

    private final Context context;

    public UserDatabase(Context context) {
        super(context.getApplicationContext(), NAME, null, MIGRATIONS.length);
        this.context = context.getApplicationContext();
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        onUpgrade(db, 0, MIGRATIONS.length);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        for (int version = oldVersion; version < newVersion; version++) {
            run(context, db, "user/" + MIGRATIONS[version]);
        }
    }

    /**
     * Android runs one statement at a time. A statement ends with a semicolon at the end of a line.
     */
    static void run(Context context, SQLiteDatabase db, String path) {
        String script;
        try {
            script = Assets.text(context, path);
        } catch (IOException e) {
            throw new SQLException("cannot read " + path, e);
        }
        StringBuilder statement = new StringBuilder();
        for (String line : script.split("\n")) {
            if (line.trim().startsWith("--")) {
                continue;
            }
            statement.append(line).append('\n');
            if (line.trim().endsWith(";")) {
                db.execSQL(statement.toString());
                statement.setLength(0);
            }
        }
        if (!statement.toString().trim().isEmpty()) {
            throw new SQLException(path + ": the last statement has no semicolon");
        }
    }
}
