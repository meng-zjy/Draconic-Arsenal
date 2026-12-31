package dev.draconicarsenal;

import juitar.gwrexpansions.item.GunSkillItem;
import lykrast.gunswithoutroses.item.GunItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static dev.draconicarsenal.CinderChamber.*;

public final class CindermawItem extends GunItem implements GunSkillItem {
    private static final Predicate<ItemStack> SHELL = s -> s.is(DraconicArsenal.IGNIVORUS_SHELL.get());

    public CindermawItem() {
        super(new Properties().durability(1550).fireResistant().rarity(Rarity.EPIC), 0, 1, 13, 4, 15);
        projectiles(CinderFlow.pellets(0));
    }

    @Override public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new dev.draconicarsenal.client.CinderHand());
    }

    @Override public Predicate<ItemStack> getAllSupportedProjectiles() { return SHELL; }

    @Override public void appendHoverText(ItemStack stack, Level world, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("cindermaw.draconic_arsenal.use").withStyle(ChatFormatting.GRAY));
    }

    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.NONE; }
    @Override public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }

    @Override public void inventoryTick(ItemStack stack, Level world, Entity owner, int slot, boolean selected) {
        super.inventoryTick(stack, world, owner, slot, selected);
        if (world instanceof ServerLevel server) {
            CinderChamber.tick(server, stack, selected && owner instanceof ServerPlayer sp ? sp : null);
        }
    }

    private static ItemStack ammo(Player p) {
        if (SHELL.test(p.getOffhandItem())) return p.getOffhandItem();
        for (ItemStack s : p.getInventory().items) if (SHELL.test(s)) return s;
        return ItemStack.EMPTY;
    }

    @Override public InteractionResultHolder<ItemStack> use(Level world, Player p, InteractionHand hand) {
        ItemStack gun = p.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || p.isSpectator() || p.getCooldowns().isOnCooldown(this))
            return InteractionResultHolder.fail(gun);
        if (!p.getAbilities().instabuild && ammo(p).isEmpty()) {
            if (!world.isClientSide) p.displayClientMessage(Component.translatable("cindermaw.draconic_arsenal.empty"),true);
            return InteractionResultHolder.fail(gun);
        }
        // Vanilla repeats use() while the mouse is held. Only the gun-skill key may spend heat.
        if (p instanceof ServerPlayer sp && !CinderTrigger.busy(sp)) fire(sp, gun, 0);
        return InteractionResultHolder.consume(gun);
    }

    void fire(ServerPlayer p, ItemStack gun, int tier) {
        ItemStack shell = ammo(p);
        if (shell.isEmpty() && !p.getAbilities().instabuild) return;
        if (tier > 0 && (CinderVolley.current(p) != null || heat(gun) < CinderFlow.cost(tier))) return;
        if (!CinderVolley.launch(p,gun,tier,getInaccuracy(gun,p),getDamageMultiplier(gun,p),getBonusDamage(gun,p))) return;
        if (!p.getAbilities().instabuild) shell.shrink(1);
        if (tier != 0) change(gun,-CinderFlow.cost(tier));
        var tag = gun.getOrCreateTag();
        tag.putLong(SHOT,p.level().getGameTime());
        tag.putInt("CinderTier",tier);
        p.getCooldowns().addCooldown(this, Math.max(4, getFireDelay(gun,p) - (tier == 1 ? 5 : 0)));
        p.level().playSound(null,p.blockPosition(),SoundEvents.FIREWORK_ROCKET_BLAST,SoundSource.PLAYERS,.65f,.7f);
        voice(p, tier == 0 ? "ignivorus_fire_breath_end" : "ignivorus_level"+tier+"_shoots",
                tier == 0 ? .4f : .8f, tier == 0 ? 1.35f : 1.12f);
        p.awardStat(net.minecraft.stats.Stats.ITEM_USED.get(this));
        gun.hurtAndBreak(1,p,pl -> pl.broadcastBreakEvent(InteractionHand.MAIN_HAND));
    }

    static void voice(Entity e, String path, float volume, float pitch) {
        var s = ForgeRegistries.SOUND_EVENTS.getValue(ResourceLocation.fromNamespaceAndPath("saintsdragons",path));
        if (s != null) e.level().playSound(null,e.getX(),e.getY(),e.getZ(),s,SoundSource.PLAYERS,volume,pitch);
    }

    @Override public boolean canUseGunSkill(ServerPlayer p, InteractionHand hand, ItemStack gun) {
        if (hand != InteractionHand.MAIN_HAND || p.getMainHandItem() != gun || !p.isAlive() || p.isSpectator()) return false;
        // GWRE 1.2.9 checks this on release as well, including when a shot is queued.
        if (CinderTrigger.busy(p)) return true;
        var sun = CinderVolley.current(p);
        if (sun != null) return sun.canClose(gun);
        return !p.isUsingItem() && heat(gun) + pending(gun,p) >= CinderFlow.UNIT;
    }

    @Override public void useGunSkill(ServerPlayer p, InteractionHand hand, ItemStack gun) {
        if (!canUseGunSkill(p,hand,gun) || CinderTrigger.busy(p)) return;
        var sun = CinderVolley.current(p);
        if (sun != null) {
            sun.close();
            return;
        }
        // A quick follow-up can arrive before the automatic overflow return.
        int before = heat(gun);
        refill(p,gun);
        if (heat(gun) > before) {
            gun.getOrCreateTag().putLong(OPEN, p.level().getGameTime());
            voice(p, "ignivorus_fire_breath_start", .65f, 1.25f);
        }
        if (heat(gun) >= CinderFlow.UNIT && (p.getAbilities().instabuild || !ammo(p).isEmpty()))
            CinderTrigger.press(p,gun);
    }

    @Override public void releaseGunSkill(ServerPlayer p, InteractionHand hand, ItemStack gun) {
        if (hand == InteractionHand.MAIN_HAND) CinderTrigger.release(p,gun);
    }
}
