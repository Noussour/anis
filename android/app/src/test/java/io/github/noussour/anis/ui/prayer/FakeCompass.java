package io.github.noussour.anis.ui.prayer;

import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import org.robolectric.shadows.SensorEventBuilder;
import org.robolectric.shadows.ShadowSensor;

/** The compass of a phone that lies flat. */
public final class FakeCompass {
    private final SensorManager sensors;
    private final Sensor sensor = ShadowSensor.newInstance(Sensor.TYPE_ROTATION_VECTOR);

    /** Must exist before the screen opens. */
    public FakeCompass(Context context) {
        sensors = context.getSystemService(SensorManager.class);
        shadowOf(sensors).addSensor(sensor);
    }

    /** One reading with the top of the phone to the north, and the error that it estimates. */
    public void read(double errorDegrees) {
        read(errorDegrees, 0);
    }

    /** The top of the phone points to this angle from the magnetic north. */
    public void read(double errorDegrees, double heading) {
        double half = Math.toRadians(heading) / 2;
        float[] values = {
            0,
            0,
            (float) -Math.sin(half),
            (float) Math.cos(half),
            (float) Math.toRadians(errorDegrees)
        };
        shadowOf(sensors)
                .sendSensorEventToListeners(
                        SensorEventBuilder.newBuilder()
                                .setSensor(sensor)
                                .setValues(values)
                                .build());
    }
}
