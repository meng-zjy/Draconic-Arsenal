package dev.draconicarsenal.client;

import dev.draconicarsenal.StormBreath;
import dev.draconicarsenal.StormFlight;
import dev.draconicarsenal.StormIgnition;
import net.minecraft.world.phys.Vec3;

/** Draw the server's swept segments. The pressure waves and impact sparks share their actual endpoints. */
final class StormPlume {
    private final StormAtlas atlas;
    private final StormEffects effects;
    private final int detail;
    private final Vec3 anchor;
    private final Vec3 bore;
    private final Vec3 mouth;
    private final double mouthDepth;
    private final Vec3 offset;
    private final Vec3 forward;
    private final boolean local;
    private final double projection;
    private final boolean active;
    private final boolean focused;
    private final float time;
    private final float pulse;
    private final StormIgnition.Ring ring;
    private final boolean opening;
    private final float surge;
    private final float visibility;
    private final Vec3[] strandEnds = new Vec3[3];

    StormPlume(StormAtlas atlas, Vec3 anchor, Vec3 bore, Vec3 forward, boolean local,
               double projection, StormBreath spell, float partial, StormEffects effects, int detail) {
        this.atlas = atlas;
        this.anchor = anchor;
        this.bore = bore;
        this.forward = forward;
        this.local = local;
        this.projection = projection;
        if (local) {
            // The bore lies inside the held sprite. Put the outlet 20% of the
            // way from the bore to the crosshair, regardless of the hit range.
            Vec3 ray = bore.subtract(atlas.eye);
            double depth = forward.dot(ray);
            Vec3 lateral = ray.subtract(forward.scale(depth));
            mouthDepth = 1.1 * depth;
            offset = lateral.scale(.88);
            mouth = atlas.eye.add(forward.scale(mouthDepth)).add(offset);
        } else {
            mouth = bore.add(forward.scale(.15));
            mouthDepth = 0;
            offset = mouth.subtract(anchor);
        }
        this.active = spell.overloadLeft() > 0;
        this.focused = spell.focused();
        this.time = spell.ignitionAge() + partial;
        boolean discharge = active && spell.dischargedHere();
        long press = spell.visibleSprayAge();
        int skill = spell.visibleOverloadAge();
        this.pulse = StormIgnition.pulseAge(press, skill, active, discharge) + partial;
        this.ring = StormIgnition.ring(press + partial, spell.resumed(), spell.linkAge() + partial,
                skill + partial, discharge);
        this.opening = StormIgnition.opening(press, spell.resumed(), skill, discharge);
        this.surge = skill + partial;
        float biting = spell.collapseAge() + partial;
        visibility = biting < 7 ? .16f + .84f * Math.max(0, biting - 3) / 4
                : 1f;
        this.effects = effects;
        this.detail = detail;
    }

    private Vec3 point(long sample) {
        return anchor.add(StormFlight.x(sample), StormFlight.y(sample), StormFlight.z(sample));
    }

    // Keep the visible origin at the muzzle. The correction dies out completely at contact.
    private Vec3 project(Vec3 p, double distance, double reach) {
        if (distance < .01) return mouth;
        double remaining = Math.max(0, 1 - distance / reach);
        if (!local) return p.add(offset.scale(remaining * remaining));
        double depth = Math.max(mouthDepth, forward.dot(p.subtract(atlas.eye)));
        // Keep the middle of the shot readable instead of stacking the whole stream on the crosshair.
        double apparent = remaining * (.65 + .35 * remaining) * Math.min(1, 5.2 / depth);
        return p.add(offset.scale(depth / mouthDepth * apparent));
    }

    void draw(StormBreath spell, float partial) {
        double reach = 12;
        int steps = StormIgnition.PROJECTILE_STEPS;
        for (int i = 0; i < StormFlight.STEPS; i++) {
            long sample = spell.flightPoint(i);
            if (sample == 0) break;
            if (StormFlight.stopped(sample)) {
                reach = Math.max(.1, anchor.distanceTo(point(sample)));
                steps = i + 1;
                break;
            }
        }
        float shot = StormIgnition.projectileStep(pulse, active, steps);
        if (spell.firing()) outlet(spell.flightPoint(0) != 0);
        Vec3 previous = null;
        for (int i = 0; i < StormFlight.STEPS; i++) {
            long sample = spell.flightPoint(i);
            if (sample == 0) {
                previous = null;
                continue;
            }
            Vec3 end = point(sample);
            boolean stopped = StormFlight.stopped(sample);
            double d = anchor.distanceTo(end);
            double start = i * StormFlight.SPEED;
            // Never bridge a snap turn, interception or the tail of a released burst.
            boolean joined = previous != null && previous.distanceTo(end) <= StormFlight.SPEED * 1.37;
            Vec3 a = joined ? previous : anchor.lerp(end, Math.min(.999, start / Math.max(.01, d)));
            Vec3 from = project(a, start, reach);
            Vec3 to = stopped ? end : project(end, d, reach);
            double span = Math.max(.02, a.distanceTo(end) / StormFlight.SPEED);
            Vec3 direction = to.subtract(from);
            boolean visible = direction.lengthSqr() > .00001;
            if (visible) {
                if (i == 0 && ring != null && spell.firing()) pulseRing(to);
                stream(from, to, i, Math.min(1, span), reach, stopped, joined, shot);
                if (shot >= i && shot < i + 1) {
                    projectile(from, to, i, shot - i, stopped);
                }
            }
            if (stopped && visibility > .55f) {
                boolean hit = StormFlight.hit(sample);
                float age = hit ? spell.confirmedAge() + partial : time % 5;
                Vec3 face = end.add(atlas.eye.subtract(end).normalize().scale(.085));
                double size = Math.min(hit ? .56 : .38, end.distanceTo(atlas.eye) * .086);
                // Contact stays attached to the actual intercepted surface.
                effects.impact(face, direction, age, size * .79, active, hit);
                if (age >= 0 && age < 5 && (!hit || spell.hit() != null)) {
                    atlas.face(face, size * .73, (int) (age * .8f) * 16, 64, 16, 255);
                    if (hit) effects.shards(face, age, size);
                }
            }
            previous = stopped || !visible ? null : end;
        }
    }

    private void outlet(boolean connected) {
        Vec3 edge = bore.subtract(atlas.eye).cross(mouth.subtract(atlas.eye)).normalize();
        if (edge.lengthSqr() < .01) edge = StormAtlas.right(forward);
        double radius = local ? mouthDepth * .123 / projection : .235;
        int alpha = (int) (255 * visibility);
        if (connected) {
            // The moving highlight reaches the last texel just as the next projectile leaves.
            int frame = StormIgnition.outletFrame(pulse, active);
            atlas.outlet(bore, mouth, edge.scale(radius * (active ? .46 : .39)), frame, active, alpha);
        }
        // The initial flash tapers to transparent. It can sit over a live arc but cannot join it.
        if (!connected || opening && pulse < 2.65f) {
            int frame = opening ? (pulse < 1 ? 0 : 1) : 2;
            double width = radius * (active ? .68 : .56) * (opening ? 1 : .82);
            atlas.strip(bore, mouth, edge.scale(width), edge.scale(width),
                    128.05 + frame * 32, active ? 192.05 : 176.05, 31.9, 15.9, alpha);
        }
    }

    // The first flight segment already includes hand motion and the FOV correction. Extending the
    // bore instead would send the ring past the crosshair while the projectile is still at the gun.
    private void pulseRing(Vec3 end) {
        Vec3 center, along, up;
        if (local) {
            Vec3 ray = end.subtract(atlas.eye);
            double depth = forward.dot(ray);
            if (depth <= mouthDepth) return;
            Vec3 delta = ray.scale(1 / depth).subtract(mouth.subtract(atlas.eye).scale(1 / mouthDepth));
            double span = delta.length();
            if (span < .001) return;
            center = mouth.lerp(end, ring.segmentFraction(mouthDepth, depth, span * projection));
            // Preserve the pixel scale as the ring recedes.
            double radius = forward.dot(center.subtract(atlas.eye)) * .18 / projection;
            along = delta.scale(radius / span);
            up = forward.cross(along);
        } else {
            Vec3 axis = end.subtract(mouth).normalize();
            center = mouth.lerp(end, ring.travel() * .45);
            Vec3 view = center.subtract(atlas.eye).normalize();
            Vec3 across = view.cross(axis).normalize();
            if (across.lengthSqr() < .01) across = StormAtlas.right(view);
            up = across.scale(.39);
            along = across.cross(view).scale(.39 * (1 + .6 * Math.abs(view.dot(axis))));
        }
        atlas.ring(center, along, up, ring.frame(), (int) (255 * visibility));
    }

    private void projectile(Vec3 a, Vec3 b, int index, float t, boolean stopped) {
        Vec3 head = a.lerp(b, blend(a, b, t));
        Vec3 ray = head.subtract(atlas.eye);
        Vec3 normal = ray.normalize();
        Vec3 width = normal.cross(b.subtract(a)).normalize();
        if (width.lengthSqr() < .01) width = StormAtlas.right(normal);
        Vec3 along = width.cross(normal);
        double remaining = StormIgnition.PROJECTILE_STEPS - index - t;
        double size = Math.min(.36, ray.length() * .052 / projection)
                * (active ? 1.14 : 1) * (opening ? 1 : .92)
                * (.8 + .2 * remaining / StormIgnition.PROJECTILE_STEPS);
        // Keep the nose at the moving point. In a head-on view a long streak
        // would appear to fly sideways, so shorten it to just the hot core.
        double travel = Math.abs(along.dot(head.subtract(mouth)));
        if (local) travel *= ray.length() / mouth.distanceTo(atlas.eye);
        double length = Math.min(size * 3.35, travel + size * .45);
        // Grow out of the bore without flattening into a vertical flash at launch.
        size = Math.min(size, length * .6);
        int variant = (active ? 2 : 0) + (index & 1);
        int alpha = (int) (255 * visibility * Math.min(1, stopped ? (1 - t) * 4 : remaining * 1.5));
        atlas.strip(head.subtract(along.scale(length)), head, width.scale(size), width.scale(size),
                128.05 + 32 * variant, 208.05, 31.9, 15.9, alpha);
        if (detail > 0 && opening && index < 2) {
            for (int i = 0; i < (active ? 5 : 3); i++) {
                double offset = (i % 2 == 0 ? 1 : -1) * (1.2 + unit(19 + i) * .65);
                Vec3 spark = head.add(width.scale(size * offset)).subtract(along.scale(length * unit(55 + i)));
                atlas.face(spark, size * .15, 128 + 8 * i, active ? 304 : 80, 8, alpha);
            }
        }
    }

    private static double unit(int seed) {
        int n = seed * 0x9e3779b9;
        n = (n ^ n >>> 16) * 0x7feb352d;
        return ((n ^ n >>> 15) & 65535) / 65536.0;
    }

    // The four-tick arcs share world-space knots between adjacent flight samples.
    // Stagger their leading and trailing edges so there's no permanent, solid beam.
    private void stream(Vec3 a, Vec3 b, int index, double span, double reach, boolean stopped,
                        boolean joined, float shot) {
        Vec3 axis = b.subtract(a).normalize();
        Vec3 side = axis.cross(atlas.eye.subtract(a)).normalize();
        if (side.lengthSqr() < .01) side = StormAtlas.right(axis);
        Vec3 up = axis.cross(side);
        int strands = active ? 3 : 2;
        int sections = Math.max(2, (int) Math.ceil(span * (detail == 0 ? 3 : 4)));
        double first = index * StormFlight.SPEED;
        double last = first + span * StormFlight.SPEED;
        double length = Math.max(last, reach);
        for (int i = 0; i < strands; ++i) {
            double phase = time + (i == 2 ? 1 : 2 * i);
            int seed = (int) Math.floor(phase / 4) * 7417 + i * 343;
            double age = phase % 4;
            double tilt = local ? (unit(seed + 19) - .5) * 1.65 : unit(seed + 19) * 6.283;
            double offset = (.58 + .53 * unit(seed + 8)) * (i % 2 == 0 ? 1 : -1);
            boolean hot = active && i % 2 == 0;
            int row = hot ? 0 : i == 0 || active ? 1 : 2;
            int alpha = (int) (visibility * (hot ? 255 : 225) * Math.min(1, (4 - age) * 1.6));
            Vec3 prev = null;
            double prevWidth = 0;
            for (int j = 0; j <= sections; j++) {
                double t = (double) j / sections;
                double distance = first + (last - first) * t;
                double u = Math.min(1, distance / length);
                int key = seed + (index * 4 + (j == sections ? 4 : j)) * 127;
                Vec3 p = a.lerp(b, blend(a, b, t));
                double depth = p.distanceTo(atlas.eye);
                double spread = Math.min(active ? 1.28 : 1.08, length * .116);
                if (local) spread = Math.min(spread, depth * (active ? .148 : .113) / projection);
                // Keep the first block tight. The arcs separate gradually along the flight path.
                spread *= (focused ? .84 : 1) * Math.min(.72, distance * .24);
                // The leading arc meets the projectile, then spreads behind it.
                if (i == 0 && shot >= 0) spread *= Math.min(1, Math.abs(shot - index - t) * 1.6);
                if ((stopped && j == sections) || (j == 0 && index == 0)) spread = 0;
                double broad = Math.sin(Math.PI * u) * offset;
                double twist = tilt + .88 * Math.sin(6 * u + seed);
                if (i == 2) twist += Math.max(0, 3 - surge) * u * 3.2;
                double x = broad * Math.cos(twist) + .55 * (unit(key) - .5);
                double y = broad * Math.sin(twist) + .68 * (unit(key + 12) - .5);
                Vec3 knot = p.add(side.scale(spread * x)).add(up.scale(spread * y));
                // Carry the bend through the throat of the ring. All strands share this motion,
                // which vanishes at both ends of the first segment and at the projectile nose.
                if (index == 0 && j > 0 && j < sections) {
                    double passing = Math.min(1, Math.abs(shot - t) * 2);
                    double wave = Math.sin(8 * t - 1.2 * time) + .45 * Math.sin(15 * t - 1.7 * time);
                    double radius = Math.min(.055, depth * .012 / projection);
                    knot = knot.add(side.scale(radius * Math.sin(Math.PI * t) * wave * passing * span));
                }
                // A sweep rotates the next segment's side vector. Reuse the actual endpoint
                // instead of replaying the same random offset in a different coordinate frame.
                if (joined && j == 0) knot = strandEnds[i];
                if (j == sections) strandEnds[i] = knot;
                // Thicken the existing arcs at the bore, then return to the original tip width.
                double taper = Math.max(0, 1 - distance / 4.5);
                double width = Math.min(hot ? .176 : .143,
                        depth * ((local ? .026 : .028) + .044 * taper * taper) / projection);
                // Use just the central eight texels. The outer lightning barbs belong to strikes.
                width *= .5 * (.68 + unit(key + 11) * .40) * (i > 1 ? .76 : 1);
                if (index == 0) width *= .69 + .31 * t;
                double extra = i == 2 ? StormIgnition.thirdArc(surge, u) : 1;
                // Keep a continuous arc under the gold core, even when translucent
                // sorting puts the nearest section of hot lightning in front of it.
                if (shot > 0) {
                    double behind = shot - (index + (j - .5) / sections);
                    if (behind > 0 && behind < .6) extra *= .52 + 1.6 * Math.abs(behind - .3);
                }
                if (prev != null && StormIgnition.arcVisible(age, u) && alpha * extra > 8) {
                    atlas.strip(prev, knot, side.scale(prevWidth), side.scale(width),
                            128.05 + (key & 3) * 32, 4.05 + row * 16, 31.9, 7.9, (int) (alpha * extra));
                }
                prev = knot;
                prevWidth = width;
            }
        }
        // Sparse incandescent flecks preserve travel direction through the shifting arcs.
        int count = detail == 0 ? 1 : detail == 1 ? 3 : 5;
        for (int i = 0; i < count; ++i) {
            double travel = time - index + i / (double) count;
            double t = travel - Math.floor(travel);
            if (t >= span) continue;
            int key = (int) Math.floor(travel) * 233 + i * 19;
            Vec3 p = a.lerp(b, blend(a, b, t / span));
            double d = atlas.eye.distanceTo(p);
            double r = Math.min(.59, d * .076 / projection) * (index == 0 ? .30 + .70 * t : 1);
            p = p.add(side.scale(r * (unit(key) - .5) * 2)).add(up.scale(r * (unit(key + 8) - .5) * 2));
            double size = Math.min(.107, d * .012 / projection) * (.47 + .71 * unit(key + 5));
            atlas.face(p, size, 128 + 8 * (active ? Math.floorMod(key, 6) : (key & 7)), active ? 304 : 80, 8, (int) (233 * visibility));
        }
    }

    // Constant apparent motion along the near part of the plume in first person.
    private double blend(Vec3 a, Vec3 b, double t) {
        if (!local) return t;
        double near = Math.max(.1, a.distanceTo(atlas.eye));
        double far = Math.max(.1, b.distanceTo(atlas.eye));
        return t * near / (far * (1 - t) + t * near);
    }
}
