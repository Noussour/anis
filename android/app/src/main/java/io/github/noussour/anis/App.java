package io.github.noussour.anis;

import android.app.Application;
import android.content.Context;
import io.github.noussour.anis.data.QuranDatabase;
import io.github.noussour.anis.data.UserDatabase;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Holds the objects that live as long as the app. */
public class App extends Application {
    private final ExecutorService background = Executors.newSingleThreadExecutor();
    private QuranDatabase quran;
    private UserDatabase users;

    public static App of(Context context) {
        return (App) context.getApplicationContext();
    }

    @Override
    public void onCreate() {
        super.onCreate();
        quran = new QuranDatabase(this);
        users = new UserDatabase(this);
    }

    public QuranDatabase quran() {
        return quran;
    }

    public UserDatabase users() {
        return users;
    }

    /** Every database call and password hash runs here, never on the main thread. */
    public Executor background() {
        return background;
    }
}
