package dev.draconicarsenal;

/** Visual and audio timing only. A pause always ends the paid attack immediately. */
public final class StormIgnition {
    public static final int PAUSE = 8;
    public static final int NORMAL = 10;
    public static final int OVERLOADED = 8;
    public static final int OUTLET_FRAMES = 8;
    public static final int PROJECTILE_STEPS = 5;
    private static final float PROJECTILE_SPEED = 1.15f;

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

    public static int outletFrame(float pulse, boolean active) {
        int period = active ? OVERLOADED : NORMAL;
        return (int) (pulse * OUTLET_FRAMES / period) % OUTLET_FRAMES;
    }

    // The visual pulse rides the confirmed stream. Spend more time on the first two
    // segments, which cover most of the screen, then accelerate towards the reticle.
    public static float projectileStep(float pulse, boolean active, int steps) {
        if (pulse < 1 || steps <= 0) return -1;
        float elapsed = (pulse - 1) * PROJECTILE_SPEED * (active ? 1.16f : 1);
        float step;
        if (steps == 1) step = elapsed / 4.2f;
        else if (elapsed < 4.2f) step = elapsed / 2.1f;
        else if (elapsed < 5.6f) step = 2 + (elapsed - 4.2f) / 1.4f;
        else step = 3 + (elapsed - 5.6f);
        return step < Math.min(steps, PROJECTILE_STEPS) ? step : -1;
    }

    // The two main arcs are two ticks apart. Keep one complete until its successor
    // reaches the target, since their tips follow different paths through the air.
    public static boolean arcVisible(double age, double fraction) {
        return fraction >= age - 3 && fraction <= .24 + .76 * age;
    }

    public static boolean opening(long press, boolean resumed, int overloadAge, boolean discharged) {
        return discharged ? overloadAge < 5 : !resumed && press < 5;
    }

    /** One frame of the muzzle animation. Travel runs from the outlet (0) to the outer edge (1). */
    public record Ring(int frame, double travel) {
        // Keep the center on the confirmed segment. Limit travel on screen even at point blank,
        // then undo perspective so the ring moves at the intended apparent speed.
        public double segmentFraction(double near, double far, double screenSpan) {
            double t = travel * Math.min(.96, .31 / screenSpan);
            return t * near / (far * (1 - t) + t * near);
        }
    }

    // Use absolute event ages, never the repeating projectile or damage clocks.
    public static Ring ring(float press, boolean resumed, float link, float overload, boolean discharged) {
        if (discharged) {
            // Let the expanding shock front clear the muzzle before pulling the arcs back.
            if (overload < 2 || overload >= 12) return null;
            float t = (overload - 2) / 10;
            return new Ring(25 + (int) (15 * t), (1 - t) * (1 - .32 * t));
        }
        if (!resumed && press >= 0 && press < 9) {
            float t = press / 9;
            return new Ring((int) (13 * t), t * (1.55 - .55 * t));
        }
        if (link < 0 || link > press) return null;
        // A close sweep can form a chain before the opening has finished.
        float age = resumed ? link : Math.min(link, press - 9);
        if (age < 0 || age >= 8) return null;
        float t = age / 8;
        return new Ring(13 + (int) (12 * t), .07 + .86 * t);
    }

    // The two original arcs retain their phases. Only the new one unfurls along the path.
    public static float thirdArc(float age, double fraction) {
        return (float) Math.max(0, Math.min(1, age * (4.0 / 3) - 3 * fraction));
    }
}
