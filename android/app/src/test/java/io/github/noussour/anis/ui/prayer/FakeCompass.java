package io.github.noussour.anis.ui.prayer;

import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import org.robolectric.shadows.SensorEventBuilder;
import org.robolectric.shadows.ShadowSensor;

/** The compass of a phone that lies flat with its top to the north. */
public final class FakeCompass {
    private final SensorManager sensors;
    private final Sensor sensor = ShadowSensor.newInstance(Sensor.TYPE_ROTATION_VECTOR);

    /** Must exist before the screen opens. */
    public FakeCompass(Context context) {
        sensors = context.getSystemService(SensorManager.class);
        shadowOf(sensors).addSensor(sensor);
    }

    /** One reading, with the error that the phone estimates. */
    public void read(double errorDegrees) {
        float[] values = {0, 0, 0, 1, (float) Math.toRadians(errorDegrees)};
        shadowOf(sensors)
                .sendSensorEventToListeners(
                        SensorEventBuilder.newBuilder()
                                .setSensor(sensor)
                                .setValues(values)
                                .build());
    }
}
