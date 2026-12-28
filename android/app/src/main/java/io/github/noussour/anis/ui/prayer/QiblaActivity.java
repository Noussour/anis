package io.github.noussour.anis.ui.prayer;

import android.graphics.Rect;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.Surface;
import android.view.View;
import android.widget.TextView;
import androidx.annotation.Nullable;
import androidx.constraintlayout.widget.ConstraintSet;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import io.github.noussour.anis.R;
import io.github.noussour.anis.databinding.ActivityQiblaBinding;
import io.github.noussour.anis.domain.City;
import io.github.noussour.anis.domain.Qibla;
import io.github.noussour.anis.ui.Fold;
import io.github.noussour.anis.ui.Room;
import io.github.noussour.anis.ui.Screen;
import io.github.noussour.anis.ui.Words;
import io.github.noussour.anis.ui.sky.WideScene;

/**
 * Direction of the Kaaba from the chosen city. The compass gives the magnetic north, and the
 * declination of the place turns it into the true north.
 */
public class QiblaActivity extends Screen implements SensorEventListener {
    /**
     * Above this error, in degrees, the words ask to move the phone and never say that the qibla is
     * ahead (AC-070-2). The dial still turns: a Pixel can say 90 for a long time, and a hidden dial
     * looks broken.
     */
    private static final int LARGEST_ERROR = 35;

    /** Above this error, in degrees, the screen says how wrong the compass may be. */
    private static final int ROUGH_ERROR = 20;

    /** Place of the estimated error in the values of the sensor, in radians. */
    private static final int ERROR = 4;

    private final ConstraintSet wordsBelow = new ConstraintSet();
    private ActivityQiblaBinding views;
    private float middle = 0.5f;
    private SensorManager sensors;
    private Sensor compass;
    private double bearing;
    private double declination;
    private boolean ahead;
    private String angle = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        views = ActivityQiblaBinding.inflate(getLayoutInflater());
        show(views.getRoot(), views.toolbar);
        sensors = getSystemService(SensorManager.class);
        compass = sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        darkenStatusBar();
        wordsBelow.clone(views.found);
        views.found.addOnLayoutChangeListener(
                (view, l, t, r, b, oldL, oldT, oldR, oldB) -> findMiddle());
        place();
    }

    @Override
    protected void onFold(@Nullable Rect fold) {
        place();
    }

    /** The dial and the words, one under the other, side by side, or on each side of a fold. */
    private void place() {
        ConstraintSet places = new ConstraintSet();
        places.clone(wordsBelow);
        Rect fold = fold();
        boolean beside = fold == null ? Room.isWide(this) : Fold.upright(fold) != null;
        // Upright, the town stands under the words. A fold has no room for it.
        boolean hasTown = beside || fold == null;
        views.getRoot().setBackground(new WideScene(this, hasTown));
        int edge = getResources().getDimensionPixelSize(R.dimen.space_5);
        int foot = hasTown && !beside ? WideScene.townHeight(this) : edge;
        views.room.setPadding(edge, edge, edge, foot);
        ViewCompat.requestApplyInsets(views.getRoot()); // Tells the scene where its ground is.
        if (beside) {
            putWordsBeside(places);
        } else if (fold != null) {
            places.create(R.id.fold, ConstraintSet.HORIZONTAL_GUIDELINE);
            places.setGuidelinePercent(R.id.fold, middle);
            int gap = getResources().getDimensionPixelSize(R.dimen.space_4);
            places.connect(R.id.dial, ConstraintSet.BOTTOM, R.id.fold, ConstraintSet.TOP, gap);
            places.connect(R.id.turn, ConstraintSet.TOP, R.id.fold, ConstraintSet.BOTTOM, gap);
            places.connect(R.id.angle, ConstraintSet.TOP, R.id.turn, ConstraintSet.BOTTOM);
            places.setVerticalChainStyle(R.id.turn, ConstraintSet.CHAIN_PACKED);
        }
        places.applyTo(views.found);
    }

    /** Where the fold crosses the room of the dial and the words, from 0 to 1. */
    private void findMiddle() {
        Rect fold = fold();
        Rect room = Fold.room(views.found);
        if (fold == null || room.isEmpty() || !room.contains(fold.centerX(), fold.centerY())) {
            return;
        }
        float part =
                Fold.upright(fold) == null
                        ? (fold.centerY() - room.top) / (float) room.height()
                        : (fold.centerX() - room.left) / (float) room.width();
        if (part != middle) {
            middle = part;
            views.found.post(this::place);
        }
    }

    /** In a low window, words under the dial would leave it too small to follow. */
    private void putWordsBeside(ConstraintSet places) {
        int parent = ConstraintSet.PARENT_ID;
        places.connect(R.id.dial, ConstraintSet.BOTTOM, parent, ConstraintSet.BOTTOM);
        places.connect(R.id.dial, ConstraintSet.END, R.id.turn, ConstraintSet.START);
        places.connect(R.id.turn, ConstraintSet.START, R.id.dial, ConstraintSet.END);
        places.connect(R.id.turn, ConstraintSet.TOP, parent, ConstraintSet.TOP);
        if (fold() != null) {
            boolean rightToLeft =
                    getResources().getConfiguration().getLayoutDirection()
                            == View.LAYOUT_DIRECTION_RTL;
            int gap = getResources().getDimensionPixelSize(R.dimen.space_4);
            places.create(R.id.fold, ConstraintSet.VERTICAL_GUIDELINE);
            places.setGuidelinePercent(R.id.fold, rightToLeft ? 1 - middle : middle);
            places.connect(R.id.dial, ConstraintSet.END, R.id.fold, ConstraintSet.START, gap);
            places.connect(R.id.turn, ConstraintSet.START, R.id.fold, ConstraintSet.END, gap);
        }
        places.connect(R.id.angle, ConstraintSet.START, R.id.turn, ConstraintSet.START);
        places.connect(R.id.angle, ConstraintSet.END, R.id.turn, ConstraintSet.END);
        places.connect(R.id.angle, ConstraintSet.TOP, R.id.turn, ConstraintSet.BOTTOM);
        places.setVerticalChainStyle(R.id.turn, ConstraintSet.CHAIN_PACKED);
    }

    @Override
    protected void onResume() {
        super.onResume();
        City city = app.prayers().city(app.settings().city());
        bearing = Qibla.trueBearing(city.latitude(), city.longitude());
        declination = city.declination();
        angle = getString(R.string.qibla_angle, Math.round(bearing), new Words(this).city(city));
        views.angle.setText(angle);
        if (compass == null) {
            views.turn.setText(R.string.qibla_no_compass);
            views.dial.show(bearing, 0, false);
            views.found.setVisibility(View.VISIBLE);
        } else {
            sensors.registerListener(this, compass, SensorManager.SENSOR_DELAY_GAME);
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
        views.found.setVisibility(View.VISIBLE);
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
        boolean exact = isExact(event);
        double error = givesError(event) ? Math.toDegrees(event.values[ERROR]) : 0;
        views.dial.setError(error);
        showError(event, exact);
        showTurn(heading, exact);
    }

    /** Not every phone estimates the error. The others only give a level. */
    private static boolean isExact(SensorEvent event) {
        if (givesError(event)) {
            return Math.toDegrees(event.values[ERROR]) <= LARGEST_ERROR;
        }
        return event.accuracy >= SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM;
    }

    private static boolean givesError(SensorEvent event) {
        return event.values.length > ERROR && event.values[ERROR] >= 0;
    }

    /** FR-070: the direction comes with the accuracy of the compass. */
    private void showError(SensorEvent event, boolean exact) {
        String words = angle;
        if (givesError(event)) {
            long error = Math.round(Math.toDegrees(event.values[ERROR]));
            if (error > ROUGH_ERROR) {
                words += "\n" + getString(R.string.qibla_rough, error);
            }
        } else if (exact && event.accuracy < SensorManager.SENSOR_STATUS_ACCURACY_HIGH) {
            words += "\n" + getString(R.string.qibla_calibrate);
        }
        say(views.angle, words);
    }

    /** The compass speaks many times per second, mostly to say the same. */
    private static void say(TextView view, String words) {
        if (!words.contentEquals(view.getText())) {
            view.setText(words);
        }
    }

    /** The colours follow the phone, and the words say when the compass cannot be trusted. */
    private void showTurn(double heading, boolean exact) {
        double turn = Qibla.turn(bearing, heading);
        boolean isAhead = Qibla.isAhead(turn, ahead);
        if (exact && isAhead && !ahead) {
            views.dial.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK);
        }
        ahead = isAhead;
        int degrees = (int) Math.round(Math.abs(turn));
        String words = getString(R.string.qibla_ahead);
        if (!ahead) {
            words =
                    getString(
                            turn > 0 ? R.string.qibla_turn_right : R.string.qibla_turn_left,
                            degrees);
        }
        say(views.turn, exact ? words : getString(R.string.qibla_calibrate));
        views.dial.show(bearing, heading, ahead);
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}
}
