package dev.draconicarsenal;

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
    private static final EntityDataAccessor<Integer> PIN = integer();
    private static final EntityDataAccessor<Integer> CHOSEN = integer();
    private static final EntityDataAccessor<Long> COLLAPSE = SynchedEntityData.defineId(StormBreath.class, EntityDataSerializers.LONG);
    private static final List<EntityDataAccessor<Long>> RETURN_PATH = IntStream.range(0, 3)
            .mapToObj(i -> SynchedEntityData.defineId(StormBreath.class, EntityDataSerializers.LONG)).toList();
    private static final EntityDataAccessor<Integer> OWNER = integer();
    private static final EntityDataAccessor<Integer> FIRST = integer();
    private static final EntityDataAccessor<Integer> SECOND = integer();
    private static final EntityDataAccessor<Integer> HIT = integer();
    private static final EntityDataAccessor<Integer> PROGRESS = integer();
    private static final EntityDataAccessor<Integer> DISCHARGE_A = integer();
    private static final EntityDataAccessor<Integer> DISCHARGE_B = integer();
    private static final EntityDataAccessor<Integer> CHARGE = integer();
    private static final EntityDataAccessor<Integer> ORIGINS = integer();
    private static final List<EntityDataAccessor<Integer>> ARCS = List.of(integer(), integer(), integer());
    private static final List<EntityDataAccessor<Long>> PATH = IntStream.range(0, StormFlight.STEPS)
            .mapToObj(i -> SynchedEntityData.defineId(StormBreath.class, EntityDataSerializers.LONG)).toList();
    private static final EntityDataAccessor<Boolean> FIRING = SynchedEntityData.defineId(StormBreath.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Long> READY_AT = SynchedEntityData.defineId(StormBreath.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> START = SynchedEntityData.defineId(StormBreath.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> CONFIRMED = SynchedEntityData.defineId(StormBreath.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> STRIKE = SynchedEntityData.defineId(StormBreath.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> ARC_TIME = SynchedEntityData.defineId(StormBreath.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> PULSE_TIME = SynchedEntityData.defineId(StormBreath.class, EntityDataSerializers.LONG);
    private final StormFlow flow = new StormFlow();
    private ServerPlayer caster;
    private ItemStack held;
    private StormTargets targets;
    private StormDamage damage;
    private int paidTicks;
    private long lastAdvanced = Long.MIN_VALUE;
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
        for (var id : List.of(OWNER, FIRST, SECOND, HIT, DISCHARGE_A, DISCHARGE_B)) entityData.define(id, StormFlow.NONE);
        for (var id : PATH) entityData.define(id, 0L);
        for (var id : RETURN_PATH) entityData.define(id, 0L);
        entityData.define(COLLAPSE, -100L);
        entityData.define(PIN, -1);
        entityData.define(CHOSEN, StormFlow.NONE);
        entityData.define(ORIGINS, 0);
        for (var id : ARCS) entityData.define(id, 0);
        entityData.define(PROGRESS, 0);
        entityData.define(CHARGE, 0);
        entityData.define(FIRING, true);
        entityData.define(READY_AT, 0L);
        entityData.define(START, 0L);
        entityData.define(CONFIRMED, -100L);
        entityData.define(STRIKE, -100L);
        entityData.define(ARC_TIME, -100L);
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
            channel.entityData.set(START, player.level().getGameTime());
            channel.entityData.set(READY_AT, readyAt(player));
            channel.entityData.set(CHARGE, chargeOf(player));
            channel.setPos(player.getEyePosition());
            if (!player.level().addFreshEntity(channel)) return;
            player.getPersistentData().putInt(ACTIVE, channel.getId());
            if (channel.overloadAge() >= 9) channel.activation(DraconicArsenal.PULSE.get(), .96f, .79f);
        } else if (!channel.firing()) {
            // Preserve the last paid shots, but do not carry a lingering chain into a new press.
            channel.flow.clear();
            channel.entityData.set(COLLAPSE, -100L);
            channel.paidTicks = 0;
            channel.entityData.set(FIRING, true);
            channel.entityData.set(START, player.level().getGameTime());
            channel.entityData.set(DISCHARGE_A, StormFlow.NONE);
            channel.entityData.set(DISCHARGE_B, StormFlow.NONE);
            channel.entityData.set(STRIKE, -100L);
            channel.entityData.set(PULSE_TIME, -100L);
            channel.entityData.set(ARC_TIME, -100L);
            if (channel.overloadAge() >= 9) channel.activation(DraconicArsenal.PULSE.get(), .96f, .79f);
        }
        if (channel.paidTicks == 0) {
            channel.flow.inheritPulseLock(player.getPersistentData().getLong(NEXT_PULSE) - player.level().getGameTime());
        }
        channel.advance(true);
    }

    static void release(ServerPlayer player) {
        StormBreath channel = current(player);
        if (channel == null || !channel.firing()) return;
        if (channel.paidTicks >= 5 && channel.overloadAge() >= 9) {
            channel.activation(DraconicArsenal.TAIL.get(), .57f, .43f);
        }
        channel.flow.unpin();
        channel.entityData.set(PIN, -1);
        channel.entityData.set(CHOSEN, StormFlow.NONE);
        channel.entityData.set(FIRING, false);
        channel.entityData.set(HIT, StormFlow.NONE);
        channel.damage.flush(List.of(), channel.overloadLeft() > 0);
        if (!channel.inFlight && !channel.flow.linked() && !channel.arrived) channel.discard();
    }

    // Animate once when tracking reports mark II. No extra packets or local prediction.
    private int markTick = -100;

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (SECOND.equals(key)) markTick = tickCount;
    }

    public float markAge(float partial) { return tickCount - markTick + partial; }

    public boolean firing() { return entityData.get(FIRING); }
    public int casterId() { return entityData.get(OWNER); }
    public LivingEntity first() { return living(entityData.get(FIRST)); }
    public LivingEntity second() { return living(entityData.get(SECOND)); }
    public LivingEntity hit() { return living(entityData.get(HIT)); }
    public float progress() { return entityData.get(PROGRESS) / (float) StormFlow.DWELL; }
    public int chargeTicks() { return entityData.get(CHARGE); }
    public long pulseAge() { return level().getGameTime() - entityData.get(PULSE_TIME); }
    // A new press during an existing overload must not replay the opening or retarget its bolts.
    public int overloadAge() { return StormFlow.OVERLOAD - overloadLeft(); }
    public boolean dischargedHere() { return entityData.get(DISCHARGE_A) != StormFlow.NONE; }
    public Entity dischargedTarget(boolean second) {
        return level().getEntity(entityData.get(second ? DISCHARGE_B : DISCHARGE_A));
    }
    public long confirmedAge() { return level().getGameTime() - entityData.get(CONFIRMED); }
    public long sprayAge() { return Math.max(0, level().getGameTime() - entityData.get(START)); }
    public int pinProgress() { return entityData.get(PIN); }
    public LivingEntity chosen() { return living(entityData.get(CHOSEN)); }
    public long collapseAge() { return level().getGameTime() - entityData.get(COLLAPSE); }
    public Vec3 returnPoint(int i) {
        long v = entityData.get(RETURN_PATH.get(i));
        return new Vec3(StormFlight.x(v), StormFlight.y(v), StormFlight.z(v));
    }
    public long boltAge() { return level().getGameTime() - entityData.get(STRIKE); }
    public double arcStart(int index) { return (entityData.get(ORIGINS) >>> (index * 8) & 255) / 255.0; }
    public int arc(int index) { return level().getGameTime() - entityData.get(ARC_TIME) < 5 ? entityData.get(ARCS.get(index)) : 0; }
    public long cooldown() { return Math.max(0, entityData.get(READY_AT) - level().getGameTime()); }
    public static int activeTicks(long cooldown) {
        return (int) Math.max(0, cooldown - (StormFlow.RECHARGE - StormFlow.OVERLOAD));
    }
    public int overloadLeft() { return activeTicks(cooldown()); }
    public boolean canOverload() {
        return StormFlow.ready(cooldown(), firing(), first() != null && second() != null, chargeTicks());
    }

    private LivingEntity living(int id) {
        return id != StormFlow.NONE && level().getEntity(id) instanceof LivingEntity target && target.isAlive() ? target : null;
    }

    void overload() {
        if (!canOverload()) return;
        LivingEntity first = first();
        LivingEntity second = second();
        // Recheck the pair on the skill packet, even between two chain pulses.
        if (!exposed(first) || !exposed(second)) return;
        if (first != second && !targets.visible(first.getBoundingBox().getCenter(), second.getBoundingBox().getCenter())) return;
        setCharge(0);
        flow.restartStrikes();
        entityData.set(DISCHARGE_A, first.getId());
        if (second != first) entityData.set(DISCHARGE_B, second.getId());
        long ready = level().getGameTime() + StormFlow.RECHARGE;
        caster.getPersistentData().putLong(READY, ready);
        entityData.set(READY_AT, ready);
        // A chain pulse can arrive just before the skill packet in the same tick.
        // Cut only this player's private feedback before playing the opening.
        caster.connection.send(new ClientboundStopSoundPacket(DraconicArsenal.CONTACT.getId(), SoundSource.PLAYERS));
        caster.connection.send(new ClientboundStopSoundPacket(DraconicArsenal.SURGE.getId(), SoundSource.PLAYERS));
        activation(DraconicArsenal.GATHER.get(), 1f, .75f);
        activation(DraconicArsenal.HOWL.get(), .96f, .58f);

        // Spend first, then resolve one bounded discharge through the regular damage path.
        List<LivingEntity> marked = first == second ? List.of(first) : List.of(first, second);
        for (LivingEntity target : marked) {
            damage.add(target, flow.dischargeDamage(target.getId()), 10);
            caster.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY(.55),
                    target.getZ(), 14, .38, .55, .38, .25);
        }
        confirmDamage(marked, true, true);
    }

    private void activation(SoundEvent event, float localVolume, float nearbyVolume) {
        caster.playNotifySound(event, SoundSource.PLAYERS, localVolume, 1f);
        level().playSound(caster, getX(), getY(), getZ(), event, SoundSource.PLAYERS, nearbyVolume, 1f);
    }

    private boolean exposed(LivingEntity target) {
        return targets.valid(target) && caster.hasLineOfSight(target);
    }

    private void confirmDamage(List<LivingEntity> priority, boolean overloaded, boolean heavy) {
        if (!damage.flush(priority, overloaded)) return;
        long since = confirmedAge();
        entityData.set(CONFIRMED, level().getGameTime());
        // One feedback sound per volley, even if the chain hit eight targets.
        if (overloadAge() >= 8 && (since >= 3 || (heavy && since > 0))) {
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

    private void validate(int id) {
        if (id != StormFlow.NONE && !targets.valid(living(id))) flow.forget(id);
    }

    /** Resolve oldest first. If two distances converge this tick, only the newest can advance marks. */
    private LivingEntity fly(boolean spraying) {
        LivingEntity direct = null;
        LivingEntity preferred = living(flow.preferred());
        Vec3 eye = caster.getEyePosition();
        List<SynchedEntityData.DataValue<?>> edges = null;
        inFlight = spraying;
        arrived = false;
        for (int i = flying.length - 1; i >= 0; i--) {
            Shot shot = flying[i];
            flying[i] = null;
            long sample = 0;
            if (shot != null) {
                var collision = targets.sweep(shot.position(), shot.position().add(shot.velocity()), preferred);
                Vec3 offset = collision.point().subtract(eye);
                sample = StormFlight.pack(offset.x, offset.y, offset.z, collision.stopped(), collision.target() != null);
                if (!collision.stopped() && i + 1 < flying.length) {
                    flying[i + 1] = new Shot(collision.point(), shot.velocity(), shot.launched());
                    inFlight = true;
                } else {
                    arrived = true;
                    if (collision.target() != null) {
                        if (shot.launched() < entityData.get(START)) {
                            damage.add(collision.target(), .5f);
                        } else {
                            damage.add(direct, .5f);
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
            flying[0] = new Shot(eye, caster.getLookAngle().scale(StormFlight.SPEED), level().getGameTime());
        }
        return direct;
    }

    private boolean routeOpen(LivingEntity victim) {
        if (!exposed(victim) || victim.isInvulnerable()) return false;
        LivingEntity a = living(flow.first()), b = living(flow.second());
        if (!exposed(a) || !exposed(b)) return false;
        Vec3 x = a.getBoundingBox().getCenter(), y = b.getBoundingBox().getCenter();
        Vec3 z = victim.getBoundingBox().getCenter();
        return targets.visible(x, y) && targets.visible(x, z) && targets.visible(y, z);
    }

    private LivingEntity collapse(boolean overloaded) {
        LivingEntity victim = living(flow.selection());
        if (!routeOpen(victim)) return null;
        // Keep the exact end positions for the returning arcs even after both marks disappear.
        int[] ids = {flow.first(), flow.second(), victim.getId()};
        for (int i = 0; i < ids.length; i++) {
            Vec3 delta = living(ids[i]).getBoundingBox().getCenter().subtract(caster.getEyePosition());
            entityData.set(RETURN_PATH.get(i), StormFlight.pack(delta.x, delta.y, delta.z, true, true));
        }
        entityData.set(COLLAPSE, level().getGameTime());
        flow.collapse(victim.getId());
        damage.add(victim, overloaded ? 16 : 12, 12);
        if (overloadAge() >= 8) activation(DraconicArsenal.FALL.get(), .84f, .64f);
        return victim;
    }

    private void advance(boolean spraying) {
        if (lastAdvanced == level().getGameTime()) return;
        lastAdvanced = level().getGameTime();
        validate(flow.first());
        validate(flow.second());
        LivingEntity direct = fly(spraying);
        int hitId = direct == null ? StormFlow.NONE : direct.getId();
        boolean overloaded = overloadLeft() > 0;
        setCharge(StormFlow.chargeAfterTick(chargeTicks(), direct != null && !direct.isInvulnerable(), overloaded));
        boolean pin = spraying && caster.isShiftKeyDown();
        LivingEntity recalled = spraying && !pin && entityData.get(CHOSEN) != StormFlow.NONE
                && flow.selection() == entityData.get(CHOSEN) ? collapse(overloaded) : null;
        float amount = flow.advance(hitId, overloaded, pin);
        damage.add(direct, amount, flow.struck() ? 6 : 0);
        if (flow.struck()) {
            entityData.set(STRIKE, level().getGameTime());
            if (overloadAge() >= 8) {
                float pitch = overloaded ? 1.13f : 1f;
                caster.playNotifySound(DraconicArsenal.FALL.get(), SoundSource.PLAYERS, .61f, pitch);
                level().playSound(caster, direct.getX(), direct.getY(), direct.getZ(),
                        DraconicArsenal.FALL.get(), SoundSource.PLAYERS, .82f, pitch);
            }
        }
        if (entityData.get(SECOND) != flow.second()) {
            // Never move a fading bolt or an old branch to a newly acquired target.
            entityData.set(ARC_TIME, -100L);
            entityData.set(PULSE_TIME, -100L);
            entityData.set(STRIKE, -100L);
        }
        List<LivingEntity> pulseTargets = flow.pulsed() ? pulse(overloaded) : List.of();
        if (recalled != null) pulseTargets = List.of(recalled);
        if (spraying) ++paidTicks;
        boolean fresh = direct != null && entityData.get(HIT) != hitId;
        if (recalled != null || fresh || paidTicks % 4 == 0 || flow.pulsed() || flow.struck() || (!spraying && damage.hasPending())) {
            confirmDamage(pulseTargets, overloaded, recalled != null || flow.pulsed() || flow.struck());
        }
        if (flow.expired()) flow.clear();
        if (!spraying && !flow.linked() && !inFlight && !arrived && !damage.hasPending()) {
            discard();
            return;
        }
        if (entityData.get(SECOND) != flow.second() && flow.second() != StormFlow.NONE && overloadAge() >= 8) {
            caster.playNotifySound(flow.focused() ? DraconicArsenal.FOCUS.get() : DraconicArsenal.LINK.get(),
                    SoundSource.PLAYERS, .51f, 1f);
        }
        int chosen = flow.selection();
        if (chosen != StormFlow.NONE && !routeOpen(living(chosen))) chosen = StormFlow.NONE;
        if (chosen != StormFlow.NONE && entityData.get(CHOSEN) != chosen && overloadAge() >= 8) {
            caster.playNotifySound(DraconicArsenal.FOCUS.get(), SoundSource.PLAYERS, .53f, 1.32f);
        }
        entityData.set(PIN, flow.pinned() ? flow.selectProgress() : -1);
        entityData.set(CHOSEN, chosen);
        entityData.set(FIRST, flow.first());
        entityData.set(SECOND, flow.second());
        entityData.set(HIT, hitId);
        entityData.set(PROGRESS, flow.dwell());
    }

    private List<LivingEntity> pulse(boolean overloaded) {
        LivingEntity first = living(flow.first());
        LivingEntity second = living(flow.second());
        if (first == null || second == null || first == second) return List.of();
        Vec3 from = first.getBoundingBox().getCenter();
        Vec3 to = second.getBoundingBox().getCenter();
        if (!targets.visible(from, to) || !caster.hasLineOfSight(first) || !caster.hasLineOfSight(second)) {
            flow.clear();
            return List.of();
        }
        long now = level().getGameTime();
        caster.getPersistentData().putLong(NEXT_PULSE, now + StormFlow.PULSE);
        List<LivingEntity> ends = List.of(first, second);
        entityData.set(PULSE_TIME, level().getGameTime());
        List<LivingEntity> hit = new ArrayList<>(ends);
        hit.addAll(targets.along(from, to, ends));
        for (int i = 0; i < hit.size(); i++) {
            damage.add(hit.get(i), i < 2 ? StormFlow.endDamage(firing(), overloaded) : 5,
                    i < 2 && flow.initialPulse() && firing() ? 6 : 0);
        }
        if (firing() && overloadAge() >= 8) {
            boolean accent = overloaded && overloadAge() >= 30 && overloadAge() % 40 < StormFlow.PULSE;
            caster.playNotifySound(accent ? DraconicArsenal.FALL.get() : DraconicArsenal.SURGE.get(),
                    SoundSource.PLAYERS, accent ? .67f : overloaded ? .48f : .39f, .92f + caster.getRandom().nextFloat() * .16f);
        }
        if (!overloaded) return hit;
        var arcs = targets.branches(from, to, hit);
        int origins = 0;
        for (int i = 0; i < ARCS.size(); i++) {
            int id = 0;
            if (i < arcs.size()) {
                var arc = arcs.get(i);
                id = arc.target().getId();
                damage.add(arc.target(), 5, firing() ? 4 : 0);
                origins |= arc.origin() << (i * 8);
            }
            entityData.set(ARCS.get(i), id);
        }
        entityData.set(ORIGINS, origins);
        entityData.set(ARC_TIME, now);
        return hit;
    }

    @Override public boolean shouldRenderAtSqrDistance(double distanceSquared) { return distanceSquared < 96 * 96; }
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
