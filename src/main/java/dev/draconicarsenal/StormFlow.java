package dev.draconicarsenal;

/** One continuous press. All timing is in server ticks, independent of hurt resistance and frame rate. */
final class StormFlow {
    static final int DWELL = 4;
    static final int PULSE = 10;
    static final int LINGER = 60;
    static final int BOLT = 16;
    static final int FAST_BOLT = 8;
    static final int SLOW_LOCK = 40;
    static final float BOLT_DAMAGE = 8;
    static final int FULL_CHARGE = 80;
    static final int OVERLOAD = 120;
    static final int RECHARGE = 300;
    static final int CELL = 40;
    static final int NONE = -1;

    // Count contact time, never damage events. A sweep and a single target earn the same charge.
    static int chargeAfterTick(int stored, boolean directContact, boolean overloaded) {
        if (overloaded) return 0;
        return Math.min(FULL_CHARGE, Math.max(0, stored) + (directContact ? 1 : 0));
    }

    static boolean ready(long cooldown, boolean firing, boolean dual, int charge) {
        return cooldown <= 0 && firing && dual && charge >= FULL_CHARGE;
    }

    private int first = NONE;
    private int second = NONE;
    private int pending = NONE;
    private int dwell;
    private int pulseLock;
    private int strikeTicks;
    private int remaining;
    private boolean struck;
    private boolean pulsed;
    private boolean newLink, initialPulse, pinned;
    private int selection = NONE;
    private int selectedTicks, grace;

    boolean initialPulse() { return initialPulse; }
    boolean pinned() { return pinned; }
    int selection() { return pinned && !newLink && selectedTicks == DWELL ? selection : NONE; }
    int selectProgress() { return selectedTicks; }

    void unpin() {
        pinned = false;
        selection = NONE;
        selectedTicks = grace = 0;
    }

    private void track(int hit) {
        if (hit == NONE) {
            if (selectedTicks < DWELL || ++grace > 3) {
                selection = NONE;
                selectedTicks = 0;
            }
            return;
        }
        grace = 0;
        if (selection != hit) selectedTicks = 0;
        selection = hit;
        selectedTicks = Math.min(DWELL, selectedTicks + 1);
    }

    // The selected victim becomes the new single anchor. Never refund the old pulse lock.
    void collapse(int victim) {
        clear();
        first = victim;
    }

    // Absolute deadline is carried by the player, so recreating the channel cannot farm first hits.
    void inheritPulseLock(long ticksUntilPulse) {
        // advance() includes the current tick. A deadline nine ticks away must survive nine calls.
        pulseLock = ticksUntilPulse <= 0 ? 0 : 1 + (int) Math.min(PULSE, ticksUntilPulse);
    }

    /** Closest eligible takeoff along AB, quantized to one byte for client and server. */
    static int arcOrigin(double daSq, double dbSq, double lengthSq, int endRange, int midRange) {
        if (lengthSq > 1.0e-8) {
            double t = (daSq + lengthSq - dbSq) / (2 * lengthSq);
            if (t > 0 && t < 1 && daSq - lengthSq * t * t <= midRange * midRange + 1.0e-8) {
                return (int) Math.round(t * 255);
            }
        }
        if (Math.min(daSq, dbSq) > endRange * endRange) return -1;
        return daSq <= dbSq ? 0 : 255;
    }

    static int endDamage(boolean spraying, boolean overloaded) {
        return spraying ? (overloaded ? 11 : 8) : 5;
    }

    int first() { return first; }
    int second() { return second; }
    int dwell() { return dwell; }
    int preferred() { return second == NONE ? first : second; }
    boolean linked() { return second != NONE && first != second; }
    boolean focused() { return second != NONE && first == second; }
    /** Both marks discharge once. A stacked pair becomes a single damage event. */
    float dischargeDamage(int target) {
        if (target == NONE || second == NONE) return 0;
        return (target == first ? BOLT_DAMAGE : 0) + (target == second ? BOLT_DAMAGE : 0);
    }

    // The opening discharge starts a fresh interval even if a normal bolt was nearly due.
    void restartStrikes() {
        strikeTicks = 0;
    }

    int strikeTicks() { return strikeTicks; }
    static int strikeInterval(boolean overloaded) { return overloaded ? FAST_BOLT : BOLT; }
    boolean struck() { return struck; }
    boolean pulsed() { return pulsed; }

    void forget(int removed) {
        if (removed == NONE || (removed != first && removed != second)) return;
        unpin();
        newLink = false;
        first = first == removed ? second : first;
        if (first == removed) first = NONE;
        second = NONE;
        pending = NONE;
        dwell = strikeTicks = remaining = 0;
    }

    /** Four consecutive ticks on the same target place or move mark II. Only subsequent contact earns the bonus. */
    float advance(int hit, boolean overloaded) {
        return advance(hit, overloaded, false);
    }

    float advance(int hit, boolean overloaded, boolean hold) {
        pinned = hold && linked();
        if (!pinned) unpin();
        initialPulse = false;
        struck = false;
        pulsed = false;
        boolean concentrated = focused() && hit == first;
        if (concentrated && ++strikeTicks >= strikeInterval(overloaded)) {
            strikeTicks = 0;
            struck = true;
        }
        if (linked()) {
            if (hit == first || hit == second || (pinned && hit != NONE)) remaining = LINGER;
            else --remaining;
        }
        if (first == NONE) first = hit;
        if (pinned) {
            pending = NONE;
            dwell = 0;
            track(hit);
        } else if (hit == NONE || hit == second) {
            pending = NONE;
            dwell = 0;
        } else {
            if (pending != hit) dwell = 0;
            pending = hit;
            if (++dwell == DWELL) {
                second = hit;
                newLink = linked();
                pending = NONE;
                dwell = strikeTicks = 0;
                remaining = LINGER;
            }
        }
        // Resolve after moving mark II so there is never a pulse on a pair that just merged.
        if (pulseLock > 0) --pulseLock;
        pulsed = linked() && pulseLock == 0;
        if (pulsed) {
            pulseLock = PULSE;
            initialPulse = newLink;
            newLink = false;
        }
        // The last pulse belongs to the closing tick. The owner expires the link afterwards.
        if (hit == NONE) return 0;
        return (concentrated ? 0.8f : 0.5f) + (struck ? BOLT_DAMAGE : 0.0f);
    }

    boolean expired() { return linked() && remaining <= 0; }

    void clear() {
        unpin();
        initialPulse = newLink = pulsed = struck = false;
        first = second = pending = NONE;
        dwell = strikeTicks = remaining = 0;
    }
}
