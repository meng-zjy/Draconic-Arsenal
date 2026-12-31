package dev.draconicarsenal;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.WeakHashMap;

import static dev.draconicarsenal.CinderChamber.CHARGE;
import static dev.draconicarsenal.CinderChamber.heat;

/** R owns one press per player. The timestamp on the gun only drives the client pose and sight. */
@Mod.EventBusSubscriber(modid = DraconicArsenal.MOD_ID)
public final class CinderTrigger {
    private static final Map<ServerPlayer, CinderTrigger> ACTIVE = new WeakHashMap<>();
    private final ItemStack gun;
    private final int slot;
    private final long start;
    private int queued;
    private int announced;

    private CinderTrigger(ServerPlayer p, ItemStack gun) {
        this.gun = gun;
        slot = p.getInventory().selected;
        start = p.level().getGameTime();
    }

    static boolean busy(ServerPlayer p) { return ACTIVE.containsKey(p); }

    static void press(ServerPlayer p, ItemStack gun) {
        var trigger = new CinderTrigger(p, gun);
        ACTIVE.put(p, trigger);
        gun.getOrCreateTag().putLong(CHARGE, trigger.start);
        trigger.announce(p);
    }

    private void announce(ServerPlayer p) {
        int tier = CinderFlow.tier(held(p), heat(gun));
        if (tier <= announced) return;
        announced = tier;
        CindermawItem.voice(p, "ignivorus_level" + tier + "_charge", .42f, 1.28f);
        p.level().playSound(null,p.blockPosition(),SoundEvents.CROSSBOW_LOADING_MIDDLE,
                SoundSource.PLAYERS,.8f,.7f+.23f*tier);
    }

    private int held(ServerPlayer p) { return (int)(p.level().getGameTime() - start); }

    private boolean valid(ServerPlayer p) {
        return p.isAlive() && !p.isRemoved() && !p.isSpectator() && !p.isUsingItem()
                && p.containerMenu == p.inventoryMenu && slot == p.getInventory().selected
                && !gun.isEmpty() && p.getMainHandItem() == gun && held(p) >= 0 && held(p) < 72000;
    }

    private static void cancel(ServerPlayer p) {
        var trigger = ACTIVE.remove(p);
        if (trigger != null) trigger.gun.removeTagKey(CHARGE);
    }

    static void release(ServerPlayer p, ItemStack gun) {
        var trigger = ACTIVE.get(p);
        if (trigger == null || trigger.queued != 0) return;
        if (trigger.gun != gun || !trigger.valid(p)) {
            cancel(p);
            return;
        }
        // Freeze the selected tier on release. Waiting for a prior shot must never upgrade the skill.
        trigger.queued = CinderFlow.tier(trigger.held(p), heat(gun));
        gun.removeTagKey(CHARGE);
        if (trigger.queued == 0) cancel(p);
        else trigger.tryFire(p);
    }

    private void tryFire(ServerPlayer p) {
        var item = DraconicArsenal.CINDERMAW.get();
        if (p.getCooldowns().isOnCooldown(item)) return;
        cancel(p);
        item.fire(p,gun,queued);
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        var trigger = ACTIVE.get(p);
        if (trigger == null) return;
        if (!trigger.valid(p)) {
            cancel(p);
        } else if (trigger.queued != 0) {
            trigger.tryFire(p);
        } else {
            trigger.announce(p);
        }
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) cancel(p);
    }

    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) cancel(p);
    }
}
