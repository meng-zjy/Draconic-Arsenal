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

/** Banked heat travels with the gun. A bounded queue holds uncollected impact positions. */
public final class CinderChamber {
    private static final String HEAT = "CinderHeat", EMBERS = "CinderEmbers";
    public static final String OPEN = "CinderFed", SHOT = "CinderShot", CLOSE = "CinderClaw", SUN = "CinderSun";
    public static final String CHARGE = "CinderCharge";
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

    enum Intake { MANUAL, REFUND, HARVEST }

    static void collect(ServerPlayer player, ItemStack gun, int value, Vec3 at, Intake intake) {
        if (value <= 0 || gun.isEmpty()) return;
        if (intake != Intake.MANUAL) {
            int received = Math.min(CAPACITY - heat(gun), value);
            if (received > 0) {
                if (intake == Intake.HARVEST) {
                    gun.getOrCreateTag().putLong(HARVEST,player.level().getGameTime());
                    gun.getOrCreateTag().putInt(HARVEST_FROM,heat(gun));
                }
                change(gun, received);
                CinderVolley.pull(player, at, intake);
            }
            value -= received;
            if (value == 0) return;
        }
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

    static void swallow(ServerPlayer player, ItemStack gun) {
        ListTag list = embers(gun);
        long now = player.level().getGameTime();
        int before = heat(gun);
        for (int i = 0; i < list.size() && heat(gun) < CAPACITY; i++) {
            var row = list.getCompound(i);
            if (!reachable(row, player)) continue;
            int take = Math.min(row.getInt("Value"), CAPACITY - heat(gun));
            change(gun, take);
            CinderVolley.pull(player, position(row), Intake.MANUAL);
            if (take == row.getInt("Value")) list.remove(i--);
            else row.putInt("Value", row.getInt("Value") - take);
        }
        if (heat(gun) == before) return;
        if (list.isEmpty()) gun.removeTagKey(EMBERS);
        gun.getOrCreateTag().putLong(OPEN, now);
        CindermawItem.voice(player, "ignivorus_fire_breath_start", .65f, 1.25f);
    }

    static void tick(ServerLevel level, ItemStack gun, boolean selected) {
        if (!gun.hasTag() || !gun.getTag().contains(EMBERS)) return;
        long now = level.getGameTime();
        if (now % 8 != 0) return;
        ListTag list = embers(gun);
        for (int i = list.size()-1; i >= 0; i--) {
            CompoundTag t = list.getCompound(i);
            if (!valid(t, now)) list.remove(i);
            else if (selected && level.dimension().location().toString().equals(t.getString("Dimension"))) {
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
