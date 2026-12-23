package dev.draconicarsenal;

/** Deterministic server-tick regression checks with no client, game world, or network. */
public final class StormFlowChecks {
    private static void require(boolean result, String message) {
        if (!result) throw new AssertionError(message);
    }

    private static float hold(StormFlow flow, int target, int ticks, boolean overloaded) {
        float amount = 0;
        for (int tick = 0; tick < ticks; ++tick) amount += flow.advance(target, overloaded);
        return amount;
    }

    public static void main(String[] args) {
        checkChain();
        checkCollapse();
        checkFlight();
        checkOverloadMeter();
        StormFlow flow = new StormFlow();
        float total = flow.advance(1, false);
        require(flow.first() == 1 && flow.second() == StormFlow.NONE && flow.dwell() == 1,
                "First hit immediately marks and counts towards focus");
        total += hold(flow, 1, 2, false);
        require(!flow.focused() && flow.dwell() == 3, "No focus before the fourth contact tick");
        require(flow.dischargeDamage(1) == 0, "One mark cannot discharge");
        total += flow.advance(1, false);
        require(flow.focused() && total == 2, "Earn the focus without retroactive damage");
        total += hold(flow, 1, 15, false);
        require(!flow.struck() && flow.strikeTicks() == 15, "No early lightning");
        total += flow.advance(1, false);
        require(flow.struck() && flow.strikeTicks() == 0, "First strike at tick 20 restarts the crest");
        total += hold(flow, 1, 32, false);
        require(Math.abs(total - 64.4f) < .001f, "Damage after 2.6 seconds");
        hold(flow, 1, 15, false);
        flow.restartStrikes();
        hold(flow, 1, 7, true);
        require(!flow.struck() && flow.strikeTicks() == 7, "No second strike on top of the discharge");
        hold(flow, 1, 1, true);
        require(flow.struck(), "Overload halves the lightning interval");

        hold(flow, 1, 3, true);
        hold(flow, StormFlow.NONE, 4, true);
        require(flow.strikeTicks() == 3, "A miss pauses the crest");
        hold(flow, 1, 5, true);
        require(flow.struck() && flow.strikeTicks() == 0, "Overload strike on the eighth direct tick");
        hold(flow, 2, 3, true);
        require(flow.focused(), "Brief crossing must not steal the focus");
        flow.advance(StormFlow.NONE, true);
        flow.advance(2, true);
        require(flow.focused() && flow.dwell() == 1, "Lost contact resets the pending mark");
        hold(flow, 2, 3, true);
        require(flow.first() == 1 && flow.second() == 2, "Transfer without releasing");
        require(flow.dischargeDamage(1) == 8 && flow.dischargeDamage(2) == 8, "One lightning hit per endpoint");
        flow.forget(1);
        require(flow.dischargeDamage(2) == 0, "A lost endpoint cancels the discharge");
        require(flow.first() == 2 && flow.second() == StormFlow.NONE, "Survivor keeps only one mark");
        flow.clear();

        flow.advance(1, false);
        for (int id = 2; id <= 4; ++id) {
            hold(flow, id, 3, false);
            require(flow.second() == StormFlow.NONE && flow.dwell() == 3, "Separate grazes cannot combine");
        }
        hold(flow, 5, 3, false);
        require(!flow.linked(), "A three-tick graze cannot make a chain");
        flow.advance(5, false);
        require(flow.first() == 1 && flow.second() == 5, "Sweep keeps both outer targets");
        require(flow.pulsed(), "First pulse on link creation");
        int pulses = 0;
        for (int tick = 1; tick <= 60; ++tick) {
            flow.advance(StormFlow.NONE, false);
            if (flow.pulsed()) ++pulses;
            require(flow.expired() == (tick == 60), "Link duration");
        }
        require(pulses == 6, "Six pulses in the lingering chain");
        flow.clear();
        hold(flow, 1, 4, false);
        hold(flow, 2, 4, false);
        hold(flow, 3, 3, false);
        require(flow.first() == 1 && flow.second() == 2, "The old link survives a graze");
        flow.advance(3, false);
        require(flow.first() == 1 && flow.second() == 3, "Swap endpoints after four ticks");
        hold(flow, 1, 3, false);
        require(flow.linked() && flow.second() == 3, "Do not merge early on return");
        flow.advance(1, false);
        require(flow.focused() && !flow.pulsed(), "Return to the first mark without a duplicate pulse");
        flow.forget(1);
        require(flow.first() == StormFlow.NONE && flow.second() == StormFlow.NONE, "Dead focus must release both marks");
        System.out.println("Stormcall 4-tick focus and transfer, damage, overload, death and expiry checks passed.");
    }

    private static void checkChain() {
        StormFlow chain = new StormFlow();
        chain.advance(1, false);
        hold(chain, 2, 4, false);
        require(chain.pulsed(), "A four-tick sweep closes instantly");
        hold(chain, 3, 4, true);
        require(chain.linked() && !chain.pulsed(), "Moving a link cannot refresh its damage");
        chain.clear();
        chain.advance(1, true);
        hold(chain, 2, 4, true);
        require(!chain.pulsed(), "Release cannot reset the pulse clock");
        chain.advance(2, true);
        require(chain.pulsed(), "Next pulse exactly ten ticks later");
        chain = new StormFlow();
        chain.inheritPulseLock(9);
        chain.advance(1, false);
        hold(chain, 2, 4, false);
        require(!chain.pulsed(), "New channel carries old pulse deadline");
        for (int tick = 5; tick < 9; tick++) {
            chain.advance(2, false);
            require(!chain.pulsed(), "An inherited deadline must not fire one tick early");
        }
        chain.advance(2, false);
        require(chain.pulsed(), "Inherited deadline reached");
        require(StormFlow.endDamage(true, false) == 8 && StormFlow.endDamage(true, true) == 11
                && StormFlow.endDamage(false, true) == 5, "Endpoint and residual damage");
        // A and B are 24 blocks apart. The midpoint at z=5 lies outside both spheres.
        require(StormFlow.arcOrigin(169,169,576,10,5)==128, "Midpoint reach");
        require(StormFlow.arcOrigin(170,170,576,10,5)==-1, "Outside the middle strip");
        require(StormFlow.arcOrigin(100,1156,576,10,5)==0, "Left tip");
        require(StormFlow.arcOrigin(1156,100,576,10,5)==255, "Right tip");
        require(StormFlow.arcOrigin(101,1157,576,10,5)==-1, "Outside both spheres");
        require(StormFlow.arcOrigin(1,1,0,10,5)==0, "Overlapping enemies");
    }

    private static void checkFlight() {
        require(StormFlight.SPEED * StormFlight.STEPS == StormFlight.RANGE, "Final step ends at range");
        require(StormFlight.STEPS == 12, "One bounded channel per shooter");
        require(StormFlight.pack(0, 0, 0, false, false) != 0, "Origin and empty slot differ");
        require(!StormFlight.hit(0) && !StormFlight.stopped(0), "Empty slots have no collision");
        for (int i = -360; i <= 360; i++) {
            double value = i / 10.0;
            boolean block = i % 3 == 0, hit = i % 3 == 1;
            long p = StormFlight.pack(value, -value, value / 3, block || hit, hit);
            require(Math.abs(StormFlight.x(p) - value) < .001 && Math.abs(StormFlight.y(p) + value) < .001
                    && Math.abs(StormFlight.z(p) - value / 3) < .001, "Signed flight path precision");
            require(StormFlight.hit(p) == hit && StormFlight.stopped(p) == (block || hit), "Block vs mob vs flying");
        }
        System.out.println("Stormcall flight bounds, coordinates and collisions passed.");
    }

    private static void checkOverloadMeter() {
        require(StormGauge.resolve(0, false, true, 80).phase() == StormGauge.Phase.HIDDEN,
                "Lingering marks must not advertise an unavailable skill");
        int charge = 0;
        for (int tick = 1; tick <= 80; tick++) {
            charge = StormFlow.chargeAfterTick(charge, true, false);
            StormGauge gauge = StormGauge.resolve(0, true, true, charge);
            require(gauge.fraction() == tick / 80f, "Wings track accumulated contact");
            require((gauge.phase() == StormGauge.Phase.READY) == (tick == 80), "No early activation");
            require(StormFlow.ready(0, true, true, charge) == (tick == 80), "Server and meter agree");
            for (int gap = 0; gap < 10; gap++) {
                charge = StormFlow.chargeAfterTick(charge, false, false);
                require(charge == tick, "Misses and lingering chains cannot build or consume charge");
            }
        }
        require(StormFlow.chargeAfterTick(80, true, false) == 80, "Cap the reserve");
        require(StormFlow.chargeAfterTick(80, true, true) == 0, "No charging during an overload");
        require(!StormFlow.ready(1, true, true, 80), "Cannot bypass recovery");
        require(!StormFlow.ready(0, false, true, 80), "Cannot cast after release");
        require(!StormFlow.ready(0, true, false, 80), "Full reserve still requires both marks");
        StormGauge ready = StormGauge.resolve(0, true, true, 80);
        require(ready.phase() == StormGauge.Phase.READY && ready.fraction() == 1,
                "Transferring mark II does not consume a ready overload");
        for (int left = StormFlow.RECHARGE; left > 0; left--) {
            StormGauge released = StormGauge.resolve(left, false, false, 40);
            require(released.equals(StormGauge.resolve(left, true, true, 40)), "Releasing must not reset the timer");
            int activeTicks = left - 180;
            if (activeTicks > 0) {
                require(released.phase() == StormGauge.Phase.ACTIVE, "Overload is active for 6s");
                require(Math.abs(released.fraction() * 120 - activeTicks) < .001, "Red drains over 120 ticks");
            } else {
                require(released.reserve() == .5f && released.phase() == StormGauge.Phase.RECHARGING, "Recovery lasts 9s");
                require(Math.abs(released.fraction() * 180 - (180 - left)) < .001, "Blue fills over 180 ticks");
            }
            require(released.seconds() == (int) Math.ceil((activeTicks > 0 ? activeTicks : left) / 20.0),
                    "Each phase shows its own remaining seconds");
        }
        require(StormGauge.resolve(-1, true, true, 80).equals(ready), "Expired timers return to ready");
        System.out.println("Stormcall passed 80 contact ticks, 300 lockout ticks and mark transitions.");
    }

    private static void checkCollapse() {
        StormFlow f = new StormFlow();
        f.advance(1, false);
        hold(f, 5, 4, false);
        require(f.initialPulse() && f.linked(), "First pulse on a new pair");
        for (int i = 0; i < 3; i++) f.advance(3, false, true);
        require(f.selection() == -1 && f.second() == 5, "Partial dwell must not transfer the mark");
        f.advance(3, false, true);
        require(f.selection() == 3 && f.pinned(), "Confirmed center");
        f.advance(-1, false, true);
        require(f.selection() == 3, "Allow brief loss of contact");
        for (int i = 0; i < 3; i++) f.advance(-1, false, true);
        require(f.selection() == -1 && f.linked(), "Lose stale selection");
        for (int i = 0; i < 4; i++) f.advance(4, false, true);
        require(f.selection() == 4 && !f.initialPulse(), "Reselect without replaying first pulse");
        f.collapse(4);
        require(!f.pinned() && f.first() == 4 && f.second() == -1, "Spend pair and keep one mark");
        hold(f, 2, 4, true);
        require(f.linked() && !f.pulsed(), "Collapse cannot reset pulse timer");
        for (int i = 0; i < 4; i++) f.advance(3, true, true);
        require(f.selection() == 3 && f.initialPulse(), "New pair waits for shared pulse");
        f.forget(2);
        require(!f.pinned() && f.selection() == -1, "No release after endpoint death");
        hold(f, 2, 4, false);
        f.advance(4, false, true);
        f.advance(4, false);
        require(!f.pinned() && f.selection() == -1, "Partial lock cancels cleanly");
        System.out.println("Stormcall lock, reselect, collapse, shared pulse and target invalidation passed.");
    }
}
