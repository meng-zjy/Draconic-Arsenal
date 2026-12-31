package dev.draconicarsenal;

import dev.draconicarsenal.CinderChamber.Intake;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;
import net.minecraftforge.entity.PartEntity;
import net.minecraftforge.network.NetworkHooks;
import org.joml.Vector3f;

import java.util.*;

import static dev.draconicarsenal.CinderFlow.*;

/** One network entity for an entire volley. The server sweeps each travel segment before damage. */
public final class CinderVolley extends Entity implements IEntityAdditionalSpawnData {
    private static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(DraconicArsenal.MOD_ID,"cindermaw"));
    private static final String ACTIVE = "draconic_arsenal:cinder_active";
    private static final int RECALL = -1, REFUND = -2, HARVEST = -3;
    private static final double RANGE = 48;
    private static final EntityDataAccessor<Integer> MASK = SynchedEntityData.defineId(CinderVolley.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Vector3f> IMPACT = SynchedEntityData.defineId(CinderVolley.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Long> START = SynchedEntityData.defineId(CinderVolley.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> END = SynchedEntityData.defineId(CinderVolley.class, EntityDataSerializers.LONG);
    private static final List<EntityDataAccessor<Integer>> FAN = java.util.stream.IntStream.range(0,FAN_LIMIT)
            .mapToObj(i -> SynchedEntityData.defineId(CinderVolley.class, EntityDataSerializers.INT)).toList();

    private ServerPlayer shooter;
    private ItemStack gun;
    private int ownerId, tier;
    private long fired;
    private Vec3[] velocities = {};
    private float power;
    private boolean hot;
    private int earned;
    // A pellet arriving a tick later must not count fire lit by this same volley.
    private final Set<Integer> ignited = new HashSet<>();

    public CinderVolley(EntityType<? extends CinderVolley> type, Level level) {
        super(type,level);
        noPhysics = true;
        noCulling = true;
    }

    private CinderVolley(ServerPlayer player, Vec3 start, int tier) {
        this(DraconicArsenal.CINDER_VOLLEY.get(), player.level());
        this.shooter = player;
        ownerId = player.getId();
        this.tier = tier;
        fired = level().getGameTime();
        setPos(start);
    }

    @Override protected void defineSynchedData() {
        entityData.define(MASK,0);
        entityData.define(IMPACT,new Vector3f());
        entityData.define(START,-1L);
        entityData.define(END,-1L);
        for (var target : FAN) entityData.define(target, -1);
    }

    static boolean launch(ServerPlayer p, ItemStack gun, int tier, double spread, double mult, double bonus) {
        CinderVolley shot = new CinderVolley(p,p.getEyePosition().add(0,-.1,0),tier);
        shot.gun = gun;
        shot.power = (float) (Math.max(0,direct(tier)+bonus)*mult);
        shot.hot = tier == 0 && CinderChamber.nearFire(p);
        shot.velocities = new Vec3[pellets(tier)];
        Vec3 aim = p.getLookAngle().normalize();
        double deviation = .0172275 * spread;
        for (int i=0; i<shot.velocities.length; i++) {
            Vec3 dir = tier >= 2 ? aim : aim.add(p.getRandom().triangle(0,deviation),
                    p.getRandom().triangle(0,deviation),p.getRandom().triangle(0,deviation));
            shot.velocities[i] = dir.scale(speed(tier));
        }
        if (!p.level().addFreshEntity(shot)) return false;
        if (tier == 3) p.getPersistentData().putInt(ACTIVE,shot.getId());
        return true;
    }

    static void pull(ServerPlayer player, Vec3 from, Intake intake) {
        int type = switch (intake) {
            case NORMAL -> RECALL;
            case REFUND -> REFUND;
            case HARVEST -> HARVEST;
        };
        player.level().addFreshEntity(new CinderVolley(player,from,type));
    }

    static CinderVolley current(ServerPlayer p) {
        Entity entity = p.level().getEntity(p.getPersistentData().getInt(ACTIVE));
        return entity instanceof CinderVolley v && v.shooter == p && v.tier == 3 && !v.isRemoved()
                && !v.collapsed() ? v : null;
    }

    boolean canClose(ItemStack stack) { return stack == gun && impacted() && !collapsed(); }
    public int ownerId() { return ownerId; }
    public int tier() { return tier; }
    public boolean recall() { return tier < 0; }
    public boolean harvesting() { return tier == HARVEST; }
    public boolean refund() { return tier == REFUND; }
    public int rays() { return velocities.length; }
    public Vec3 velocity(int i) { return velocities[i]; }
    public boolean flying(int i) { return (entityData.get(MASK) & (1 << i)) == 0; }
    public boolean impacted() { return entityData.get(START) >= 0; }
    public boolean collapsed() { return entityData.get(END) >= 0; }
    public Vec3 contact() { return new Vec3(entityData.get(IMPACT)); }
    public int flightAge() { return (int)(level().getGameTime()-fired); }
    public int impactAge() { return (int)(level().getGameTime()-entityData.get(START)); }
    public int closedAge() { return (int)(level().getGameTime()-entityData.get(END)); }
    public LivingEntity fragmentTarget(int index) {
        int id = entityData.get(FAN.get(index));
        return id >= 0 && level().getEntity(id) instanceof LivingEntity target ? target : null;
    }

    private boolean allStopped() { return entityData.get(MASK) == (1 << rays()) - 1; }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) return;
        if (shooter == null || !shooter.isAlive() || shooter.isRemoved() || shooter.level() != level()
                || shooter.isSpectator() || tickCount > 24 + SUN_LIFE + SUN_BURST) { discard(); return; }
        if (recall()) {
            if (harvesting() && flightAge() == 7)
                shooter.playNotifySound(SoundEvents.IRON_GOLEM_REPAIR,SoundSource.PLAYERS,.42f,1.65f);
            if (flightAge() >= (harvesting()?11:8)) discard();
            return;
        }
        if (collapsed()) {
            if (closedAge() >= SUN_BURST) discard();
        } else if (impacted()) {
            if (tier == 3) {
                if (impactAge() == SUN_GROWTH)
                    shooter.playNotifySound(SoundEvents.RESPAWN_ANCHOR_CHARGE,SoundSource.PLAYERS,.6f,1.22f);
                if (impactAge() >= SUN_LIFE) close();
            } else if (tier == 2) {
                if (impactAge() == FAN_HIT) hitRearTargets();
                if (impactAge() >= FAN_HIT + 3) discard();
            } else {
                // A first impact starts the flash, but every remaining pellet must finish its own sweep.
                if (!allStopped()) advance();
                if (allStopped() && impactAge() >= 6) discard();
            }
        } else advance();
    }

    private boolean valid(LivingEntity e) {
        if (e == shooter || !e.isAlive() || e.isRemoved() || e.isSpectator() || e.isInvulnerable()
                || e.isAlliedTo(shooter) || shooter.isAlliedTo(e)) return false;
        if (e instanceof Player p && (!shooter.canHarmPlayer(p) || p.getAbilities().invulnerable)) return false;
        return !(e instanceof TamableAnimal pet && pet.isOwnedBy(shooter));
    }

    private HitResult block(Vec3 a, Vec3 b) {
        return level().clip(new ClipContext(a,b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,shooter));
    }

    private record Contact(LivingEntity target, Vec3 point) {}

    private Contact sweep(Vec3 start, Vec3 end) {
        var wall = block(start,end);
        Vec3 limit = wall.getLocation();
        Contact result = wall.getType()==HitResult.Type.MISS ? null : new Contact(null,limit);
        double nearest = start.distanceToSqr(limit) + 1e-8;
        List<Entity> candidates = new ArrayList<>();
        level().getEntities(EntityTypeTest.forClass(Entity.class), new AABB(start,limit).inflate(.35),
                e -> (e instanceof LivingEntity || e instanceof PartEntity<?>) && e.isPickable(),candidates,48);
        for (Entity entity : candidates) {
            Entity root = entity instanceof PartEntity<?> part ? part.getParent() : entity;
            if (!(root instanceof LivingEntity mob) || !valid(mob)) continue;
            AABB box = entity.getBoundingBox().inflate(.3);
            Vec3 point = box.contains(start) ? start : box.clip(start,limit).orElse(null);
            if (point == null || point.distanceToSqr(start) >= nearest) continue;
            if (block(point,entity.getBoundingBox().getCenter()).getType()!=HitResult.Type.MISS) continue;
            nearest = point.distanceToSqr(start);
            result = new Contact(mob,point);
        }
        return result;
    }

    private void advance() {
        int mask = entityData.get(MASK);
        Map<LivingEntity,Integer> hits = new LinkedHashMap<>();
        Vec3 impact = null;
        for (int i=0; i<rays(); i++) {
            if (!flying(i)) continue;
            Vec3 v = velocity(i);
            Vec3 start = position().add(v.scale(tickCount-1));
            Vec3 end = position().add(v.scale(tickCount));
            boolean last = end.distanceToSqr(position()) >= RANGE * RANGE;
            if (last) end = position().add(v.normalize().scale(RANGE));
            Contact collision = sweep(start,end);
            if (collision == null && !last) continue;
            mask |= 1 << i;
            if (collision != null) {
                impact = collision.point();
                if (collision.target() != null) hits.merge(collision.target(),1,Integer::sum);
                sparks(impact,2);
            }
            if (tier == 3) {
                Vec3 center = impact == null ? end : impact;
                // Anchor to the floor when present, never migrate with the target.
                var floor = block(center,center.add(0,-3,0));
                if (floor.getType()!=HitResult.Type.MISS) center = floor.getLocation().add(0,.08,0);
                mark(center);
                if (!gun.isEmpty()) gun.getOrCreateTag().putLong(CinderChamber.SUN,level().getGameTime());
            }
        }
        entityData.set(MASK,mask);
        for (var entry : hits.entrySet()) {
            LivingEntity e = entry.getKey();
            boolean burning = e.isOnFire() && !ignited.contains(e.getId());
            Vec3 center = e.getBoundingBox().getCenter();
            if (!hurtTarget(e,power*entry.getValue()/rays())) continue;
            int desired = reward(tier,true,burning,!e.isAlive(),hot);
            if (tier == 0) ignited.add(e.getId());
            if (desired > earned && !gun.isEmpty() && shooter.getInventory().items.contains(gun)) {
                var sun = current(shooter);
                boolean harvest = tier == 0 && sun != null && sun.canClose(gun);
                Intake intake = harvest ? Intake.HARVEST : tier == 2 ? Intake.REFUND : Intake.NORMAL;
                CinderChamber.collect(shooter,gun,desired-earned,center,intake);
                earned = desired;
            }
            if (tier == 1 && !impacted()) {
                mark(center);
                level().playSound(null,e.blockPosition(),SoundEvents.TRIDENT_HIT,SoundSource.PLAYERS,.82f,1.42f);
            } else if (tier == 2) {
                mark(center);
                CindermawItem.voice(e,"ignivorus_bite",.9f,1.05f);
                scatter(e,center);
            }
        }
        if (allStopped() && !impacted()) discard();
    }

    private void mark(Vec3 center) {
        entityData.set(IMPACT,center.subtract(position()).toVector3f());
        entityData.set(START,level().getGameTime());
        sparks(center,10);
    }

    private void sparks(Vec3 p, int count) {
        ((ServerLevel)level()).sendParticles(ParticleTypes.FLAME,p.x,p.y,p.z,count,.12,.12,.12,.045);
    }

    private boolean hurtTarget(LivingEntity target, float damage) {
        if (damage <= 0 || !valid(target)) return false;
        var source = new DamageSource(level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(DAMAGE),this,shooter);
        float before = target.getHealth()+target.getAbsorptionAmount();
        target.hurt(source,damage);
        if (target.getHealth()+target.getAbsorptionAmount() >= before) return false;
        if (!target.fireImmune()) target.setSecondsOnFire(3);
        return true;
    }

    private List<LivingEntity> nearby(Vec3 center, double reach) {
        var list = new ArrayList<LivingEntity>();
        level().getEntities(EntityTypeTest.forClass(LivingEntity.class),
                new AABB(center,center).inflate(reach),this::valid,list,48);
        list.sort(Comparator.comparingDouble(e -> e.distanceToSqr(center)));
        return list;
    }

    private void scatter(LivingEntity primary, Vec3 from) {
        Vec3 forward = velocity(0).normalize();
        int index = 0;
        for (LivingEntity e : nearby(from,5)) {
            if (e == primary) continue;
            Vec3 to = e.getBoundingBox().getCenter();
            Vec3 ray = to.subtract(from);
            if (ray.lengthSqr()>25 || ray.normalize().dot(forward)<.78
                    || block(from,to).getType()!=HitResult.Type.MISS) continue;
            entityData.set(FAN.get(index++),e.getId());
            if (index == FAN_LIMIT) break;
        }
    }

    private void hitRearTargets() {
        Vec3 from = position().add(contact());
        for (int i = 0; i < FAN_LIMIT; i++) {
            LivingEntity target = fragmentTarget(i);
            if (target == null) continue;
            Vec3 to = target.getBoundingBox().getCenter();
            // Keep the original target through ordinary movement. Never acquire a new one through a wall.
            if (to.distanceToSqr(from) > 49 || block(from,to).getType()!=HitResult.Type.MISS
                    || !hurtTarget(target,power*.24f)) {
                entityData.set(FAN.get(i),-1);
                continue;
            }
            sparks(to,7);
            level().playSound(null,target.blockPosition(),SoundEvents.BLAZE_HURT,SoundSource.PLAYERS,.35f,1.55f);
        }
    }

    void close() {
        if (!impacted() || tier != 3 || collapsed()) return;
        long now = level().getGameTime();
        entityData.set(END,now);
        if (!gun.isEmpty()) {
            gun.removeTagKey(CinderChamber.SUN);
            gun.getOrCreateTag().putLong(CinderChamber.CLOSE,now);
            gun.getOrCreateTag().putInt(CinderChamber.HELD,impactAge());
        }
        Vec3 base = position().add(contact()), origin = base.add(0,.6,0);
        double range = radius(impactAge());
        float damage = power * collapseDamage(impactAge()) / direct(3);
        int left = SUN_LIMIT;
        for (LivingEntity e : nearby(origin,range+2)) {
            AABB box = e.getBoundingBox();
            double dx = Math.max(0,Math.max(box.minX-origin.x,origin.x-box.maxX));
            double dz = Math.max(0,Math.max(box.minZ-origin.z,origin.z-box.maxZ));
            if (dx*dx+dz*dz > range*range || box.maxY < base.y-1 || box.minY > base.y+3) continue;
            Vec3 to = box.getCenter();
            if (block(origin,to).getType()!=HitResult.Type.MISS) continue;
            if (hurtTarget(e,damage)) {
                sparks(to,6);
                if (--left==0) break;
            }
        }
        sparks(origin,22);
        level().playSound(null,base.x,base.y,base.z,SoundEvents.GENERIC_EXPLODE,SoundSource.PLAYERS,.7f,.8f);
        CindermawItem.voice(shooter,"ignivorus_impact",.95f,1);
    }

    @Override public void writeSpawnData(FriendlyByteBuf buf) {
        buf.writeInt(ownerId).writeInt(tier).writeLong(fired);
        for (Vec3 v : velocities) buf.writeVector3f(v.toVector3f());
    }
    @Override public void readSpawnData(FriendlyByteBuf buf) {
        ownerId = buf.readInt();
        tier = buf.readInt();
        fired = buf.readLong();
        velocities = new Vec3[recall()?0:pellets(tier)];
        for (int i=0; i<velocities.length; i++) velocities[i] = new Vec3(buf.readVector3f());
    }
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
    // The 0.1-block network anchor is much smaller than its 48-block flight or 56-block recall.
    @Override public boolean shouldRenderAtSqrDistance(double distanceSquared) { return distanceSquared < 96 * 96; }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
