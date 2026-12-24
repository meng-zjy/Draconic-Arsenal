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
import java.util.List;
import java.util.function.Predicate;

/** Server-side aim and pulse selection. Only primary marks can emit a branch. */
final class StormTargets {
    static final int RANGE = StormFlight.RANGE;
    private static final int MAX_CANDIDATES = 48;
    private static final int BRANCH_RANGE = 10;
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
    Collision sweep(Vec3 from, Vec3 dest, LivingEntity preferred, boolean between) {
        Vec3 to = clip(from, dest);
        LivingEntity best = null;
        Vec3 point = to;
        double closest = Double.MAX_VALUE;
        for (LivingEntity target : nearby(new AABB(from, to).inflate(.22), LivingEntity::isPickable)) {
            double margin = between ? 0 : target == preferred ? .22 : .09;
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

    double linkCost(LivingEntity a, LivingEntity b) {
        Vec3 start = a.getBoundingBox().getCenter(), end = b.getBoundingBox().getCenter();
        return visible(start, end) ? start.distanceToSqr(end) : Double.POSITIVE_INFINITY;
    }

    // A single bounded search at activation or on a pulse. No recursive queries from leaves.
    void branches(LivingEntity[] marks, StormLinks links, boolean fill) {
        int main = StormFlow.MARKS;
        AABB area = null;
        for (int i = 0; i < main; ++i) {
            if (marks[i] == null) continue;
            AABB box = marks[i].getBoundingBox();
            area = area == null ? box : area.minmax(box);
        }
        int free = 0;
        for (int i = main; i < marks.length; i++) {
            LivingEntity extra = marks[i];
            int source = valid(extra) && !extra.isInvulnerable() && player.hasLineOfSight(extra) ? source(marks, extra) : -1;
            if (source < 0) {
                marks[i] = null;
                free++;
            } else links.leaf(i - main, source);
        }
        if (area == null || !fill || free == 0) return;
        var options = nearby(area.inflate(BRANCH_RANGE), target -> {
            for (LivingEntity mark : marks) if (target == mark) return false;
            return !target.isInvulnerable() && target.isPickable() && nearest(marks, target) <= BRANCH_RANGE * BRANCH_RANGE;
        });
        options.sort(java.util.Comparator.comparingDouble((LivingEntity e) -> nearest(marks, e))
                .thenComparingInt(LivingEntity::getId));
        int i = main;
        for (LivingEntity extra : options) {
            if (!player.hasLineOfSight(extra)) continue;
            int source = source(marks, extra);
            if (source < 0) continue;
            while (marks[i] != null) ++i;
            marks[i] = extra;
            links.leaf(i - main, source);
            if (--free == 0) break;
        }
    }

    private double nearest(LivingEntity[] marks, LivingEntity target) {
        Vec3 point = target.getBoundingBox().getCenter();
        double best = Double.POSITIVE_INFINITY;
        for (int i = 0; i < StormFlow.MARKS; i++) {
            if (marks[i] != null) best = Math.min(best, marks[i].getBoundingBox().getCenter().distanceToSqr(point));
        }
        return best;
    }

    private int source(LivingEntity[] marks, LivingEntity target) {
        Vec3 point = target.getBoundingBox().getCenter();
        int best = -1;
        double limit = BRANCH_RANGE * BRANCH_RANGE;
        for (int i = 0; i < StormFlow.MARKS; i++) {
            if (marks[i] == null) continue;
            if (marks[i] == target) return -1;
            Vec3 from = marks[i].getBoundingBox().getCenter();
            double d = from.distanceToSqr(point);
            if (d <= limit && visible(from, point)) {
                limit = d;
                best = i;
            }
        }
        return best;
    }
}
