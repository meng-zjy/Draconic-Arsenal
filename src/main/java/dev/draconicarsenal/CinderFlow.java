package dev.draconicarsenal;

/** Pure rules shared by the release handler, the hand pose and the combat checks. */
public final class CinderFlow {
    public static final int UNIT = 4, CAPACITY = 3 * UNIT;
    public static final int SUN_LIFE = 40, EMBER_LIFE = 240, SUN_LIMIT = 8;
    public static final int FAN_LIMIT = 3, FAN_START = 2, FAN_HIT = 7;
    public static final float COLLAPSE_DAMAGE = 36;
    private static final int[] WINDUP = {0, 5, 13, 23};
    private static final float[] DIRECT = {15, 20, 38, 20};

    private CinderFlow() {}

    public static int tier(int held, int stored) {
        int tier = 0;
        while (tier < 3 && stored >= cost(tier + 1) && held >= WINDUP[tier + 1]) tier++;
        return tier;
    }

    public static boolean clicks(int held, int stored) {
        return tier(held, stored) > tier(held - 1, stored);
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

    public static double radius(double ticks) {
        return 2 + 4 * Math.min(1, Math.max(0, ticks / SUN_LIFE));
    }
}
