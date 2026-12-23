package io.github.noussour.anis.domain;

/** Great-circle direction to the Kaaba, in degrees from true north. */
public final class Qibla {
    private static final double KAABA_LATITUDE = Math.toRadians(21.4225241);
    private static final double KAABA_LONGITUDE = 39.8261818;

    private Qibla() {}

    public static double trueBearing(double latitude, double longitude) {
        double phi = Math.toRadians(latitude);
        double delta = Math.toRadians(KAABA_LONGITUDE - longitude);
        double y = Math.sin(delta);
        double x = Math.cos(phi) * Math.tan(KAABA_LATITUDE) - Math.sin(phi) * Math.cos(delta);
        return (Math.toDegrees(Math.atan2(y, x)) + 360) % 360;
    }
}
