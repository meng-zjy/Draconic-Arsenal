package dev.draconicarsenal;

import javax.imageio.ImageIO;
import java.io.IOException;

/** Deterministic gameplay and rendering checks with no client, game world, or network. */
public final class StormFlowChecks {
    private static void require(boolean result, String message) {
        if (!result) throw new AssertionError(message);
    }

    public static void main(String[] args) throws IOException {
        checkMarks();
        checkFocus();
        checkLinks();
        checkFlight();
        checkOverloadMeter();
        checkIgnition();
        checkProjectiles();
        checkRings();
        checkOutlet();
    }

    private static void checkProjectiles() {
        for (boolean active : new boolean[]{false, true}) {
            int period = active ? StormIgnition.OVERLOADED : StormIgnition.NORMAL;
            for (int steps = 1; steps <= StormFlight.STEPS; steps++) {
                float last = -1;
                int travel = 0, bright = 0;
                for (int sample = 0; sample < period * 100; sample++) {
                    float pulse = sample / 100f;
                    float position = StormIgnition.projectileStep(pulse, active, steps);
                    float light = StormIgnition.projectileLight(position, steps);
                    if (position < 0) {
                        require(light == 0, "No projectile before launch or between pulses");
                        continue;
                    }
                    require(position <= pulse - 1 && position < steps, "Stay behind the confirmed flight front");
                    require(sample == 100 + travel && position > last, "One continuous forward pass per shot");
                    if (light >= .5f) bright++;
                    if (position >= .75f * Math.min(steps, StormIgnition.PROJECTILE_STEPS)) {
                        require(light < .15f, "The projectile blends back into the arc near the reticle");
                    }
                    last = position;
                    travel++;
                }
                // One sample is 0.5 ms. Even a close shot gets one brief glint at 30 FPS.
                require(bright >= 67 && bright <= 200, "The bright core lasts between 33 and 100 ms");
                if (steps == 4) {
                    int expected = active ? 400 : 432;
                    require(Math.abs(travel - expected) <= 1, "Travel time for a target 11 blocks away");
                    require(bright >= 133 && bright <= 166, "About two bright frames at 30 FPS");
                }
                require(last >= Math.min(steps, StormIgnition.PROJECTILE_STEPS) - .02f, "Finish the visible path");
            }
        }
        System.out.println("Stormcall projectile travel, contact bounds and cadence passed.");
    }

    private static void checkOutlet() throws IOException {
        for (int step = 0; step < 400; step++) {
            double age = step / 100.0;
            double other = (age + 2) % 4;
            require((StormIgnition.arcVisible(age, 0) && StormIgnition.arcVisible(age, 1))
                    || (StormIgnition.arcVisible(other, 0) && StormIgnition.arcVisible(other, 1)),
                    "A full arc must survive each handoff at age " + age);
        }
        try (var input = StormFlowChecks.class.getResourceAsStream(
                "/assets/draconic_arsenal/textures/effect/storm_current.png")) {
            require(input != null, "Missing lightning atlas");
            var atlas = ImageIO.read(input);
            for (boolean active : new boolean[]{false, true}) {
                int period = active ? StormIgnition.OVERLOADED : StormIgnition.NORMAL;
                int top = active ? 1008 : 992;
                for (int frame = 0; frame < StormIgnition.OUTLET_FRAMES; frame++) {
                    float pulse = period * (frame + .5f) / StormIgnition.OUTLET_FRAMES;
                    require(StormIgnition.outletFrame(pulse, active) == frame, "Outlet animation skipped a frame");
                    // Track connected bright pixels from the bore to the two center texels at the outlet.
                    int center = (1 << 7) | (1 << 8);
                    int connected = center;
                    for (int x = 0; x < 32; x++) {
                        int bright = 0;
                        for (int y = 0; y < 16; y++) {
                            int pixel = atlas.getRGB(frame * 32 + x, top + y);
                            if ((pixel >>> 24) >= 200 && (pixel >> 16 & 255) >= 240) bright |= 1 << y;
                        }
                        connected = bright & (connected | connected << 1 | connected >> 1);
                    }
                    require((connected & center) == center, "Broken muzzle arc at row " + top + ", frame " + frame);
                }
            }
        }
        System.out.println("Stormcall muzzle continuity and arc handoffs passed.");
    }

    private static void checkRings() {
        boolean[] frames = new boolean[40];
        double previous = 0;
        for (int step = 0; step < 1200; step++) {
            float age = step / 10f;
            var ring = StormIgnition.ring(age, false, age - 33, age - 80, age >= 80);
            boolean launch = age < 9, link = age >= 33 && age < 41, recall = age >= 82 && age < 92;
            require((ring != null) == (launch || link || recall), "Only three ring windows in sustained fire");
            if (ring == null) {
                previous = 0;
                continue;
            }
            int frame = ring.frame();
            require(launch ? frame < 13 : link ? frame >= 13 && frame < 25 : frame >= 25 && frame < 40,
                    "Use the matching atlas sequence");
            frames[frame] = true;
            require(recall ? age == 82 || ring.travel() < previous : ring.travel() >= previous,
                    "Launch and split move forward, recall moves back");
            previous = ring.travel();
            for (double span : new double[]{.12, .37, .85}) {
                double f = ring.segmentFraction(.748, 3, span);
                double screen = span * 3 * f / (.748 * (1 - f) + 3 * f);
                require(f >= 0 && f <= 1 && screen <= .310001, "The ring cannot overshoot the jet or the reticle");
            }
        }
        for (boolean used : frames) require(used, "All 40 ring frames must be reachable");
        require(StormIgnition.ring(2, true, 5, 120, false) == null, "A warm tap cannot replay a past link");
        require(StormIgnition.ring(9, false, 6, 120, false).frame() == 13,
                "A link formed during ignition starts its split after the launch");
        System.out.println("Stormcall ring windows, atlas frames and projected travel passed.");
    }

    private static void checkIgnition() {
        require(StormIgnition.warm(0) && StormIgnition.warm(8) && !StormIgnition.warm(9),
                "A 400 ms pause is still warm, 450 ms is a fresh start");
        require(StormIgnition.resume(17, 25, 26) && !StormIgnition.resume(17, 26, 27)
                && !StormIgnition.resume(-100, -100, 0), "Use the press time even if payment is one tick later");
        require(StormIgnition.visibleAge(1, 0) == 0 && StormIgnition.visibleAge(2, 1) == 1
                && StormIgnition.visibleAge(100, 0) == 98, "A late sync cannot replay the opening");
        long released = -100;
        int openings = 0;
        for (int press = 0; press < 10; ++press) {
            long now = press * 8L;
            boolean resumed = StormIgnition.resume(released, now, now + 1);
            if (StormIgnition.opening(0, resumed, 120, false)) ++openings;
            released = now + 2;
        }
        require(openings == 1, "Repeated taps move the release deadline without replaying ignition");
        require(StormIgnition.afterglow(0) == 1 && StormIgnition.afterglow(4) == .5f
                && StormIgnition.afterglow(8) == 0, "The muzzle fades without extending the attack");
        for (int t = 0; t < 80; t++) {
            require(StormIgnition.pulseAge(t, 120, false, false) == t % 10, "Normal jet cadence");
            require(StormIgnition.pulseAge(27 + t, t, true, true) == t % 8, "Overload resets the jet phase");
            require(StormIgnition.opening(27 + t, true, t, true) == (t < 5), "Only one overload burst");
            require(!StormIgnition.opening(t, true, 33 + t, false), "Tap during overload must not repeat kick");
        }
        require(StormIgnition.thirdArc(0, 0) == 0 && StormIgnition.thirdArc(1, .1) > 0
                && StormIgnition.thirdArc(1, .8) == 0 && StormIgnition.thirdArc(3, 1) == 1,
                "The third arc must grow from the muzzle over three ticks");
        System.out.println("Stormcall tap window, muzzle fade, jet cadence and overload opening passed.");
    }

    private static void checkMarks() {
        StormFlow f = new StormFlow();
        for (int i = 1; i <= 5; i++) {
            require(f.advance(i, false, false) == .5f && f.dwell() == 1, "A graze is enough");
            require(f.slot(i) == i - 1, "Every new target gets its own slot");
        }
        f.advance(1, false, false);
        f.advance(6, false, false);
        require(f.slot(1) == 0 && f.slot(2) == -1 && f.slot(6) == 1, "Replace the least recently hit");
        f.forget(3);
        f.mark(7);
        require(f.slot(7) == 3 && f.slot(3) == 2, "Fill an empty slot first");
        f.breakFocus();
        for (int i = 1; i < StormFlow.LINGER; i++) f.advance(-1, false, false);
        require(f.marked() && f.slot(1) == 0, "Keep all marks through short release");
        f.advance(7, false, false);
        for (int i = 1; i < StormFlow.LINGER; i++) f.advance(-1, false, false);
        require(f.slot(1) == 0, "One target refreshes its group");
        f.advance(-1, false, false);
        require(!f.marked() && f.slot(7) == -1, "Expire after 3 seconds");
        require(f.pulse(210) == 220 && !f.pulseReady(219) && f.pulseReady(220), "Half-second cadence");
        f.deadlines(300, 320);
        f.mark(8);
        f.mark(9);
        require(!f.pulseReady(299) && f.pulseReady(300), "No free pulse from switching");
        require(StormFlight.between(1) == 0 && StormFlight.between(.98) == 2
                && StormFlight.between(.85) == 0, "Only fill small turns");
        System.out.println("Stormcall mark acquisition, refresh, replacement, expiry and pulse deadlines passed.");
    }

    private static void checkFocus() {
        StormFlow f = new StormFlow();
        for (int t = 1; t <= 68; t++) {
            float direct = f.advance(42, false, false);
            require(f.dwell() == Math.min(t, 4), "0.2s to focus");
            require(direct == (t <= 4 ? .5f : .8f), "Strike damage is handled separately");
            require(f.struck() == (t > 4 && (t - 4) % 16 == 0), "Normal bolt rhythm");
            require(f.canRecall(t) == (t == 20 || t == 68), "First bite and shared 2.4s interval");
            if (f.canRecall(t)) f.recall(t);
        }
        for (int t = 69; t <= 88; ++t) f.advance(43, false, false);
        require(f.struck() && !f.canRecall(88), "Switching cannot rush the next bite");
        f.advance(-1, false, false);
        require(!f.struck() && f.dwell() == 0, "Reset on miss");
        for (int t = 1; t <= 20; ++t) {
            f.advance(43, true, false);
            require(f.struck() == (t == 12 || t == 20), "Overload doubles the strike rate");
            require(f.canRecall(200 + t) == (t == 20), "Keep the first second of focus in overload");
        }
        f.restartStrikes();
        for (int t = 1; t < 8; ++t) {
            f.advance(43, true, false);
            require(!f.struck(), "Activation restarts the strike interval");
        }
        for (int i = 1; i <= 8; ++i) {
            int expected = new int[]{0, 0, 12, 15, 18, 21, 21, 21, 21}[i];
            require(StormFlow.biteDamage(i) == expected, "Bite scale and ceiling");
        }
        require(StormFlow.pulseDamage(2, true, false) == 8 && StormFlow.pulseDamage(2, true, true) == 11,
                "Keep the old two-target damage");
        require(StormFlow.pulseDamage(5, true, false) * 5 == 30
                && StormFlow.pulseDamage(5, true, true) * 5 + 3 * 5 == 52, "Full-network budgets");
        System.out.println("Stormcall focus, shared recall, strike replacement and damage budgets passed.");
    }

    private static void checkLinks() {
        StormLinks links = new StormLinks();
        links.build(31, (a, b) -> Math.abs(b - a));
        for (int i = 1; i < 5; i++) require(StormLinks.parent(links.packed(), i) == i - 1, "Closest marks first");
        links.leaf(0, 0);
        links.leaf(1, 1);
        links.leaf(2, 4);
        require(links.connected() == 255 && StormLinks.parent(links.packed(), 7) == 4, "Eight unique targets");
        require(links.orient(2) == 5 && links.depth(7) == 3 && links.route(3) == 2 && links.route(1) == 2,
                "Return only along the existing tree");
        links.build(17, (a, b) -> 10);
        require(links.connected() == 17 && links.orient(4) == 2, "No damage to unmarked intermediates");
        links.build(31, (a, b) -> a < 3 && b < 3 ? 1 : Double.POSITIVE_INFINITY);
        require(links.connected() == 7 && links.orient(1) == 3 && links.orient(4) == 1,
                "Blocked marks do not contribute");
        links.build(4, (a, b) -> 0);
        links.leaf(0, 2);
        require(links.connected() == 36 && links.orient(2) == 1, "One primary can overload, leaves add no bite power");
        System.out.println("Stormcall links, occlusion, overload leaves and recall paths passed.");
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
        require(!StormFlow.ready(0, true, false, 80), "Full reserve still requires one mark");
        StormGauge ready = StormGauge.resolve(0, true, true, 80);
        require(ready.phase() == StormGauge.Phase.READY && ready.fraction() == 1,
                "One mark is enough to activate overload");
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
}
