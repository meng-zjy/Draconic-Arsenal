package dev.draconicarsenal;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/** Server-side aim and pulse selection. Only the main link can emit a branch. */
final class StormTargets {
    static final int RANGE = StormFlight.RANGE;
    private static final int MAX_CANDIDATES = 48;
    private static final int BRANCH_RANGE = 10;
    private static final int MID_RANGE = 5;
    private final ServerPlayer player;

    StormTargets(ServerPlayer player) {
        this.player = player;
    }

    boolean valid(LivingEntity target) {
        if (target == null || target == player || target.level() != player.level() || !target.isAlive()
                || target.isRemoved() || target.isSpectator() || player.isAlliedTo(target)) return false;
        if (target instanceof Player other && (!player.canHarmPlayer(other) || other.getAbilities().invulnerable)) return false;
        if (target instanceof TamableAnimal pet && pet.isOwnedBy(player)) return false;
        return player.distanceToSqr(target) <= RANGE * RANGE;
    }

    boolean visible(Vec3 from, Vec3 to) {
        return clip(from, to).distanceToSqr(to) < 1.0e-5;
    }

    private Vec3 clip(Vec3 from, Vec3 to) {
        return player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player)).getLocation();
    }

    private List<LivingEntity> nearby(AABB area, Predicate<LivingEntity> filter) {
        List<LivingEntity> result = new ArrayList<>();
        player.level().getEntities(EntityTypeTest.forClass(LivingEntity.class), area,
                target -> valid(target) && filter.test(target), result, MAX_CANDIDATES);
        return result;
    }

    record Collision(Vec3 point, LivingEntity target, boolean stopped) {}

    /** Sweep only this tick's travel. A wall or a nearer mob always wins over aim retention. */
    Collision sweep(Vec3 from, Vec3 dest, LivingEntity preferred) {
        Vec3 to = clip(from, dest);
        LivingEntity best = null;
        Vec3 point = to;
        double closest = Double.MAX_VALUE;
        for (LivingEntity target : nearby(new AABB(from, to).inflate(.22), LivingEntity::isPickable)) {
            double margin = target == preferred ? .22 : .09;
            Vec3 intersection = intersect(target, from, to, margin);
            if (intersection == null || intersection.distanceToSqr(from) >= closest || !player.hasLineOfSight(target)) continue;
            // Don't let the inflated hit box reach through the corner of a wall.
            if (!visible(intersection, target.getBoundingBox().getCenter())) continue;
            closest = intersection.distanceToSqr(from);
            best = target;
            point = intersection;
        }
        return new Collision(point, best, best != null || to.distanceToSqr(dest) > 1.0e-8);
    }

    private static Vec3 intersect(LivingEntity target, Vec3 from, Vec3 to, double margin) {
        AABB box = target.getBoundingBox().inflate(margin);
        return box.contains(from) ? from : box.clip(from, to).orElse(null);
    }

    List<LivingEntity> along(Vec3 from, Vec3 to, List<LivingEntity> ends) {
        return nearby(new AABB(from, to).inflate(.32), target ->
                !ends.contains(target) && intersect(target, from, to, .32) != null)
                .stream().sorted(Comparator.comparingDouble(target -> target.distanceToSqr(from)))
                .limit(3).toList();
    }

    record Arc(int origin, LivingEntity target, double distance) {}

    List<Arc> branches(Vec3 a, Vec3 b, List<LivingEntity> hit) {
        // One bounded query per pulse. Reject the empty corners of a diagonal link before the cap.
        Vec3 axis = b.subtract(a);
        double lengthSq = axis.lengthSqr();
        var candidates = nearby(new AABB(a, b).inflate(BRANCH_RANGE), target -> {
            if (hit.contains(target)) return false;
            Vec3 p = target.getBoundingBox().getCenter();
            return StormFlow.arcOrigin(p.distanceToSqr(a), p.distanceToSqr(b),
                    lengthSq, BRANCH_RANGE, MID_RANGE) >= 0;
        });
        List<Arc> options = new ArrayList<>(candidates.size());
        for (LivingEntity target : candidates) {
            Vec3 p = target.getBoundingBox().getCenter();
            double da = p.distanceToSqr(a), db = p.distanceToSqr(b);
            int origin = StormFlow.arcOrigin(da, db, lengthSq, BRANCH_RANGE, MID_RANGE);
            Vec3 start = a.lerp(b, origin / 255.0);
            options.add(new Arc(origin, target, p.distanceToSqr(start)));
        }
        options.sort(Comparator.comparingDouble(Arc::distance).thenComparingInt(it -> it.target().getId()));
        List<Arc> arcs = new ArrayList<>(3);
        for (Arc arc : options) {
            Vec3 to = arc.target().getBoundingBox().getCenter();
            if (!visible(a.lerp(b, arc.origin() / 255.0), to)) continue;
            arcs.add(arc);
            if (arcs.size() == 3) break;
        }
        return arcs;
    }
}
