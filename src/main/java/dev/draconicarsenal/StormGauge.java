package dev.draconicarsenal;

/** A shared view of the server's overload lockout and reserve. Mark progress stays on the reticle. */
public record StormGauge(Phase phase, float fraction, int seconds, float reserve) {
    public enum Phase { HIDDEN, CHARGING, READY, ACTIVE, RECHARGING }

    private static final int RECOVERY = StormFlow.RECHARGE - StormFlow.OVERLOAD;
    private static final StormGauge HIDDEN = new StormGauge(Phase.HIDDEN, 0, 0, 0);
    private static final StormGauge READY = new StormGauge(Phase.READY, 1, 0, 1);

    public static StormGauge resolve(long ticksUntilReady, boolean spraying, boolean hasBothMarks, int chargeTicks) {
        int remaining = (int) Math.min(StormFlow.RECHARGE, Math.max(0, ticksUntilReady));
        if (remaining > RECOVERY) {
            int active = remaining - RECOVERY;
            return new StormGauge(Phase.ACTIVE, active / (float) StormFlow.OVERLOAD, secondsLeft(active), 0);
        }
        float reserve = Math.max(0, Math.min(1, chargeTicks / (float) StormFlow.FULL_CHARGE));
        if (remaining > 0) {
            return new StormGauge(Phase.RECHARGING, 1 - remaining / (float) RECOVERY, secondsLeft(remaining), reserve);
        }
        if (!spraying) return HIDDEN;
        if (StormFlow.ready(remaining, true, hasBothMarks, chargeTicks)) return READY;
        return new StormGauge(Phase.CHARGING, reserve, 0, reserve);
    }

    private static int secondsLeft(int ticks) {
        return (ticks + 19) / 20;
    }
}
