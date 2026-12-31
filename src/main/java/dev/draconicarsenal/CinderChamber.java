package dev.draconicarsenal;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.phys.Vec3;

import static dev.draconicarsenal.CinderFlow.*;

/** Heat enters the chamber on hit. Only overflow remains at the impact positions. */
public final class CinderChamber {
    private static final String HEAT = "CinderHeat", EMBERS = "CinderEmbers";
    public static final String OPEN = "CinderFed", SHOT = "CinderShot", CLOSE = "CinderClaw", SUN = "CinderSun";
    public static final String CHARGE = "CinderCharge", HELD = "CinderSunHeld";
    public static final String HARVEST = "CinderHarvest", HARVEST_FROM = "CinderHarvestFrom";
    private CinderChamber() {}

    public static int heat(ItemStack gun) {
        return gun.hasTag() ? clamp(gun.getTag().getInt(HEAT)) : 0;
    }

    static void change(ItemStack gun, int delta) {
        gun.getOrCreateTag().putInt(HEAT, clamp(heat(gun) + delta));
    }

    public static long age(ItemStack gun, String key, long now) {
        if (!gun.hasTag() || !gun.getTag().contains(key)) return Long.MAX_VALUE;
        long elapsed = now - gun.getTag().getLong(key);
        return elapsed < -1 ? Long.MAX_VALUE : Math.max(0, elapsed);
    }

    private static ListTag embers(ItemStack gun) {
        return gun.hasTag() ? gun.getTag().getList(EMBERS, Tag.TAG_COMPOUND) : new ListTag();
    }

    private static boolean reachable(CompoundTag tag, Player player) {
        return valid(tag, player.level().getGameTime())
                && player.level().dimension().location().toString().equals(tag.getString("Dimension"))
                && position(tag).distanceToSqr(player.position()) <= 56 * 56;
    }

    private static boolean valid(CompoundTag tag, long now) {
        return tag.getLong("Expiry") > now;
    }

    private static Vec3 position(CompoundTag t) {
        return new Vec3(t.getDouble("X"), t.getDouble("Y"), t.getDouble("Z"));
    }

    public static int pending(ItemStack gun, Player player) {
        int count = 0;
        for (Tag entry : embers(gun)) {
            CompoundTag t = (CompoundTag) entry;
            if (reachable(t, player)) count += t.getInt("Value");
        }
        return clamp(count);
    }

    enum Intake { NORMAL, REFUND, HARVEST }

    static void collect(ServerPlayer player, ItemStack gun, int value, Vec3 at, Intake intake) {
        if (value <= 0 || gun.isEmpty()) return;
        int received = accepted(heat(gun), value);
        if (received > 0) {
            flash(gun, player.level().getGameTime());
            change(gun, received);
            CinderVolley.pull(player, at, intake);
        }
        value -= received;
        if (value == 0) return;
        var list = embers(gun);
        list.removeIf(entry -> !valid((CompoundTag)entry, player.level().getGameTime()));
        CompoundTag t = new CompoundTag();
        t.putLong("Expiry", player.level().getGameTime() + EMBER_LIFE);
        t.putString("Dimension", player.level().dimension().location().toString());
        t.putDouble("X",at.x);
        t.putDouble("Y",at.y);
        t.putDouble("Z",at.z);
        t.putInt("Value",value);
        list.add(t);
        // Drop oldest excess first. Even partial deposits cannot grow the queue indefinitely.
        int space = CAPACITY;
        for (int i = list.size()-1; i >= 0; --i) {
            var row = list.getCompound(i);
            int keep = Math.min(space, row.getInt("Value"));
            if (keep == 0) list.remove(i);
            else row.putInt("Value", keep);
            space -= keep;
        }
        gun.getOrCreateTag().put(EMBERS, list);
    }

    private static void flash(ItemStack gun, long now) {
        if (age(gun, HARVEST, now) == 0) return;
        gun.getOrCreateTag().putLong(HARVEST, now);
        gun.getOrCreateTag().putInt(HARVEST_FROM, heat(gun));
    }

    static void refill(ServerPlayer player, ItemStack gun) {
        if (heat(gun) == CAPACITY || !gun.hasTag() || !gun.getTag().contains(EMBERS)) return;
        ListTag list = embers(gun);
        long now = player.level().getGameTime();
        for (int i = 0; i < list.size() && heat(gun) < CAPACITY; i++) {
            var row = list.getCompound(i);
            if (!reachable(row, player)) continue;
            int take = accepted(heat(gun), row.getInt("Value"));
            flash(gun, now);
            change(gun, take);
            CinderVolley.pull(player, position(row), Intake.NORMAL);
            if (take == row.getInt("Value")) list.remove(i--);
            else row.putInt("Value", row.getInt("Value") - take);
        }
        if (list.isEmpty()) gun.removeTagKey(EMBERS);
    }

    static void tick(ServerLevel level, ItemStack gun, ServerPlayer holder) {
        if (!gun.hasTag() || !gun.getTag().contains(EMBERS)) return;
        long now = level.getGameTime();
        // During Falling Sun leave room for the new hits that return through the lower arc.
        if (holder != null && heat(gun) < CAPACITY && age(gun, SHOT, now) >= 7
                && CinderVolley.current(holder) == null) refill(holder, gun);
        if (now % 8 != 0) return;
        ListTag list = embers(gun);
        for (int i = list.size()-1; i >= 0; i--) {
            CompoundTag t = list.getCompound(i);
            if (!valid(t, now)) list.remove(i);
            else if (holder != null && level.dimension().location().toString().equals(t.getString("Dimension"))) {
                var pos = position(t);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.SMALL_FLAME,
                        pos.x,pos.y,pos.z,2,.12,.08,.12,.012);
            }
        }
        if (list.isEmpty()) gun.removeTagKey(EMBERS);
    }

    // Sample the launch environment once, never per pellet or per game tick.
    static boolean nearFire(ServerPlayer player) {
        BlockPos pos = player.blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-4,-4,-4), pos.offset(4,4,4))) {
            if (pos.distSqr(p) > 16 || !player.level().hasChunkAt(p)) continue;
            var block = player.level().getBlockState(p);
            if (block.is(BlockTags.FIRE) || block.getFluidState().is(FluidTags.LAVA)
                    || CampfireBlock.isLitCampfire(block)) return true;
        }
        return false;
    }
}
