package dev.draconicarsenal;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.tags.TagKey;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Combine simultaneous hits and accumulate four ticks of contact without changing vanilla immunity timers. */
@Mod.EventBusSubscriber(modid = DraconicArsenal.MOD_ID)
public final class StormDamage {
    private static final ResourceKey<DamageType> TYPE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(DraconicArsenal.MOD_ID, "storm_breath"));
    private static final ThreadLocal<LivingEntity> CONTACT = new ThreadLocal<>();
    private final Map<LivingEntity, Float> pending = new LinkedHashMap<>();
    private static final String NEXT_SLOW = "draconic_arsenal:next_slow";
    private static final TagKey<EntityType<?>> IMMUNE = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(DraconicArsenal.MOD_ID, "storm_slow_immune"));
    private final Map<LivingEntity, Integer> slowTicks = new LinkedHashMap<>();
    private final DamageSource source;
    private final StormTargets targets;
    private final ServerPlayer player;
    private long window = -1;
    private int remaining;

    StormDamage(ServerPlayer player, StormBreath breath, StormTargets targets) {
        this.player = player;
        source = new DamageSource(player.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(TYPE), breath, player);
        this.targets = targets;
    }

    void add(LivingEntity target, float amount) {
        if (target != null && amount > 0) pending.merge(target, amount, Float::sum);
    }

    void add(LivingEntity target, float amount, int slow) {
        add(target, amount);
        if (target != null && amount > 0 && slow > 0) slowTicks.merge(target, slow, Math::max);
    }

    // Respect effect immunity, longer debuffs and a single cooldown shared by every shooter.
    private void slow(LivingEntity victim, int duration) {
        if (!(victim instanceof Mob mob) || !mob.isAlive() || mob.getType().is(Tags.EntityTypes.BOSSES)
                || mob.getType().is(IMMUNE)) return;
        long now = player.level().getGameTime();
        if (now < mob.getPersistentData().getLong(NEXT_SLOW)) return;
        int amplifier = duration >= 10 ? 6 : 5;
        var old = mob.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        if (old != null && (old.getAmplifier() > amplifier || old.getAmplifier() == amplifier
                && (old.isInfiniteDuration() || old.getDuration() >= duration))) return;
        if (mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, duration, amplifier, false, false), player)) {
            mob.getPersistentData().putLong(NEXT_SLOW, now + StormFlow.SLOW_LOCK);
        }
    }

    boolean flush(List<LivingEntity> priority, boolean overloaded) {
        if (window != player.level().getGameTime()) {
            window = player.level().getGameTime();
            remaining = overloaded ? 8 : 5;
        }
        // Reserve slots for both ends and their pulse. A separate grazed target waits for the next tick.
        boolean confirmed = false;
        for (LivingEntity target : priority) confirmed |= apply(target);
        for (LivingEntity target : List.copyOf(pending.keySet())) {
            if (remaining == 0) break;
            confirmed |= apply(target);
        }
        return confirmed;
    }

    boolean hasPending() { return !pending.isEmpty(); }

    private boolean apply(LivingEntity target) {
        if (remaining == 0) return false;
        Float amount = pending.remove(target);
        Integer slow = slowTicks.remove(target);
        if (amount == null || !targets.valid(target)) return false;
        remaining--;
        CONTACT.set(target);
        try {
            // A cancelled hit, a shield or an invulnerable target must not ping the shooter.
            float before = target.getHealth() + target.getAbsorptionAmount();
            target.hurt(source, amount);
            boolean hit = target.getHealth() + target.getAbsorptionAmount() < before;
            if (hit && slow != null) slow(target, slow);
            return hit;
        } finally {
            CONTACT.remove();
        }
    }

    // Repeated vanilla hit impulses would push a stationary group apart during a single sweep.
    @SubscribeEvent
    public static void keepFormation(LivingKnockBackEvent event) {
        if (event.getEntity() == CONTACT.get()) event.setCanceled(true);
    }
}
