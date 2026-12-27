package dev.draconicarsenal.client;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import static dev.draconicarsenal.client.StormAtlas.*;

/** Short event-driven animations. Detail affects debris only, never the endpoints of a hit. */
final class StormEffects {
    private final StormAtlas atlas;
    private final int detail;

    StormEffects(StormAtlas atlas, int detail) {
        this.atlas = atlas;
        this.detail = detail;
    }

    void chain(Vec3 a, Vec3 b, float age, float markAge, boolean active, boolean temporary) {
        double length = a.distanceTo(b);
        if (length < .18) return;
        if (age < (active ? 7 : 4)) arc(a, b, age, 61, temporary);
        int count = Mth.clamp((int) Math.round(length / .56), 1, 59) | 1;
        double step = length / count;
        Vec3 direction = b.subtract(a).normalize();
        Vec3 across = direction.cross(atlas.eye.subtract(a)).normalize();
        // New links snap taut, settle, then tighten briefly on each damage pulse.
        double tension = Math.max(0, 1 - Math.min(markAge, age) / 4);
        double sag = temporary ? 0 : Math.min(.31, length * .045) * (1 - .84 * tension);
        double front = 1 - age / 6.5;
        for (int i = 0; i < count; i++) {
            double t = (i + .5) / count;
            // Two simultaneous fronts meet halfway along the chain.
            boolean flash = age >= 0 && age < 8 && Math.abs(Math.abs(2 * t - 1) - front) < .20;
            // New links light once from parent to child.
            boolean connecting = markAge < 4 && Math.abs(t - markAge / 3.5) < .17;
            boolean flat = (i & 1) != 0;
            Vec3 center = a.lerp(b, t).add(0, -4 * sag * t * (1 - t), 0);
            Vec3 tangent = direction.add(0, 4 * sag * (2 * t - 1) / length, 0);
            Vec3 side = tangent.scale(step * .625);
            double h = Math.min(.19, step * .33) * (connecting ? 1.46 : flash ? 1.26 : 1);
            atlas.tile(center, side, across.scale(flat ? h / 2 : h), connecting || flash || temporary || active && flat ? 80 : 64,
                    flat ? 73 : 64, 16, flat ? 4 : 8, connecting || flash ? 255 : 232);
            if (detail > 0 && connecting && !flat) {
                atlas.tile(center.add(across.scale(h * .68)), side.scale(1.38), across.scale(h * .84),
                        32 * ((int) markAge & 3), 248, 32, 8, 255);
            } else if (flash && detail > 0 && !flat) {
                atlas.tile(center.add(across.scale(h)), side, across.scale(h * .76), 32, 106, 16, 6, 255);
            }
        }
    }

    private void filament(Vec3 a, Vec3 b, Vec3 side, double ra, double rb, int row, int alpha) {
        int variant = ((int) (a.x * 73 + a.y * 17 + a.z * 23)) & 3;
        atlas.strip(a, b, side.scale(ra), side.scale(rb), 128.05 + variant * 32, 16.05 + row * 16,
                31.9, 15.9, alpha);
    }

    private static double noise(int seed) {
        int v = seed * 0x9e3779b9;
        v = (v ^ v >>> 16) * 0x7feb352d;
        return ((v ^ v >>> 15) & 65535) / 32767.5 - 1;
    }

    // Hold the same silhouette between flashes. Each elbow shares its end cross section
    // with the next one, so the white core remains continuous at sharp bends.
    void bolt(Vec3 top, Vec3 point, float age, boolean heavy, int seed) {
        double height = top.distanceTo(point);
        if (height < .12 || age < 0) return;
        Vec3 side = right(atlas.eye.subtract(point));
        Vec3 depth = side.cross(UP);
        double width = Math.min(Math.min(height * .15, heavy ? .32 : .245), atlas.eye.distanceTo(point) * .047);
        boolean leader = age < .6;
        boolean flash = !leader && (age < 1.85 || age >= 2.65 && age < (heavy ? 3.9 : 3.36));
        int row = flash ? 0 : age < 3 ? 1 : 3;
        int alpha = (int) Mth.clamp(255 - Math.max(0, age - (heavy ? 3.9 : 3.36)) * 102, 0, 255);
        double strength = flash ? (age < 2 ? 1 : .81) : leader ? .32 : .47;
        int count = Mth.clamp((int) (height * .94), 3, detail == 0 ? 11 : 22);
        int steps = detail == 0 ? 2 : 4;
        double reach = Math.min(1, .28 + age * 1.2);
        double spread = Math.min(1.4, height * .14);
        Vec3 base = point;
        double prior = width * strength * 1.45;
        for (int i = 1; i <= count; i++) {
            int key = seed + i * 127;
            double t = (double) i / count;
            double u = t * (.34 + t * .66);
            double lateral = spread * Math.min(1, u * 9);
            Vec3 corner = point.lerp(top, u).add(side.scale(lateral * (.73 * noise(key) + .41 * noise(seed + i / 3))))
                    .add(depth.scale(lateral * .42 * noise(key + 11)));
            Vec3 prev = base;
            for (int j = 1; j <= steps; j++) {
                double along = (double) j / steps;
                int k = key + j * 17;
                Vec3 next = base.lerp(corner, along);
                if (j < steps) {
                    double jag = Math.min(.29, (corner.y - base.y) * .33);
                    next = next.add(side.scale(jag * noise(k))).add(depth.scale(jag * .36 * noise(k + 2)))
                            .add(0, jag * .5 * noise(k - 2), 0);
                }
                if (next.y - point.y > height * reach) return;
                double radius = width * strength * (1.0 - .34 * u) * (1 + .49 * noise(k + 4));
                filament(prev, next, side, prior, radius, row, alpha);
                // Fill the foreshortened core on nearly horizontal, folded sections.
                Vec3 segment = next.subtract(prev);
                if (flash && Math.abs(segment.y) < .72 * Math.abs(segment.dot(side))) {
                    Vec3 edge = segment.cross(atlas.eye.subtract(prev)).normalize();
                    filament(prev, next, edge, prior * .56, radius * .56, 0, alpha);
                }
                if (detail > 0 && j == 2 && i % (detail == 1 ? 4 : 2) == 0 && age < 4) {
                    double sign = ((i / 2 + seed) & 1) == 0 ? 1 : -1;
                    double length = Math.min(spread * (1.42 + .69 * noise(key - 5)), (next.y - point.y) * 1.46);
                    Vec3 out = side.scale(length * sign).add(depth.scale(length * .31 * noise(k)))
                            .add(0, -length * .64, 0);
                    fork(next, out, width * strength * .69, key, flash, alpha, detail == 2);
                }
                prev = next;
                prior = radius;
            }
            base = corner;
        }
        if (flash && detail > 0) impact(point, UP.scale(-1), age < 2 ? age - .6f : age - 2.65f,
                Math.min(height * .34, heavy ? 1.23 : .88), true, true);
    }

    private void fork(Vec3 from, Vec3 offset, double size, int key, boolean flash, int alpha, boolean split) {
        Vec3 prev = from;
        Vec3 side = offset.cross(atlas.eye.subtract(from)).normalize();
        int count = split ? 7 : 4;
        double prior = size;
        for (int j = 1; j <= count; j++) {
            double u = (double) j / count;
            Vec3 p = from.add(offset.scale(u)).add(side.scale(offset.length() * .097 * noise(key + 13 * j)));
            double r = size * (1 - u * .92) * (.94 + noise(key - j) * .36);
            filament(prev, p, side, prior, r, flash ? 2 : 3, alpha);
            if (split && j == 3) {
                fork(p, offset.scale(.41).add(0, Math.abs(offset.y) * .48, 0), r * .81, key * 7, flash, alpha, false);
            }
            prev = p;
            prior = r;
        }
    }

    void impact(Vec3 point, Vec3 direction, float age, double size, boolean active, boolean hit) {
        if (age < 0 || age >= 4 || direction.lengthSqr() < .0001 || detail == 0) return;
        Vec3 back = direction.normalize().scale(-1);
        Vec3 side = right(back);
        Vec3 up = back.cross(side);
        double t = age / 4;
        int count = (hit ? 5 : 3) * detail;
        for (int j = 0; j < count; j++) {
            double a = j * 2.4 + .38;
            Vec3 out = side.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
            Vec3 axis = out.scale(size * (1.17 + .49 * noise(j))).add(back.scale(size * (.41 + .7 * noise(j + 8))));
            Vec3 start = point.add(axis.scale(t * 1.64));
            Vec3 end = point.add(axis.scale(.55 + t * 1.2));
            Vec3 edge = axis.cross(atlas.eye.subtract(point)).normalize().scale(size * (.16 - .12 * t));
            atlas.facet(start.subtract(edge), end, end.add(edge.scale(.33)), start.add(edge),
                    (j & 1) == 0 ? 4 : 6, j, (int) (225 * (1 - t)));
            if (active) filament(start, end, edge, .8, .08, 0, (int) (245 * (1 - t)));
            if (detail == 2 && j % 2 == 0) {
                Vec3 chip = end.add(axis.scale(.21)).add(0, size * t * (.37 - .84 * t), 0);
                ember(chip, size * (.083 - .058 * t), active ? 7 : 6, (int) (247 - t * 98));
            }
        }
    }

    // Draw only the three visible faces of each incandescent chip.
    void ember(Vec3 c, double r, int light, int alpha) {
        Vec3 corner = c.add(Math.copySign(r, atlas.eye.x - c.x), Math.copySign(r, atlas.eye.y - c.y),
                Math.copySign(r, atlas.eye.z - c.z));
        Vec3 dx = new Vec3(2 * (c.x - corner.x), 0, 0);
        Vec3 dy = new Vec3(0, 2 * (c.y - corner.y), 0);
        Vec3 dz = new Vec3(0, 0, 2 * (c.z - corner.z));
        Vec3 x = corner.add(dx), y = corner.add(dy), z = corner.add(dz);
        atlas.facet(corner, x, x.add(dz), z, 9, light, alpha);
        atlas.facet(corner, z, z.add(dy), y, 8, light - 3, alpha);
        atlas.facet(corner, y, y.add(dx), x, 8, light - 1, alpha);
    }

    // One broken expanding pressure ring, advancing away from the weapon over eight ticks.
    void shock(Vec3 mouth, Vec3 axis, Vec3 up, float age, boolean local, double projection) {
        if (age < 0 || age >= 8) return;
        double t = age / 8;
        double expansion = 1 - Math.pow(1 - t, 3);
        Vec3 center = mouth.add(axis.scale(.14 + 3.9 * t));
        Vec3 side = axis.cross(up);
        double size = local ? (.82 + 3.9 * t) * (.06 + .58 * expansion) / projection : .15 + 1.64 * expansion;
        int alpha = (int) (251 * Math.min(1, (1 - t) * 1.65));
        for (int j = 0; j < 32; j++) {
            if (t > .28 && noise(j) < t * 1.45 - 1.14) continue;
            double a = Math.PI * j / 16;
            double b = a + Math.PI / 16;
            Vec3 dir = side.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
            Vec3 next = side.scale(Math.cos(b)).add(up.scale(Math.sin(b)));
            double r = size * (1 + .063 * noise(j));
            double s = size * (1 + .063 * noise((j + 1) & 31));
            Vec3 p = center.add(dir.scale(r));
            Vec3 q = center.add(next.scale(s));
            double w = size * (.172 - .09 * t);
            atlas.strip(p, q, dir.scale(w), next.scale(w), 128.05 + (j & 3) * 32, .05, 31.9, 15.9, alpha);
            if (j % 3 != 1 && detail > 0) {
                Vec3 inner = center.lerp(p, .91 - .13 * t);
                Vec3 end = center.lerp(q, .90 - .11 * t);
                atlas.strip(inner, end, dir.scale(w * .62), next.scale(w * .28),
                        128.05, 16.05, 31.9, 15.9, alpha * 2 / 3);
            }
            if (detail == 0 || j % 3 == 1) continue;
            Vec3 end = center.add(dir.scale(r * (1.47 + .29 * noise(j * 59))));
            filament(p, end, axis.cross(dir), size * .124, size * .012, j % 3 == 0 ? 0 : 1, alpha);
        }
    }

    /**
     * A short eight-sided pressure collar at the bore. It gives the first
     * visible frame a centre and a push before the existing arcs travel out.
     */
    void muzzleRing(Vec3 mouth, Vec3 axis, Vec3 up, float age, boolean active,
                    boolean local, double projection) {
        float period = active ? 8f : 10f;
        float phase = age - (float) Math.floor(age / period) * period;
        float life = active ? 3.2f : 2.55f;
        if (phase < 0 || phase >= life) return;
        double t = phase / life;
        double ease = 1 - Math.pow(1 - t, 2.2);
        axis = axis.normalize();
        // Build the collar in the camera plane.  The old world-up plane looked
        // correct in third person, but in first person its two side arcs could
        // slide to the edge of the view when the gun was tilted.
        Vec3 view = atlas.eye.subtract(mouth);
        if (view.lengthSqr() < .0001) view = axis.scale(-1);
        view = view.normalize();
        Vec3 side = StormAtlas.right(view);
        Vec3 ringUp = view.cross(side).normalize();
        double depth = Math.max(.55, mouth.distanceTo(atlas.eye));
        double radius = local
                ? depth * (active ? .095 + .18 * ease : .07 + .13 * ease) / projection
                : (active ? .12 + .27 * ease : .09 + .20 * ease);
        double width = radius * (active ? .21 : .18) * (1 - .28 * t);
        int alpha = (int) (255 * Math.min(1, (1 - t) * 1.45));
        // In first person the held sprite reaches back toward the camera.  Put
        // the collar just in front of that muzzle so it remains visible instead
        // of being hidden inside the item model.
        Vec3 center = mouth.add(axis.scale(local ? -.18 : .09 + .08 * ease));
        int segments = detail == 0 ? 6 : 8;
        double step = Math.PI * 2 / segments;
        for (int i = 0; i < segments; i++) {
            // Leave two short gaps so the ring reads as an electric collar.
            if ((i == 2 || i == 6) && t < .56) continue;
            double a = i * step - Math.PI / 8;
            double b = (i + .82) * step - Math.PI / 8;
            double ra = radius * (1 + .06 * noise(i * 41 + (int) (age * 3)));
            double rb = radius * (1 + .06 * noise(i * 41 + 17 + (int) (age * 3)));
            Vec3 p = center.add(side.scale(Math.cos(a) * ra)).add(ringUp.scale(Math.sin(a) * ra));
            Vec3 q = center.add(side.scale(Math.cos(b) * rb)).add(ringUp.scale(Math.sin(b) * rb));
            Vec3 radialP = p.subtract(center).normalize();
            Vec3 radialQ = q.subtract(center).normalize();
            int variant = Math.floorMod(i + (int) (age * 2), 4);
            atlas.strip(p, q, radialP.scale(width), radialQ.scale(width),
                    128.05 + variant * 32, active ? 16.05 : .05, 31.9, 15.9, alpha);
            atlas.strip(p, q, radialP.scale(width * .42), radialQ.scale(width * .42),
                    128.05 + ((variant + 1) & 3) * 32, .05, 31.9, 15.9,
                    Math.min(255, alpha + 12));
        }
        // The collar has a compressed hot centre, then releases into the first strand.
        double core = radius * (active ? .42 : .34) * (1 - .35 * t);
        atlas.face(center.add(axis.scale(.012)), core, 128, active ? 64 : 16, 16,
                Math.min(255, alpha + 8));
    }

    void returnStroke(Vec3 source, Vec3 end, float progress, int slot) {
        if (progress < 0 || progress > 1.65f) return;
        Vec3 head = source.lerp(end, Math.min(1, progress));
        Vec3 tail = source.lerp(end, Math.max(0, progress - .65));
        spark(tail, head, .141, 97 + slot);
        if (detail > 0) atlas.face(head, Math.min(.32, head.distanceTo(atlas.eye) * .038), 16, 64, 16, 252);
    }

    void bite(Vec3 target, float age) {
        Vec3 normal = atlas.eye.subtract(target).normalize();
        Vec3 side = right(normal);
        double distance = target.distanceTo(atlas.eye);
        double width = Math.min(.63, distance * .047);
        Vec3 hit = target.add(normal.scale(Math.min(.42, distance * .08)));
        float close = Mth.clamp(age / 2.6f, 0, 1);
        double squeeze = (1 - close) * (1 - close);
        double fade = Mth.clamp((7 - age) / 2.5, 0, 1);
        double spread = width * (.78 + 1.68 * squeeze + .12 * Math.max(0, age - 3.7));
        for (int i = 0; i < 2; i++) {
            Vec3 pos = hit.add(side.scale(i == 0 ? -spread : spread));
            int row = age < 2.1 ? 256 : age < 4.1 ? 272 : 288;
            atlas.face(pos, width * (.97 + .24 * close) * (.65 + .35 * fade),
                    128 + 16 * i, row, 16, (int) (255 * fade));
        }
        if (age >= 2 && age < 4.3) {
            Vec3 up = normal.cross(side).scale(width * 1.32);
            spark(hit.subtract(up), hit.add(up), width * .22, 317);
        }
        if (age >= 2 && detail > 0) shards(hit, age - 2, width * 1.63);
    }

    void spark(Vec3 a, Vec3 b, double width, int key) {
        Vec3 axis = b.subtract(a);
        Vec3 side = axis.cross(atlas.eye.subtract(a)).normalize();
        if (side.lengthSqr() < .1) return;
        Vec3 last = a;
        for (int j = 1; j <= 4; j++) {
            Vec3 next = j == 4 ? b : a.lerp(b, j * .25).add(side.scale(width * 2.3 * noise(key + 17 * j)));
            filament(last, next, side, width, j == 4 ? width * .44 : width, 0, 238);
            last = next;
        }
    }

    void arc(Vec3 a, Vec3 b, float age, int seed, boolean branch) {
        if (age < 0 || age >= 7) return;
        Vec3 axis = b.subtract(a);
        double length = axis.length();
        if (length < .1) return;
        Vec3 across = axis.cross(atlas.eye.subtract(a)).normalize();
        if (across.lengthSqr() < .01) across = right(axis);
        int count = Mth.clamp((int) Math.ceil(length * 2.3), 4, detail == 0 ? 7 : 16);
        Vec3 prev = a;
        double front = branch ? Math.min(1, (age + .8) / 2.15) : 1;
        double radius = (branch ? .102 : .08) * (age < 3 ? 1 : .61);
        for (int j = 1; j <= count; j++) {
            double u = j * front / count;
            double w = Math.min(length * .085, branch ? .35 : .21);
            Vec3 v = a.lerp(b, u).add(across.scale(w * noise(seed * 127 + j + (int) (age * .65) * 37)
                    * Math.min(1, (1 - u) * 5)));
            filament(prev, v, across, radius, radius, age < 2.4 ? 0 : 2, age < 4 ? 255 : 185);
            prev = v;
        }
        if (branch && front >= 1) {
            atlas.face(b, .42, Math.min(3, (int) (age * .66)) * 16, 64, 16, 236);
            if (detail == 2) shards(b, age - 1, .54);
        }
    }

    void claw(Vec3 point, float age, boolean opening) {
        if (age < 0 || age >= 8) return;
        int frame = (int) (age * .75f);
        Vec3 normal = atlas.eye.subtract(point).normalize();
        Vec3 side = right(normal);
        Vec3 up = normal.cross(side);
        double size = Math.min(atlas.eye.distanceTo(point) * .115, opening ? 1.54 : .98);
        Vec3 center = point.add(normal.scale(Math.min(.54, size * .68))).add(side.scale(-size * .40))
                .add(up.scale(size * (.21 - .027 * age)));
        atlas.tile(center, side.scale(size), up.scale(size), frame % 4 * 32, 128 + frame / 4 * 32,
                32, 32, 255);
    }

    void ground(Vec3 feet, float age, boolean opening) {
        if (age < 0 || age >= 8 || detail == 0) return;
        int frame = (int) (age * .5);
        double r = (opening ? 1.93 : 1.12) * Math.min(1, .48 + age * .22);
        atlas.tile(feet.add(0, .035, 0), EAST.scale(r), new Vec3(0, 0, -r), 32 * frame, 192, 32, 32, 244);
        if (opening) {
            Vec3 side = right(atlas.eye.subtract(feet));
            for (int sign = -1; sign <= 1; sign += 2) {
                Vec3 dir = side.scale(sign);
                Vec3 out = feet.add(dir.scale(r * 1.52)).add(0, .07, 0);
                if (age < 5) arc(feet.add(0, .13, 0), out, age, sign * 17, false);
                if (detail < 2) continue;
                for (int j = 0; j < 3; j++) {
                    double w = .45 * (1 - age / 9) * (1 + .19 * j);
                    Vec3 c = feet.add(dir.scale(r * (.48 + .35 * j))).add(0, .12 + age * .032, 0);
                    atlas.tile(c, side.scale(w), UP.scale(w * .62), 152 + 24 * frame, 148, 24, 16, 218 - frame * 39);
                }
            }
        }
    }

    void shards(Vec3 point, float age, double size) {
        if (detail == 0 || age < 0 || age >= 6) return;
        double distance = atlas.eye.distanceTo(point);
        size = Math.min(size, distance * .095);
        Vec3 normal = atlas.eye.subtract(point).normalize();
        Vec3 side = right(normal);
        Vec3 up = normal.cross(side);
        double t = age / 6;
        for (int i = 0; i < detail * 4; i++) {
            double phase = 2.4 * i + .52;
            double r = size * (.22 + 1.25 * t) * (i % 2 == 0 ? 1 : .71);
            Vec3 p = point.add(side.scale(r * Math.cos(phase)))
                    .add(up.scale(r * Math.sin(phase) + size * (.42 * t - .64 * t * t)));
            double w = size * (.15 - t * .075);
            atlas.tile(p, side.scale(w), up.scale(w), 96 + 6 * (i % 4), 67, 4, 4, 239);
        }
    }
}
