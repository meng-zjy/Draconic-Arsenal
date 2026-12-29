package dev.draconicarsenal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/** One tracked channel per player. Clients receive target IDs, never authority to select victims. */
public final class StormBreath extends Entity {
    private static final String ACTIVE = "draconic_arsenal:breath";
    private static final String READY = "draconic_arsenal:ready";
    private static final String NEXT_PULSE = "draconic_arsenal:next_pulse";
    private static final String STORED = "draconic_arsenal:charge";
    private static final String NEXT_RECALL = "draconic_arsenal:next_recall";
    public static final int PRIMARY = StormFlow.MARKS;
    public static final int LIMIT = StormLinks.TOTAL;
    public static final int OVERLOAD_CUE_TICKS = 9;
    private static final List<EntityDataAccessor<Integer>> MARKS = IntStream.range(0, LIMIT)
            .mapToObj(i -> integer()).toList();
    private static final EntityDataAccessor<Integer> CONNECTIONS = integer();
    private static final EntityDataAccessor<Integer> STRUCK = integer();
    private static final EntityDataAccessor<Integer> VICTIM = integer();
    private static final EntityDataAccessor<BlockPos> RETURN_ORIGIN =
            SynchedEntityData.defineId(StormBreath.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Long> COLLAPSE = SynchedEntityData.defineId(StormBreath.class, EntityDataSerializers.LONG);
    private static final List<EntityDataAccessor<Long>> RETURN_PATH = IntStream.range(0, LIMIT)
            .mapToObj(i -> SynchedEntityData.defineId(StormBreath.class, EntityDataSerializers.LONG)).toList();
    private static final EntityDataAccessor<Integer> OWNER = integer();
    private static final EntityDataAccessor<Integer> HIT = integer();
    private static final EntityDataAccessor<Integer> PROGRESS = integer();
    private static final EntityDataAccessor<Integer> DISCHARGE_A = integer();
    private static final EntityDataAccessor<Integer> DISCHARGE_B = integer();
    private static final EntityDataAccessor<Integer> CHARGE = integer();
    private static final List<EntityDataAccessor<Long>> PATH = IntStream.range(0, StormFlight.STEPS)
            .mapToObj(i -> SynchedEntityData.defineId(StormBreath.class, EntityDataSerializers.LONG)).toList();
    private static final EntityDataAccessor<Boolean> FIRING = SynchedEntityData.defineId(StormBreath.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Long> READY_AT = SynchedEntityData.defineId(StormBreath.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> START = SynchedEntityData.defineId(StormBreath.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> IGNITION = SynchedEntityData.defineId(StormBreath.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> RELEASED = SynchedEntityData.defineId(StormBreath.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> CONFIRMED = SynchedEntityData.defineId(StormBreath.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> STRIKE = SynchedEntityData.defineId(StormBreath.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> PULSE_TIME = SynchedEntityData.defineId(StormBreath.class, EntityDataSerializers.LONG);
    private final StormFlow flow = new StormFlow();
    private ServerPlayer caster;
    private ItemStack held;
    private StormTargets targets;
    private StormDamage damage;
    private int paidTicks;
    private final StormLinks links = new StormLinks();
    private final LivingEntity[] network = new LivingEntity[LIMIT];
    private final int[] markTicks = new int[LIMIT];
    private long nextLockSound, nextSearch;
    private boolean grazed;
    private Vec3 previousAim;
    private final Shot[] gaps = new Shot[StormFlight.STEPS * 2];
    private long lastAdvanced = Long.MIN_VALUE;
    private long pressedAt = -100;
    private long seenStart = -100, seenDischarge = -100;
    private long seenLink = -100;
    private boolean linkedOnClient;
    private record Shot(Vec3 position, Vec3 velocity, long launched) {}
    private final Shot[] flying = new Shot[StormFlight.STEPS];
    private boolean inFlight;
    private boolean arrived;

    public long flightPoint(int step) { return entityData.get(PATH.get(step)); }

    private static EntityDataAccessor<Integer> integer() {
        return SynchedEntityData.defineId(StormBreath.class, EntityDataSerializers.INT);
    }

    public StormBreath(EntityType<? extends StormBreath> type, Level level) {
        super(type, level);
        noPhysics = true;
        noCulling = true;
    }

    @Override
    protected void defineSynchedData() {
        for (var id : List.of(OWNER, STRUCK, VICTIM, HIT, DISCHARGE_A, DISCHARGE_B)) entityData.define(id, StormFlow.NONE);
        for (var id : PATH) entityData.define(id, 0L);
        for (var id : RETURN_PATH) entityData.define(id, 0L);
        entityData.define(RETURN_ORIGIN, BlockPos.ZERO);
        entityData.define(COLLAPSE, -100L);
        entityData.define(CONNECTIONS, 0);
        for (var id : MARKS) entityData.define(id, StormFlow.NONE);
        entityData.define(PROGRESS, 0);
        entityData.define(CHARGE, 0);
        entityData.define(FIRING, true);
        entityData.define(READY_AT, 0L);
        entityData.define(START, 0L);
        entityData.define(IGNITION, 0L);
        entityData.define(RELEASED, -100L);
        entityData.define(CONFIRMED, -100L);
        entityData.define(STRIKE, -100L);
        entityData.define(PULSE_TIME, -100L);
    }

    static StormBreath current(ServerPlayer player) {
        int id = player.getPersistentData().getInt(ACTIVE);
        Entity found = player.level().getEntity(id);
        return found instanceof StormBreath channel && channel.caster == player && !channel.isRemoved() ? channel : null;
    }

    static long readyAt(ServerPlayer player) {
        return player.getPersistentData().getLong(READY);
    }

    static int chargeOf(ServerPlayer player) {
        return player.getPersistentData().getInt(STORED);
    }

    static void press(ServerPlayer player, ItemStack stack) {
        // use() can precede the first paid use tick. Measure the pause at input,
        // without actually starting the effect until the shot is paid for.
        StormBreath channel = current(player);
        if (channel != null && channel.held == stack && !channel.firing()) {
            channel.pressedAt = player.level().getGameTime();
        }
    }

    static void channel(ServerPlayer player, ItemStack stack) {
        StormBreath channel = current(player);
        if (channel == null || channel.held != stack) {
            if (channel != null) channel.discard();
            channel = new StormBreath(DraconicArsenal.BREATH.get(), player.level());
            channel.caster = player;
            channel.held = stack;
            channel.targets = new StormTargets(player);
            channel.damage = new StormDamage(player, channel, channel.targets);
            channel.entityData.set(OWNER, player.getId());
            channel.beginSpray();
            channel.entityData.set(READY_AT, readyAt(player));
            channel.entityData.set(CHARGE, chargeOf(player));
            channel.setPos(player.getEyePosition());
            if (!player.level().addFreshEntity(channel)) return;
            player.getPersistentData().putInt(ACTIVE, channel.getId());
            channel.playOpening();
        } else if (!channel.firing()) {
            // The group outlives a short pause. Focus always starts from a fresh hit.
            channel.flow.breakFocus();
            channel.paidTicks = 0;
            channel.entityData.set(FIRING, true);
            channel.beginSpray();
            channel.entityData.set(DISCHARGE_A, StormFlow.NONE);
            channel.entityData.set(DISCHARGE_B, StormFlow.NONE);
            channel.entityData.set(STRIKE, -100L);
            channel.playOpening();
        }
        if (channel.paidTicks == 0) {
            channel.flow.deadlines(player.getPersistentData().getLong(NEXT_PULSE),
                    player.getPersistentData().getLong(NEXT_RECALL));
        }
        channel.advance(true);
    }

    static void release(ServerPlayer player) {
        StormBreath channel = current(player);
        if (channel == null || !channel.firing()) return;
        if (channel.paidTicks >= 5 && channel.overloadAge() >= OVERLOAD_CUE_TICKS && channel.collapseAge() >= 8) {
            channel.activation(DraconicArsenal.TAIL.get(), .85f, .61f);
        }
        channel.flow.breakFocus();
        channel.previousAim = null;
        channel.entityData.set(PROGRESS, 0);
        channel.entityData.set(RELEASED, player.level().getGameTime());
        channel.pressedAt = -100;
        channel.entityData.set(FIRING, false);
        channel.entityData.set(HIT, StormFlow.NONE);
        channel.damage.flush(List.of(), channel.overloadLeft() > 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (level().isClientSide) {
            if (key == START) seenStart = level().getGameTime();
            if (key == READY_AT) seenDischarge = level().getGameTime();
            if (key == CONNECTIONS) {
                // A new branch, a different parent or a periodic damage pulse is not a new chain.
                // Ignore initial tracking data and chains left behind after releasing the trigger.
                boolean linked = entityData.get(CONNECTIONS) != 0;
                if (linked && !linkedOnClient && tickCount > 0 && firing() && seenLink < entityData.get(IGNITION)) {
                    seenLink = level().getGameTime();
                }
                linkedOnClient = linked;
            }
        }
        int slot = MARKS.indexOf(key);
        if (slot >= 0) markTicks[slot] = tickCount;
    }

    public float markAge(int slot, float partial) { return tickCount - markTicks[slot] + partial; }
    public LivingEntity mark(int slot) { return living(entityData.get(MARKS.get(slot))); }
    public boolean marked() {
        for (int i = 0; i < PRIMARY; ++i) if (mark(i) != null) return true;
        return false;
    }
    public int parent(int slot) { return StormLinks.parent(entityData.get(CONNECTIONS), slot); }
    public LivingEntity struck() { return living(entityData.get(STRUCK)); }
    public boolean focused() { return entityData.get(PROGRESS) == StormFlow.DWELL; }
    public boolean firing() { return entityData.get(FIRING); }
    public int casterId() { return entityData.get(OWNER); }
    public LivingEntity hit() { return living(entityData.get(HIT)); }
    public float progress() { return entityData.get(PROGRESS) / (float) StormFlow.DWELL; }
    public int chargeTicks() { return entityData.get(CHARGE); }
    public long pulseAge() { return level().getGameTime() - entityData.get(PULSE_TIME); }
    public long linkAge() { return level().getGameTime() - seenLink; }
    // A new press during an existing overload must not replay the opening or retarget its bolts.
    public int overloadAge() { return StormFlow.OVERLOAD - overloadLeft(); }
    public boolean dischargedHere() { return entityData.get(DISCHARGE_A) != StormFlow.NONE; }
    public Entity dischargedTarget(boolean second) {
        return level().getEntity(entityData.get(second ? DISCHARGE_B : DISCHARGE_A));
    }
    public long confirmedAge() { return level().getGameTime() - entityData.get(CONFIRMED); }
    public long sprayAge() { return Math.max(0, level().getGameTime() - entityData.get(START)); }
    // Client clocks can lead the first tracked segment by a tick. Keep the initial
    // compression visible, but never replay it for somebody entering tracking range.
    public long visibleSprayAge() {
        return StormIgnition.visibleAge(sprayAge(), level().getGameTime() - seenStart);
    }
    public int visibleOverloadAge() {
        return (int) StormIgnition.visibleAge(overloadAge(), level().getGameTime() - seenDischarge);
    }
    public long ignitionAge() { return Math.max(0, level().getGameTime() - entityData.get(IGNITION)); }
    public long idleAge() { return level().getGameTime() - entityData.get(RELEASED); }
    public boolean resumed() { return !entityData.get(START).equals(entityData.get(IGNITION)); }
    public long collapseAge() { return level().getGameTime() - entityData.get(COLLAPSE); }
    public int victimSlot() { return entityData.get(VICTIM); }
    public int returnTo(int slot) { return (int) ((entityData.get(RETURN_PATH.get(slot)) >>> 51) & 15) - 1; }
    public int returnDepth(int slot) { return (int) (entityData.get(RETURN_PATH.get(slot)) >>> 55); }
    public Vec3 returnPoint(int i) {
        long v = entityData.get(RETURN_PATH.get(i));
        return Vec3.atLowerCornerOf(entityData.get(RETURN_ORIGIN)).add(StormFlight.x(v), StormFlight.y(v), StormFlight.z(v));
    }
    public long boltAge() { return level().getGameTime() - entityData.get(STRIKE); }
    public long cooldown() { return Math.max(0, entityData.get(READY_AT) - level().getGameTime()); }
    public static int activeTicks(long cooldown) {
        return (int) Math.max(0, cooldown - (StormFlow.RECHARGE - StormFlow.OVERLOAD));
    }
    public int overloadLeft() { return activeTicks(cooldown()); }
    public boolean canOverload() {
        return StormFlow.ready(cooldown(), firing(), marked(), chargeTicks());
    }

    private LivingEntity living(int id) {
        return id != StormFlow.NONE && level().getEntity(id) instanceof LivingEntity target && target.isAlive() ? target : null;
    }

    void overload() {
        if (!canOverload()) return;
        // Recheck exposure on the skill packet, even between pulses.
        refresh(true, true);
        List<LivingEntity> marked = new ArrayList<>();
        for (int i = 0; i < PRIMARY; i++) if (network[i] != null) marked.add(network[i]);
        if (marked.isEmpty()) return;
        setCharge(0);
        flow.restartStrikes();
        LivingEntity primary = marked.contains(hit()) ? hit() : marked.get(0);
        entityData.set(DISCHARGE_A, primary.getId());
        entityData.set(DISCHARGE_B, marked.stream().filter(e -> e != primary)
                .mapToInt(Entity::getId).findFirst().orElse(StormFlow.NONE));
        long ready = level().getGameTime() + StormFlow.RECHARGE;
        caster.getPersistentData().putLong(READY, ready);
        entityData.set(READY_AT, ready);
        // A chain pulse can arrive just before the skill packet in the same tick.
        // Cut only this player's private feedback before playing the opening.
        for (var cue : List.of(DraconicArsenal.CONTACT, DraconicArsenal.SURGE, DraconicArsenal.INHALE)) {
            caster.connection.send(new ClientboundStopSoundPacket(cue.getId(), SoundSource.PLAYERS));
        }
        // Keep the crack above the local firing loop without widening its multiplayer range.
        activation(DraconicArsenal.GATHER.get(), 1.48f, .86f);
        activation(DraconicArsenal.HOWL.get(), .22f, .16f);

        // Spend first, then resolve one bounded discharge through the regular damage path.
        for (LivingEntity target : marked) {
            damage.add(target, marked.size() == 1 ? 16 : 8, 10);
            caster.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY(.55),
                    target.getZ(), 14, .38, .55, .38, .25);
        }
        confirmDamage(marked, true, true);
    }

    private void beginSpray() {
        // START is also the cut-off for the previous press's in-flight shots.
        long now = level().getGameTime();
        entityData.set(START, now);
        if (!StormIgnition.resume(entityData.get(RELEASED), pressedAt, now)) entityData.set(IGNITION, now);
    }

    private void playOpening() {
        if (!resumed() && overloadAge() >= OVERLOAD_CUE_TICKS) {
            activation(DraconicArsenal.PULSE.get(), 1.14f, .79f);
        }
    }

    private void activation(SoundEvent event, float localVolume, float nearbyVolume) {
        caster.playNotifySound(event, SoundSource.PLAYERS, localVolume, 1f);
        level().playSound(caster, getX(), getY(), getZ(), event, SoundSource.PLAYERS, nearbyVolume, 1f);
    }

    private boolean exposed(LivingEntity target) {
        return targets.valid(target) && !target.isInvulnerable() && caster.hasLineOfSight(target);
    }

    private void confirmDamage(List<LivingEntity> priority, boolean overloaded, boolean heavy) {
        confirmDamage(priority, overloaded, heavy, null);
    }

    private void confirmDamage(List<LivingEntity> priority, boolean overloaded, boolean heavy, LivingEntity recalled) {
        float before = recalled == null ? 0 : recalled.getHealth() + recalled.getAbsorptionAmount();
        if (!damage.flush(priority, overloaded)) return;
        // A different graze in this batch must not turn a blocked bite into a successful one.
        if (recalled != null && recalled.getHealth() + recalled.getAbsorptionAmount() < before) {
            entityData.set(COLLAPSE, level().getGameTime());
            for (var cue : List.of(DraconicArsenal.CONTACT, DraconicArsenal.SURGE, DraconicArsenal.LOCK)) {
                caster.connection.send(new ClientboundStopSoundPacket(cue.getId(), SoundSource.PLAYERS));
            }
            float volume = overloadAge() < OVERLOAD_CUE_TICKS ? .14f : .43f;
            activation(DraconicArsenal.BITE.get(), volume, .73f * volume);
        }
        long since = confirmedAge();
        entityData.set(CONFIRMED, level().getGameTime());
        // One feedback sound per volley, even if the chain hit eight targets.
        if (overloadAge() >= OVERLOAD_CUE_TICKS && collapseAge() >= 8 && (since >= 3 || (heavy && since > 0))) {
            float pitch = heavy ? .83f : 1.03f + caster.getRandom().nextFloat() * .16f;
            caster.playNotifySound(DraconicArsenal.CONTACT.get(), SoundSource.PLAYERS, heavy ? .34f : .22f, pitch);
        }
    }

    private void setCharge(int ticks) {
        if (chargeTicks() == ticks) return;
        // Share the reserve across presses and copies of Stormcall. Only the server may spend it.
        caster.getPersistentData().putInt(STORED, ticks);
        entityData.set(CHARGE, ticks);
        if (ticks == StormFlow.FULL_CHARGE) {
            caster.playNotifySound(DraconicArsenal.INHALE.get(), SoundSource.PLAYERS, .48f, 1f);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        if (caster == null || !caster.isAlive() || caster.isRemoved() || caster.isSpectator()
                || caster.level() != level() || current(caster) != this || caster.getMainHandItem() != held) {
            discard();
            return;
        }
        setPos(caster.getEyePosition());
        if (firing() && caster.getUseItem() != held) release(caster);
        if (!firing() && !isRemoved()) advance(false);
    }

    // Resample direction only across a small change between adjacent paid shots. A sample
    // travels and stops just like a regular shot. It cannot charge, focus or add direct damage.
    private void sweepGaps(Vec3 eye, Vec3 aim, boolean spraying) {
        for (int i = gaps.length - 1; i >= 0; i--) {
            Shot shot = gaps[i];
            gaps[i] = null;
            if (shot == null || shot.launched() < entityData.get(START)) continue;
            var hit = targets.sweep(shot.position(), shot.position().add(shot.velocity()), null, true);
            if (hit.target() != null && !hit.target().isInvulnerable()) {
                flow.mark(hit.target().getId());
                grazed = true;
            } else if (!hit.stopped() && i + 2 < gaps.length) {
                gaps[i + 2] = new Shot(hit.point(), shot.velocity(), shot.launched());
                inFlight = true;
            }
        }
        if (spraying && previousAim != null) {
            int n = StormFlight.between(previousAim.dot(aim));
            for (int i = 0; i < n; ++i) {
                Vec3 dir = previousAim.lerp(aim, (i + 1.0) / (n + 1)).normalize();
                gaps[i] = new Shot(eye, dir.scale(StormFlight.SPEED), level().getGameTime());
            }
        }
        previousAim = spraying ? aim : null;
    }

    /** Resolve oldest first. If two distances converge this tick, only the newest can advance marks. */
    private LivingEntity fly(boolean spraying) {
        LivingEntity direct = null;
        LivingEntity preferred = living(flow.preferred());
        Vec3 eye = caster.getEyePosition();
        List<SynchedEntityData.DataValue<?>> edges = null;
        inFlight = spraying;
        arrived = false;
        grazed = false;
        Vec3 aim = caster.getLookAngle();
        sweepGaps(eye, aim, spraying);
        for (int i = flying.length - 1; i >= 0; i--) {
            Shot shot = flying[i];
            flying[i] = null;
            long sample = 0;
            if (shot != null) {
                var collision = targets.sweep(shot.position(), shot.position().add(shot.velocity()), preferred, false);
                Vec3 offset = collision.point().subtract(eye);
                sample = StormFlight.pack(offset.x, offset.y, offset.z, collision.stopped(), collision.target() != null);
                if (!collision.stopped() && i + 1 < flying.length) {
                    flying[i + 1] = new Shot(collision.point(), shot.velocity(), shot.launched());
                    inFlight = true;
                } else {
                    arrived = true;
                    if (collision.target() != null && !collision.target().isInvulnerable()) {
                        if (shot.launched() < entityData.get(START)) {
                            damage.add(collision.target(), .5f);
                        } else {
                            if (direct != null) {
                                damage.add(direct, .5f);
                                flow.mark(direct.getId());
                            }
                            direct = collision.target();
                        }
                    }
                }
            }
            var slot = PATH.get(i);
            long prior = entityData.get(slot);
            entityData.set(slot, sample);
            // Hurt packets go out immediately. Send new leading/trailing edges in front of them,
            // leaving ordinary motion and late joiners to vanilla entity tracking.
            if ((prior == 0) != (sample == 0) || StormFlight.stopped(prior) != StormFlight.stopped(sample)
                    || StormFlight.hit(prior) != StormFlight.hit(sample)) {
                if (edges == null) edges = new ArrayList<>();
                edges.add(SynchedEntityData.DataValue.create(slot, sample));
            }
        }
        if (edges != null) {
            caster.serverLevel().getChunkSource().broadcast(this, new ClientboundSetEntityDataPacket(getId(), edges));
        }
        if (spraying) {
            flying[0] = new Shot(eye, aim.scale(StormFlight.SPEED), level().getGameTime());
        }
        return direct;
    }

    private boolean changed(boolean overloaded) {
        for (int i = 0; i < PRIMARY; ++i) {
            if (flow.id(i) != entityData.get(MARKS.get(i))) return true;
        }
        for (int i = 0; i < LIMIT; i++) {
            if (network[i] != null && (!targets.valid(network[i]) || network[i].isInvulnerable() || i >= PRIMARY && !overloaded)) return true;
        }
        return false;
    }

    private void refresh(boolean overloaded, boolean fill) {
        int mask = 0;
        for (int i = 0; i < PRIMARY; i++) {
            LivingEntity target = living(flow.id(i));
            if (target != null && exposed(target)) {
                network[i] = target;
                mask |= 1 << i;
            } else {
                network[i] = null;
                if (flow.id(i) != StormFlow.NONE) flow.forget(i);
            }
        }
        links.build(mask, (i, j) -> targets.linkCost(network[i], network[j]));
        if (overloaded && mask != 0) {
            boolean search = fill && level().getGameTime() >= nextSearch;
            targets.branches(network, links, search);
            if (search) nextSearch = level().getGameTime() + StormFlow.PULSE;
        }
        else java.util.Arrays.fill(network, PRIMARY, LIMIT, null);
        for (int i = 0; i < LIMIT; ++i) {
            entityData.set(MARKS.get(i), network[i] == null ? StormFlow.NONE : network[i].getId());
        }
        entityData.set(CONNECTIONS, links.packed());
    }

    private LivingEntity collapse(LivingEntity direct, long now) {
        if (!flow.canRecall(now)) return null;
        int root = flow.slot(direct.getId());
        if (root < 0) return null;
        int count = links.orient(root);
        if (count < 2) return null;
        caster.getPersistentData().putLong(NEXT_RECALL, flow.recall(now));
        // Snapshot the route so a kill, turn or new mark cannot drag the returning spark.
        BlockPos origin = caster.blockPosition();
        entityData.set(RETURN_ORIGIN, origin);
        entityData.set(VICTIM, root);
        for (int i = 0; i < LIMIT; i++) {
            long point = 0;
            if (i == root || links.route(i) != StormFlow.NONE) {
                Vec3 delta = network[i].getBoundingBox().getCenter().subtract(Vec3.atLowerCornerOf(origin));
                point = StormFlight.pack(delta.x, delta.y, delta.z, false, false)
                        | (long) (links.route(i) + 1) << 51 | (long) links.depth(i) << 55;
            }
            entityData.set(RETURN_PATH.get(i), point);
        }
        damage.add(direct, StormFlow.biteDamage(count), 12);
        return direct;
    }

    private void advance(boolean spraying) {
        long now = level().getGameTime();
        if (lastAdvanced == now) return;
        lastAdvanced = now;
        LivingEntity direct = fly(spraying);
        int hitId = direct == null ? StormFlow.NONE : direct.getId();
        boolean overloaded = overloadLeft() > 0;
        setCharge(StormFlow.chargeAfterTick(chargeTicks(), direct != null, overloaded));
        float amount = flow.advance(hitId, overloaded, grazed);
        boolean dirty = changed(overloaded);
        boolean wasLinked = entityData.get(CONNECTIONS) != 0;
        boolean ready = flow.pulseReady(now);
        // Check moving links before every damage event. An isolated mark needs no world search.
        if (dirty || flow.struck() || ready && (wasLinked || overloaded && flow.marked() && now >= nextSearch)
                || flow.marked() && now % StormFlow.PULSE == 0) {
            refresh(overloaded, ready && (spraying || wasLinked));
        }
        boolean linked = entityData.get(CONNECTIONS) != 0;
        boolean initial = linked && !wasLinked;
        LivingEntity recalled = spraying && direct != null ? collapse(direct, now) : null;
        boolean bolt = flow.struck() && recalled == null;
        damage.add(direct, amount + (bolt ? StormFlow.BOLT_DAMAGE : 0), bolt ? 6 : 0);
        if (bolt) {
            entityData.set(STRUCK, hitId);
            entityData.set(STRIKE, now);
            if (overloadAge() >= OVERLOAD_CUE_TICKS) {
                float pitch = overloaded ? 1.13f : 1f;
                caster.playNotifySound(DraconicArsenal.FALL.get(), SoundSource.PLAYERS, .61f, pitch);
                level().playSound(caster, direct.getX(), direct.getY(), direct.getZ(),
                        DraconicArsenal.FALL.get(), SoundSource.PLAYERS, .82f, pitch);
            }
        }
        boolean pulsed = linked && ready;
        List<LivingEntity> priority = pulsed ? pulse(overloaded, initial, now) : List.of();
        if (recalled != null) priority = List.of(recalled);
        if (spraying) ++paidTicks;
        boolean fresh = direct != null && entityData.get(HIT) != hitId;
        if (fresh || paidTicks % 4 == 0 || pulsed || flow.struck() || (!spraying && damage.hasPending())) {
            confirmDamage(priority, overloaded, pulsed || flow.struck(), recalled);
        }
        // A wall hit leaves no marks. Keep the channel through a press on the last
        // warm tick, even if the first paid use tick hasn't run yet.
        if (!spraying && caster.getUseItem() != held && !StormIgnition.warm(idleAge())
                && !flow.marked() && !inFlight && !arrived
                && !damage.hasPending() && collapseAge() >= 10) {
            discard();
            return;
        }
        boolean focus = flow.dwell() == StormFlow.DWELL && (fresh || !focused());
        if (spraying && (initial || focus) && overloadAge() >= OVERLOAD_CUE_TICKS && collapseAge() >= 8 && now >= nextLockSound) {
            var cue = initial ? DraconicArsenal.LINK : linked ? DraconicArsenal.LOCK : DraconicArsenal.FOCUS;
            caster.playNotifySound(cue.get(), SoundSource.PLAYERS, .51f, 1f);
            nextLockSound = now + 3;
        }
        entityData.set(HIT, hitId);
        entityData.set(PROGRESS, flow.dwell());
    }

    private List<LivingEntity> pulse(boolean overloaded, boolean initial, long now) {
        caster.getPersistentData().putLong(NEXT_PULSE, flow.pulse(now));
        entityData.set(PULSE_TIME, now);
        int mask = links.connected();
        int count = Integer.bitCount(mask & ((1 << PRIMARY) - 1));
        float power = StormFlow.pulseDamage(count, firing(), overloaded);
        List<LivingEntity> hit = new ArrayList<>(LIMIT);
        for (int i = 0; i < LIMIT; i++) {
            if ((mask & (1 << i)) == 0) continue;
            hit.add(network[i]);
            boolean temp = i >= PRIMARY;
            int slow = firing() ? (temp ? 4 : initial ? 6 : 0) : 0;
            damage.add(network[i], temp ? 5 : power, slow);
        }
        if (firing() && overloadAge() >= OVERLOAD_CUE_TICKS) {
            boolean accent = overloaded && overloadAge() >= 30 && overloadAge() % 40 < StormFlow.PULSE;
            caster.playNotifySound(accent ? DraconicArsenal.FALL.get() : DraconicArsenal.SURGE.get(),
                    SoundSource.PLAYERS, accent ? .67f : overloaded ? .48f : .39f, .92f + caster.getRandom().nextFloat() * .16f);
        }
        return hit;
    }

    @Override public boolean shouldRenderAtSqrDistance(double distanceSquared) { return distanceSquared < 96 * 96; }
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
