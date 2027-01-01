package io.github.noussour.anis.ui.prayer;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.location.Location;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContract;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ActivityCityBinding;
import io.github.noussour.anis.databinding.ViewLocateBinding;
import io.github.noussour.anis.domain.Cities;
import io.github.noussour.anis.domain.City;
import io.github.noussour.anis.ui.Fields;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.Words;
import java.util.ArrayList;
import java.util.List;

/**
 * The city of the prayer times, anywhere in the world: the nearest one to the phone with one tap,
 * or one from the list. The list works without any permission (FR-065).
 */
public class CityActivity extends Screen {
    private static final String PICK = "pick";

    private ActivityCityBinding views;
    private ViewLocateBinding locate;
    private ActivityResultLauncher<String> permission;
    private CancellationSignal search;
    private Cities cities;
    private List<City> shown = List.of();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityCityBinding.inflate(getLayoutInflater());
        show(views.getRoot(), views.toolbar);
        permission =
                registerForActivityResult(
                        new ActivityResultContracts.RequestPermission(),
                        granted -> {
                            if (granted) {
                                find();
                            } else {
                                explainDenied();
                            }
                        });
        locate = ViewLocateBinding.inflate(getLayoutInflater(), views.cities, false);
        views.cities.addHeaderView(locate.getRoot(), null, false);
        locate.locate.setOnClickListener(view -> locate());
        views.cities.setOnItemClickListener((list, row, position, id) ->
                choose(shown.get(position - views.cities.getHeaderViewsCount())));
        views.search.addTextChangedListener(
                new TextWatcher() {
                    @Override
                    public void beforeTextChanged(CharSequence s, int start, int count, int to) {}

                    @Override
                    public void onTextChanged(CharSequence s, int start, int before, int count) {}

                    @Override
                    public void afterTextChanged(Editable text) {
                        showCities();
                    }
                });
        load(
                () -> {
                    String home = app.prayers().city(current()).country();
                    return new Cities(app.prayers().cities(), home, new Words(this)::country);
                },
                ready -> {
                    cities = ready;
                    showCities();
                });
        if (!isPicking() && app.settings().cityFollows() && Locator.isAllowed(this)) {
            say(R.string.city_follows);
        }
    }

    /** For a form: takes the city that is chosen, and gives the new one or null. */
    public static final class Pick extends ActivityResultContract<String, String> {
        @NonNull
        @Override
        public Intent createIntent(@NonNull Context context, String city) {
            return new Intent(context, CityActivity.class).putExtra(PICK, city);
        }

        @Override
        public String parseResult(int result, Intent data) {
            return result == RESULT_OK && data != null ? data.getStringExtra(PICK) : null;
        }
    }

    private boolean isPicking() {
        return getIntent().hasExtra(PICK);
    }

    private String current() {
        return isPicking() ? getIntent().getStringExtra(PICK) : app.settings().city();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (search != null) {
            search.cancel();
            onSearchEnd();
        }
    }

    private void showCities() {
        if (cities == null) {
            return; // Shown when the list is ready.
        }
        Words words = new Words(this);
        shown = cities.search(Fields.text(views.search));
        String home = app.prayers().city(current()).country();
        List<String> names = new ArrayList<>();
        int current = -1;
        for (City city : shown) {
            if (city.code().equals(current())) {
                current = names.size();
            }
            names.add(
                    city.country().equals(home)
                            ? words.city(city)
                            : getString(R.string.city_in, words.city(city), words.country(city)));
        }
        views.cities.setAdapter(new ArrayAdapter<>(this, R.layout.item_city, names));
        if (current >= 0) {
            views.cities.setItemChecked(current + views.cities.getHeaderViewsCount(), true);
        }
        views.nothing.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void choose(City city) {
        use(city, false);
    }

    private void use(City city, boolean follows) {
        if (isPicking()) {
            setResult(RESULT_OK, new Intent().putExtra(PICK, city.code()));
        } else {
            app.settings().setCityFollows(follows);
            Alarms.useCity(app, city.code());
        }
        finish();
    }

    private void locate() {
        if (!Locator.isAllowed(this)) {
            permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION);
        } else if (!Locator.isOn(this)) {
            offer(
                    R.string.city_off_title,
                    R.string.city_off_body,
                    new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
        } else {
            find();
        }
    }

    private void find() {
        if (!Locator.isOn(this)) {
            locate();
            return;
        }
        locate.locate.setEnabled(false);
        locate.progress.show();
        say(R.string.city_locating);
        search = new CancellationSignal();
        Locator.find(this, search, this::onPlace);
    }

    private void onPlace(Location place) {
        if (search == null || isFinishing()) {
            return; // The person left the screen meanwhile.
        }
        onSearchEnd();
        City city = place == null ? null : Locator.nearest(app, place);
        if (city == null) {
            say(place == null ? R.string.city_unknown : R.string.city_far);
            return;
        }
        String found = getString(R.string.city_found, new Words(this).city(city));
        Toast.makeText(this, found, Toast.LENGTH_LONG).show();
        use(city, true);
    }

    private void onSearchEnd() {
        search = null;
        locate.locate.setEnabled(true);
        locate.progress.hide();
        say(R.string.city_locate_why);
    }

    private void say(@StringRes int words) {
        locate.state.setText(words);
    }

    /** Android asks twice at most. Then only the settings of the phone can change the answer. */
    private void explainDenied() {
        say(R.string.city_denied);
        if (!shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_COARSE_LOCATION)) {
            offer(
                    R.string.city_denied_title,
                    R.string.city_denied,
                    new Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", getPackageName(), null)));
        }
    }

    private void offer(@StringRes int title, @StringRes int body, Intent settings) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(body)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(
                        R.string.reminder_open_settings,
                        (dialog, button) -> startActivity(settings))
                .show();
    }
}
