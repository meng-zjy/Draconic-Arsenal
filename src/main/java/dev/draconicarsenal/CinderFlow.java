package dev.draconicarsenal;

/** Pure rules shared by the release handler, the hand pose and the combat checks. */
public final class CinderFlow {
    public static final int UNIT = 4, CAPACITY = 3 * UNIT;
    public static final int SUN_GROWTH = 60, SUN_LIFE = SUN_GROWTH + 10, SUN_LIMIT = 8;
    public static final int SUN_BURST = 26, EMBER_LIFE = 240;
    public static final int DROP = 8;
    public static final int FAN_LIMIT = 3, FAN_START = 2, FAN_HIT = 7;
    // -1 means idle. A press and release in the same tick is a valid first-tier shot.
    private static final int[] WINDUP = {0, 0, 9, 18};
    private static final float[] DIRECT = {15, 20, 38, 20};

    private CinderFlow() {}

    public static int tier(int held, int stored) {
        int tier = 0;
        while (tier < 3 && stored >= cost(tier + 1) && held >= WINDUP[tier + 1]) tier++;
        return tier;
    }

    public static double fanProgress(double age) {
        return Math.max(0, Math.min(1, (age - FAN_START) / (FAN_HIT - FAN_START)));
    }

    public static int cost(int tier) { return tier * UNIT; }
    public static float direct(int tier) { return DIRECT[tier]; }
    public static double speed(int tier) { return tier == 2 ? 2.55 : 3.0; }
    public static int pellets(int tier) { return tier < 2 ? 5 : 1; }

    // Payment is per volley, never per pellet. A later kill may only add the missing bonus.
    public static int reward(int tier, boolean hit, boolean burning, boolean killed, boolean hot) {
        if (!hit) return 0;
        if (tier == 2) return UNIT / 2;
        if (tier != 0) return 0;
        return burning || killed || hot ? 3 : 2;
    }

    public static int clamp(int heat) { return Math.max(0, Math.min(CAPACITY, heat)); }

    public static int accepted(int stored, int incoming) {
        return Math.min(CAPACITY - clamp(stored), Math.max(0, incoming));
    }

    public static double growth(double ticks) { return Math.min(1, Math.max(0, ticks / SUN_GROWTH)); }
    // Automatic closure winds up before the damage tick. A manual close keeps its instant hit
    // and compresses any remaining motion into the next four ticks. Never rewind a partial fall.
    public static double fallClock(double held, double closed) {
        double start = Math.min(DROP, held - (SUN_LIFE - DROP));
        if (closed < 0) return start;
        double remaining = DROP - Math.max(start, 0);
        double duration = Math.min(4, remaining);
        if (closed >= duration) return DROP + closed - duration;
        return DROP - remaining * (1 - closed / duration);
    }
    public static double radius(double ticks) { return 2 + 6 * growth(ticks); }
    public static float collapseDamage(double ticks) { return (float)(28 + 12 * growth(ticks)); }
}
