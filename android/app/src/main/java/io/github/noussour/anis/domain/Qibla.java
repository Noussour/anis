package io.github.noussour.anis.domain;

/** Great-circle direction to the Kaaba, in degrees from true north. */
public final class Qibla {
    private static final double KAABA_LATITUDE = Math.toRadians(21.4225241);
    private static final double KAABA_LONGITUDE = 39.8261818;

    /** The person faces the Kaaba within this many degrees. */
    public static final int AHEAD = 3;

    private Qibla() {}

    /** Degrees to turn from {@code heading}, positive to the right, never more than half a turn. */
    public static double turn(double bearing, double heading) {
        double turn = (bearing - heading) % 360;
        if (turn > 180) {
            return turn - 360;
        }
        return turn < -180 ? turn + 360 : turn;
    }

    public static double trueBearing(double latitude, double longitude) {
        double phi = Math.toRadians(latitude);
        double delta = Math.toRadians(KAABA_LONGITUDE - longitude);
        double y = Math.sin(delta);
        double x = Math.cos(phi) * Math.tan(KAABA_LATITUDE) - Math.sin(phi) * Math.cos(delta);
        return (Math.toDegrees(Math.atan2(y, x)) + 360) % 360;
    }
}
