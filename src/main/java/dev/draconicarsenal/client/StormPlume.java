package dev.draconicarsenal.client;

import dev.draconicarsenal.StormBreath;
import dev.draconicarsenal.StormFlight;
import net.minecraft.world.phys.Vec3;

/** Draw the server's swept segments. The pressure waves and impact sparks share their actual endpoints. */
final class StormPlume {
    private final StormAtlas atlas;
    private final StormEffects effects;
    private final int detail;
    private final Vec3 anchor;
    private final Vec3 mouth;
    private final Vec3 offset;
    private final Vec3 forward;
    private final boolean local;
    private final double projection;
    private final boolean active;
    private final boolean focused;
    private final float time;
    private final float visibility;

    StormPlume(StormAtlas atlas, Vec3 anchor, Vec3 mouth, Vec3 forward, boolean local,
               double projection, StormBreath spell, float partial, StormEffects effects, int detail) {
        this.atlas = atlas;
        this.anchor = anchor;
        this.mouth = mouth;
        this.forward = forward;
        this.local = local;
        this.projection = projection;
        this.offset = mouth.subtract(anchor);
        this.active = spell.overloadLeft() > 0;
        this.focused = spell.focused();
        this.time = spell.sprayAge() + partial;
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
        double depth = Math.max(.68, forward.dot(p.subtract(atlas.eye)));
        Vec3 lateral = mouth.subtract(atlas.eye).subtract(forward.scale(.68));
        // Keep the middle of the shot readable instead of stacking the whole stream on the crosshair.
        double apparent = remaining * (.65 + .35 * remaining) * Math.min(1, 5.2 / depth);
        return p.add(lateral.scale(depth / .68 * apparent));
    }

    void draw(StormBreath spell, float partial, int useTicks) {
        double reach = 12;
        for (int i = 0; i < StormFlight.STEPS; i++) {
            long sample = spell.flightPoint(i);
            if (sample == 0) break;
            if (StormFlight.stopped(sample)) {
                reach = Math.max(.1, anchor.distanceTo(point(sample)));
                break;
            }
        }
        if (spell.firing() && visibility > .2f) {
            effects.muzzleRing(mouth, forward, StormAtlas.UP, spell.sprayAge() + partial,
                    active, local, projection);
        }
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
            Vec3 a = previous;
            if (a == null || a.distanceTo(end) > StormFlight.SPEED * 1.37) {
                // A wide turn, a nearer interception or the tail of a released burst.
                a = anchor.lerp(end, Math.min(.999, start / Math.max(.01, d)));
            }
            Vec3 from = project(a, start, reach);
            Vec3 to = stopped ? end : project(end, d, reach);
            if (i == 0 && spell.firing()) from = mouth;
            double span = Math.max(.02, a.distanceTo(end) / StormFlight.SPEED);
            Vec3 direction = to.subtract(from);
            if (direction.lengthSqr() > .00001) {
                stream(from, to, i, Math.min(1, span), reach, stopped);
                if (i == 0 && spell.firing() && visibility > .2f) {
                    outlet(from, to, StormHand.pulseFrame(useTicks, spell.overloadLeft()));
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
            previous = stopped ? null : end;
        }
    }

    // A short, tapered patch on the first swept segment. Never draw past a nearby solid hit.
    private void outlet(Vec3 a, Vec3 b, int frame) {
        Vec3 near = a.subtract(atlas.eye);
        Vec3 far = b.subtract(atlas.eye);
        Vec3 edge = near.cross(far);
        if (edge.lengthSqr() < 1e-8) return;
        edge = edge.normalize();
        double step = Math.min(.72, 1.35 / a.distanceTo(b));
        if (local) {
            double angle = near.normalize().distanceTo(far.normalize()) * projection;
            step = blend(a, b, Math.min(.72, .15 / Math.max(.01, angle)));
        }
        Vec3 lip = a.lerp(b, step);
        double radius = active ? .16 : .125;
        double size = active ? .064 : .050;
        double startWidth = local ? near.length() * size / projection : radius;
        double endWidth = local ? lip.distanceTo(atlas.eye) * size / projection : radius;
        int tile = (active ? 6 : 0) + frame;
        atlas.strip(a, lip, edge.scale(startWidth), edge.scale(endWidth * .56),
                128.05 + (tile % 4) * 32, 176.05 + (tile / 4) * 16, 31.9, 15.9,
                (int) (visibility * (active ? 255 : 236)));
    }

    private static double unit(int seed) {
        int n = seed * 0x9e3779b9;
        n = (n ^ n >>> 16) * 0x7feb352d;
        return ((n ^ n >>> 15) & 65535) / 65536.0;
    }

    // The four-tick arcs share world-space knots between adjacent flight samples.
    // Stagger their leading and trailing edges so there's no permanent, solid beam.
    private void stream(Vec3 a, Vec3 b, int index, double span, double reach, boolean stopped) {
        Vec3 axis = b.subtract(a).normalize();
        Vec3 side = axis.cross(atlas.eye.subtract(a)).normalize();
        if (side.lengthSqr() < .01) side = StormAtlas.right(axis);
        Vec3 up = axis.cross(side);
        int strands = (detail == 0 ? 2 : 3) + (active ? 1 : 0);
        int sections = Math.max(2, (int) Math.ceil(span * (detail == 0 ? 3 : 4)));
        double first = index * StormFlight.SPEED;
        double last = first + span * StormFlight.SPEED;
        double length = Math.max(last, reach);
        for (int i = 0; i < strands; ++i) {
            double phase = time + 4.0 * i / strands;
            int seed = (int) Math.floor(phase / 4) * 7417 + i * 343;
            double age = phase % 4;
            double rear = Math.max(0, (age - 2.35) / 1.65);
            double front = Math.min(1, .24 + age / 1.43);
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
                if ((stopped && j == sections) || (j == 0 && index == 0)) spread = 0;
                double broad = Math.sin(Math.PI * u) * offset;
                double twist = tilt + .88 * Math.sin(6 * u + seed);
                double x = broad * Math.cos(twist) + .55 * (unit(key) - .5);
                double y = broad * Math.sin(twist) + .68 * (unit(key + 12) - .5);
                Vec3 knot = p.add(side.scale(spread * x)).add(up.scale(spread * y));
                // Thicken the existing arcs at the bore, then return to the original tip width.
                double taper = Math.max(0, 1 - distance / 4.5);
                double width = Math.min(hot ? .176 : .143,
                        depth * ((local ? .026 : .028) + .044 * taper * taper) / projection);
                // Use just the central eight texels. The outer lightning barbs belong to strikes.
                width *= .5 * (.68 + unit(key + 11) * .40) * (i > 1 ? .76 : 1);
                if (prev != null && u >= rear && u <= front && alpha > 8) {
                    atlas.strip(prev, knot, side.scale(prevWidth), side.scale(width),
                            128.05 + (key & 3) * 32, 4.05 + row * 16, 31.9, 7.9, alpha);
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
