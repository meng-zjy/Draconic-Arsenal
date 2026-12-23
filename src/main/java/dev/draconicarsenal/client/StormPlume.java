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
    private final double compression;
    private final float time;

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
        var target = spell.first();
        this.focused = target != null && target == spell.second() && target == spell.hit();
        this.compression = focused ? Math.max(0, 1 - spell.markAge(partial) / 5.0) : 0;
        this.time = spell.sprayAge() + partial;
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
                scatter(from, to, i, Math.min(1, span));
            }
            if (stopped) {
                boolean hit = StormFlight.hit(sample);
                float age = hit ? spell.confirmedAge() + partial : time % 5;
                Vec3 face = end.add(atlas.eye.subtract(end).normalize().scale(.085));
                double size = Math.min(hit ? .56 : .38, end.distanceTo(atlas.eye) * .086);
                // Contact stays attached to the actual intercepted surface.
                effects.impact(face, direction, age, size * .88, active, hit);
                if (age >= 0 && age < 5 && (!hit || spell.hit() != null)) {
                    atlas.face(face, size * .73, (int) (age * .8f) * 16, 64, 16, 255);
                    if (hit) effects.shards(face, age, size);
                }
            }
            previous = stopped ? null : end;
        }
    }

    private static double unit(int seed) {
        int n = seed * 0x9e3779b9;
        n = (n ^ n >>> 16) * 0x7feb352d;
        return ((n ^ n >>> 15) & 65535) / 65536.0;
    }

    // A particle keeps its launch seed as it crosses a new server sample every tick.
    // Shortened segments clip the cloud at the wall. There is no solid tube underneath.
    private void scatter(Vec3 a, Vec3 b, int index, double span) {
        Vec3 axis = b.subtract(a).normalize();
        Vec3 horizontal = StormAtlas.right(axis);
        Vec3 vertical = axis.cross(horizontal);
        int count = detail == 0 ? 9 : detail == 1 ? 21 : 36;
        Vec3 sparkFrom = null, sparkTo = null;
        int band = (int) (time * .76) + index * 151;
        double sparkAt = .08 + .49 * unit(band);
        for (int j = 0; j < count; j++) {
            double phase = time + (j + .68 * unit(j * 7)) / count;
            int born = (int) phase - index;
            double step = phase - (int) phase;
            if (step > span) continue;
            double u = step / span;
            int key = born * 1619 + j * 101;
            double angle = unit(key) * Math.PI * 2 + .28 * (index + step);
            double drift = Math.sqrt(unit(key + 1));
            Vec3 p = a.lerp(b, blend(a, b, u));
            double distance = p.distanceTo(atlas.eye);
            double travel = (index + step) * StormFlight.SPEED;
            double radius = Math.min(.79, .083 + .096 * travel);
            if (local) {
                double angleLimit = (.035 + .046 * Math.min(1, travel / 3)) / projection;
                radius = Math.min(radius, distance * angleLimit);
                radius *= 1 - .37 * Math.min(1, Math.max(0, (travel - 6) / 4));
            }
            radius *= focused ? .87 + .13 * compression : 1;
            double spread = radius * drift;
            Vec3 pos = p.add(horizontal.scale(spread * Math.cos(angle)))
                    .add(vertical.scale(spread * Math.sin(angle))).add(0, radius * drift * .15, 0);
            boolean flake = unit(key + 2) < .41;
            double width = local ? Math.min(.29, distance * .0215 / projection) : Math.min(.26, .074 + travel * .022);
            double size = width * (.66 + 1.05 * unit(key + 3)) * (flake ? .83 : 1);
            int column = 128 + 8 * (key & 15);
            int row = 64 + (active ? 8 : 0) + (flake ? 16 : 0);
            int alpha = (int) (255 - drift * 48);
            atlas.face(pos, size, column, row, 8, alpha);
            if (detail == 2 && !flake && j % 2 == 0) {
                Vec3 satellite = pos.add(horizontal.scale(size * .54)).add(vertical.scale(size * Math.sin(key)));
                atlas.face(satellite, size * .85, column, row + 16, 8, 224);
            }
            // Join only two nearby sparks during overload. No inter-segment strokes.
            if (active && detail > 0 && (!local || index < 4)) {
                if (u >= sparkAt && u < sparkAt + .12) sparkFrom = pos;
                if (u >= sparkAt + .24 && u < sparkAt + .36) sparkTo = pos;
            }
        }
        if (sparkFrom != null && sparkTo != null && span > .48) {
            double r = Math.min(.115, sparkFrom.distanceTo(atlas.eye) * .017 / projection);
            effects.spark(sparkFrom, sparkTo, r, band);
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
