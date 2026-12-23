package dev.draconicarsenal;

/** The channel owns at most one sample of each age. No per-shot entities or unlimited history. */
public final class StormFlight {
    public static final int RANGE = 36;
    public static final int SPEED = 3;
    public static final int STEPS = RANGE / SPEED;
    private static final long PRESENT = 1L << 48;
    private static final long STOP = 1L << 49;
    private static final long CONTACT = 1L << 50;

    private StormFlight() {}

    // Signed 1/512-block offsets from the shooter's eyes, independent of world coordinates.
    private static long fixed(double v) {
        return Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(v * 512))) & 0xffffL;
    }

    static long pack(double x, double y, double z, boolean stopped, boolean hit) {
        return PRESENT | fixed(x) | fixed(y) << 16 | fixed(z) << 32
                | (stopped ? STOP : 0) | (hit ? CONTACT : 0);
    }

    public static double x(long p) { return (short) p / 512.0; }
    public static double y(long p) { return (short) (p >>> 16) / 512.0; }
    public static double z(long p) { return (short) (p >>> 32) / 512.0; }
    public static boolean stopped(long p) { return (p & STOP) != 0; }
    public static boolean hit(long p) { return (p & CONTACT) != 0; }
}
