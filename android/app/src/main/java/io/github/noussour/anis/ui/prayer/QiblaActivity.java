package io.github.noussour.anis.ui.prayer;

import android.content.Intent;
import android.hardware.GeomagneticField;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.view.Surface;
import android.view.View;
import androidx.core.content.ContextCompat;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ActivityQiblaBinding;
import io.github.noussour.anis.domain.City;
import io.github.noussour.anis.domain.Qibla;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.Words;

/**
 * Direction of the Kaaba from the chosen city. The compass gives the magnetic north, and the
 * declination of the place turns it into the true north.
 */
public class QiblaActivity extends Screen implements SensorEventListener {
    /** Centre of the circle in art_qibla, as a part of its height. */
    private static final float CENTRE = 104f / 200f;

    private ActivityQiblaBinding views;
    private SensorManager sensors;
    private Sensor compass;
    private double bearing;
    private float declination;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityQiblaBinding.inflate(getLayoutInflater());
        show(views.getRoot(), views.toolbar);
        sensors = getSystemService(SensorManager.class);
        compass = sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        views.compass.addOnLayoutChangeListener((view, l, t, r, b, oldL, oldT, oldR, oldB) -> {
            view.setPivotX((r - l) / 2f);
            view.setPivotY((b - t) * CENTRE);
        });
        views.city.setOnClickListener(
                view -> startActivity(new Intent(this, PrayersActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        City city = app.prayers().city(app.settings().city());
        bearing = Qibla.trueBearing(city.latitude(), city.longitude());
        declination =
                new GeomagneticField(
                                (float) city.latitude(),
                                (float) city.longitude(),
                                0,
                                app.instant().toEpochMilli())
                        .getDeclination();
        String angle = getString(R.string.qibla_angle, Math.round(bearing));
        views.angle.setText(angle);
        views.place.setText(getString(R.string.qibla_place, new Words(this).city(city)));
        if (compass == null) {
            views.compass.setRotation((float) bearing);
            views.turn.setText(angle);
            views.angle.setVisibility(View.GONE);
            views.accuracy.setText(R.string.qibla_no_compass);
        } else {
            sensors.registerListener(this, compass, SensorManager.SENSOR_DELAY_UI);
        }
    }

    /** The sensor uses battery, so it stops as soon as the screen is not in front. */
    @Override
    protected void onPause() {
        super.onPause();
        sensors.unregisterListener(this);
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        float[] rotation = new float[9];
        float[] turned = new float[9];
        float[] orientation = new float[3];
        SensorManager.getRotationMatrixFromVector(rotation, event.values);
        int x = SensorManager.AXIS_X;
        int y = SensorManager.AXIS_Y;
        switch (ContextCompat.getDisplayOrDefault(this).getRotation()) {
            case Surface.ROTATION_90 -> {
                x = SensorManager.AXIS_Y;
                y = SensorManager.AXIS_MINUS_X;
            }
            case Surface.ROTATION_180 -> {
                x = SensorManager.AXIS_MINUS_X;
                y = SensorManager.AXIS_MINUS_Y;
            }
            case Surface.ROTATION_270 -> {
                x = SensorManager.AXIS_MINUS_Y;
                y = SensorManager.AXIS_X;
            }
            default -> {}
        }
        SensorManager.remapCoordinateSystem(rotation, x, y, turned);
        SensorManager.getOrientation(turned, orientation);
        double heading = Math.toDegrees(orientation[0]) + declination;
        showTurn((int) Math.round(Qibla.turn(bearing, heading)));
        showAccuracy(event.accuracy);
    }

    private void showTurn(int degrees) {
        views.compass.setRotation(degrees);
        if (Math.abs(degrees) <= Qibla.AHEAD) {
            views.turn.setText(R.string.qibla_ahead);
        } else {
            views.turn.setText(
                    getString(
                            degrees > 0 ? R.string.qibla_turn_right : R.string.qibla_turn_left,
                            Math.abs(degrees)));
        }
    }

    /** AC-070-2. */
    private void showAccuracy(int accuracy) {
        int text =
                switch (accuracy) {
                    case SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> R.string.qibla_accuracy_good;
                    case SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM ->
                            R.string.qibla_accuracy_medium;
                    default -> R.string.qibla_accuracy_low;
                };
        views.accuracy.setText(text);
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
        showAccuracy(accuracy);
    }
}
