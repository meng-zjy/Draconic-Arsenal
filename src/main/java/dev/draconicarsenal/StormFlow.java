package dev.draconicarsenal;

import java.util.Arrays;

/** Stable mark slots keep the network and the client in sync while the aim moves. */
final class StormFlow {
    static final int DWELL = 4;
    static final int PULSE = 10;
    static final int LINGER = 60;
    static final int BOLT = 16;
    static final int FAST_BOLT = 8;
    static final int RECALL = 48;
    static final int SLOW_LOCK = 40;
    static final float BOLT_DAMAGE = 8;
    static final int FULL_CHARGE = 80;
    static final int OVERLOAD = 120;
    static final int RECHARGE = 300;
    static final int CELL = 40;
    static final int NONE = -1;
    static final int MARKS = 5;
    static final int TEMP = 3;

    static int chargeAfterTick(int stored, boolean directContact, boolean overloaded) {
        if (overloaded) return 0;
        return Math.min(FULL_CHARGE, Math.max(0, stored) + (directContact ? 1 : 0));
    }

    static boolean ready(long cooldown, boolean firing, boolean marked, int charge) {
        return cooldown <= 0 && firing && marked && charge >= FULL_CHARGE;
    }

    static float pulseDamage(int connected, boolean spraying, boolean overloaded) {
        if (!spraying) return 5;
        // Preserve two-target damage, taper per target as the group grows.
        return switch (connected) {
            case 1, 2 -> overloaded ? 11 : 8;
            case 3 -> overloaded ? 9 : 7;
            case 4 -> overloaded ? 8 : 6.5f;
            default -> overloaded ? 7.4f : 6;
        };
    }

    static int biteDamage(int mainCount) {
        return mainCount < 2 ? 0 : 12 + 3 * (Math.min(MARKS, mainCount) - 2);
    }

    private final int[] ids = new int[MARKS];
    private final long[] touched = new long[MARKS];
    private long sequence;
    private int remaining, focus = NONE, dwell, focusedTicks, strikeTicks;
    private boolean struck;
    private long pulseAt, recallAt;

    StormFlow() { Arrays.fill(ids, NONE); }

    int id(int slot) { return ids[slot]; }
    int slot(int target) {
        if (target != NONE) for (int i = 0; i < MARKS; i++) if (ids[i] == target) return i;
        return NONE;
    }

    boolean marked() { return remaining > 0; }
    int preferred() { return focus; }
    int dwell() { return dwell; }
    boolean struck() { return struck; }
    boolean pulseReady(long now) { return now >= pulseAt; }
    long pulse(long now) { return pulseAt = now + PULSE; }
    long recall(long now) { return recallAt = now + RECALL; }
    void deadlines(long pulse, long recall) { pulseAt = pulse; recallAt = recall; }
    boolean canRecall(long now) { return struck && focusedTicks >= BOLT && now >= recallAt; }
    void restartStrikes() { strikeTicks = 0; }

    void mark(int target) {
        if (target == NONE) return;
        int index = slot(target);
        if (index == NONE) {
            index = 0;
            for (int i = 1; i < MARKS; i++) if (touched[i] < touched[index]) index = i;
            ids[index] = target;
        }
        touched[index] = ++sequence;
        remaining = LINGER;
    }

    void forget(int index) {
        if (focus == ids[index]) breakFocus();
        ids[index] = NONE;
        touched[index] = 0;
        for (int id : ids) if (id != NONE) return;
        remaining = 0;
    }

    void breakFocus() {
        focus = NONE;
        dwell = focusedTicks = strikeTicks = 0;
        struck = false;
    }

    // Multiple paid shots can arrive together. Only the newest advances focus and reserve.
    float advance(int hit, boolean overloaded, boolean grazed) {
        struck = false;
        if (hit != focus || hit == NONE) breakFocus();
        if (hit == NONE) {
            if (!grazed && remaining > 0 && --remaining == 0) {
                Arrays.fill(ids, NONE);
                Arrays.fill(touched, 0);
            }
            return 0;
        }
        mark(hit);
        focus = hit;
        if (dwell < DWELL) {
            dwell++;
            return .5f;
        }
        ++focusedTicks;
        if (++strikeTicks >= (overloaded ? FAST_BOLT : BOLT)) {
            strikeTicks = 0;
            struck = true;
        }
        return .8f;
    }
}
