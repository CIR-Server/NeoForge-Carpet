package neoforge_carpet.compat;

/** Server-side Cataclysm beam travel budget in blocks. */
public final class LaserRange {
    public static final String KEY = "neoforge_carpet:laser_distance";
    public static final double LIMIT = 1000.0;

    private LaserRange() {}

    /** A zero result removes the beam before any collision lookup. */
    public static double stepScale(double distance, double step) {
        if (!Double.isFinite(distance) || distance < 0 || distance > LIMIT
                || !Double.isFinite(step) || step < 0 || step > LIMIT) return 0;
        double remaining = LIMIT - distance;
        return step <= remaining ? 1.0 : remaining / step;
    }
}
