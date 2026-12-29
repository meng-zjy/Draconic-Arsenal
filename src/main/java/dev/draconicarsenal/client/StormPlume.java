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
    private final boolean opening;
    private final float surge;
    private final float visibility;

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
        for (int i = 0; i < StormFlight.STEPS; i++) {
            long sample = spell.flightPoint(i);
            if (sample == 0) break;
            if (StormFlight.stopped(sample)) {
                reach = Math.max(.1, anchor.distanceTo(point(sample)));
                break;
            }
        }
        float glow = spell.firing() ? 1 : StormIgnition.afterglow(spell.idleAge() + partial);
        if (glow > 0) outlet(spell.firing(), glow);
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
            double span = Math.max(.02, a.distanceTo(end) / StormFlight.SPEED);
            Vec3 direction = to.subtract(from);
            if (direction.lengthSqr() > .00001) {
                stream(from, to, i, Math.min(1, span), reach, stopped);
                // A new sample first moves one tick after launch. Never draw ahead of a
                // confirmed segment, through a wall, or across an empty slot after release.
                if (pulse >= i + 1 && pulse < i + 2 && i < 5) {
                    projectile(from, to, i, pulse - i - 1, stopped);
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

    // The tapered jet ends exactly where the first arc begins, inside the coil.
    private void outlet(boolean firing, float glow) {
        Vec3 edge = bore.subtract(atlas.eye).cross(mouth.subtract(atlas.eye)).normalize();
        if (edge.lengthSqr() < .01) edge = StormAtlas.right(forward);
        double radius = local ? mouthDepth * .123 / projection : .235;
        int frame = !firing ? 3 : opening ? (pulse < 1 ? 0 : pulse < 2.65f ? 1 : 2)
                : pulse < 1.8f ? 2 : 3;
        if (firing) {
            double width = radius * (active ? .68 : .56) * (frame == 3 ? .65 : frame == 2 ? .82 : 1);
            atlas.strip(bore, mouth, edge.scale(width), edge.scale(width),
                    128.05 + frame * 32, active ? 192.05 : 176.05, 31.9, 15.9, (int) (255 * visibility));
        }
        coil(frame, radius, edge, glow);
    }

    private void coil(int frame, double radius, Vec3 jetEdge, float glow) {
        Vec3 side, up;
        if (local) {
            // Form the ring perpendicular to the barrel in the hand's 70-degree
            // projection, then convert its depth back to the world projection.
            // Otherwise the hoop turns edge-on at high FOV or during recoil.
            double lens = projection / StormHand.HAND_PROJECTION;
            Vec3 axis = mouth.subtract(bore);
            Vec3 axial = forward.scale(axis.dot(forward));
            Vec3 barrel = axial.add(axis.subtract(axial).scale(lens)).normalize();
            // The jet edge is perpendicular to the barrel in both projections.
            up = jetEdge;
            side = barrel.cross(up);
            side = side.add(forward.scale(side.dot(forward) * (lens - 1)));
        } else {
            side = StormAtlas.right(forward);
            up = forward.cross(side);
        }
        double size = switch (frame) {
            case 0 -> .87 - .20 * pulse;
            case 1 -> .74 + .26 * Math.min(1, (pulse - 1) * 1.8);
            case 2 -> opening ? .98 : .85;
            default -> .78;
        };
        radius *= size;
        int alpha = (int) (255 * glow * Math.max(.38f, visibility) * (frame == 3 ? .58 : 1));
        if (active && detail > 0) {
            double rear = radius * .84;
            atlas.tile(bore.lerp(mouth, .61), side.scale(rear), up.scale(rear),
                    96, frame < 2 ? 32 : 0, 32, 32, alpha);
        }
        Vec3 center = frame == 0 ? bore.lerp(mouth, .80) : mouth;
        atlas.tile(center, side.scale(radius), up.scale(radius), 128 + 32 * frame, 224, 32, 32, alpha);
    }

    private void projectile(Vec3 a, Vec3 b, int index, float t, boolean stopped) {
        Vec3 head = a.lerp(b, blend(a, b, t));
        Vec3 ray = head.subtract(atlas.eye);
        Vec3 normal = ray.normalize();
        Vec3 width = normal.cross(b.subtract(a)).normalize();
        if (width.lengthSqr() < .01) width = StormAtlas.right(normal);
        Vec3 along = width.cross(normal);
        double fade = 1 - (index + t) / 5;
        double size = Math.min(.24, ray.length() * .054 / projection)
                * (active ? 1.24 : 1) * (opening ? 1 : .62) * (.48 + .52 * fade);
        // Keep the nose at the moving point. In a head-on view a long streak
        // would appear to fly sideways, so shorten it to just the hot core.
        double travel = Math.abs(along.dot(head.subtract(mouth)));
        if (local) travel *= ray.length() / mouth.distanceTo(atlas.eye);
        double length = Math.min(size * 4.6, travel + size * .35);
        int variant = (active ? 2 : 0) + (index & 1);
        int alpha = (int) (255 * visibility * Math.min(1, fade * 3) * (stopped ? 1 - t * t : 1));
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
    private void stream(Vec3 a, Vec3 b, int index, double span, double reach, boolean stopped) {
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
                // The leading arc meets the projectile, then spreads behind it.
                if (i == 0 && pulse < 6) spread *= Math.min(1, Math.abs(pulse - 1 - index - t) * 1.6);
                if ((stopped && j == sections) || (j == 0 && index == 0)) spread = 0;
                double broad = Math.sin(Math.PI * u) * offset;
                double twist = tilt + .88 * Math.sin(6 * u + seed);
                if (i == 2) twist += Math.max(0, 3 - surge) * u * 3.2;
                double x = broad * Math.cos(twist) + .55 * (unit(key) - .5);
                double y = broad * Math.sin(twist) + .68 * (unit(key + 12) - .5);
                Vec3 knot = p.add(side.scale(spread * x)).add(up.scale(spread * y));
                // Thicken the existing arcs at the bore, then return to the original tip width.
                double taper = Math.max(0, 1 - distance / 4.5);
                double width = Math.min(hot ? .176 : .143,
                        depth * ((local ? .026 : .028) + .044 * taper * taper) / projection);
                // Use just the central eight texels. The outer lightning barbs belong to strikes.
                width *= .5 * (.68 + unit(key + 11) * .40) * (i > 1 ? .76 : 1);
                double extra = i == 2 ? StormIgnition.thirdArc(surge, u) : 1;
                if (prev != null && u >= rear && u <= front && alpha * extra > 8) {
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
