package dev.draconicarsenal;

/** Visual and audio timing only. A pause always ends the paid attack immediately. */
public final class StormIgnition {
    public static final int PAUSE = 8;
    public static final int NORMAL = 10;
    public static final int OVERLOADED = 8;

    private StormIgnition() {}

    public static boolean warm(long idle) {
        return idle >= 0 && idle <= PAUSE;
    }

    static boolean resume(long released, long pressed, long paid) {
        return warm((pressed >= released && pressed >= 0 ? pressed : paid) - released);
    }

    public static float afterglow(float idle) {
        return Math.max(0, Math.min(1, 1 - idle / PAUSE));
    }

    public static long visibleAge(long age, long sinceSync) {
        return Math.max(0, Math.max(age - 2, Math.min(age, sinceSync)));
    }

    // A restart gets a little travelling spark. Only a cold start or a skill gets the full flash.
    public static long pulseAge(long press, int overloadAge, boolean active, boolean discharged) {
        if (!active) return press % NORMAL;
        return (discharged ? overloadAge : press) % OVERLOADED;
    }

    public static boolean opening(long press, boolean resumed, int overloadAge, boolean discharged) {
        return discharged ? overloadAge < 5 : !resumed && press < 5;
    }

    // The two original arcs retain their phases. Only the new one unfurls along the path.
    public static float thirdArc(float age, double fraction) {
        return (float) Math.max(0, Math.min(1, age * (4.0 / 3) - 3 * fraction));
    }
}
