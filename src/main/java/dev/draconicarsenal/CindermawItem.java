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
import net.minecraft.world.entity.LivingEntity;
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
    @Override public int getUseDuration(ItemStack stack) { return 72000; }
    @Override public boolean canContinueUsing(ItemStack oldStack, ItemStack newStack) {
        return oldStack.getItem() == newStack.getItem();
    }
    @Override public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }

    @Override public void inventoryTick(ItemStack stack, Level world, Entity owner, int slot, boolean selected) {
        super.inventoryTick(stack, world, owner, slot, selected);
        if (world instanceof ServerLevel server) CinderChamber.tick(server, stack, selected);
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
        // There is nothing to charge in an empty chamber. Do not delay that first shot.
        boolean openClaw = p instanceof ServerPlayer sp ? CinderVolley.current(sp) != null
                : age(gun, SUN, world.getGameTime()) < CinderFlow.SUN_LIFE;
        if (heat(gun) < CinderFlow.UNIT || openClaw) {
            if (p instanceof ServerPlayer sp) fire(sp, gun, 0);
        } else p.startUsingItem(hand);
        return InteractionResultHolder.consume(gun);
    }

    @Override public void onUseTick(Level world, LivingEntity user, ItemStack gun, int left) {
        if (user instanceof ServerPlayer p) {
            int ticks = getUseDuration(gun) - left;
            if (CinderFlow.clicks(ticks, heat(gun))) {
                int tier = CinderFlow.tier(ticks, heat(gun));
                voice(p, "ignivorus_level" + tier + "_charge", .42f, 1.28f);
                world.playSound(null,p.blockPosition(),SoundEvents.CROSSBOW_LOADING_MIDDLE,
                        SoundSource.PLAYERS,.8f,.7f+.23f*tier);
            }
        }
    }

    @Override public void releaseUsing(ItemStack gun, Level world, LivingEntity user, int left) {
        if (user instanceof ServerPlayer p && p.isAlive() && !p.isSpectator()
                && p.getMainHandItem() == gun && p.getUseItem() == gun && !p.getCooldowns().isOnCooldown(this)) {
            fire(p,gun,CinderFlow.tier(getUseDuration(gun)-left,heat(gun)));
        }
    }

    private void fire(ServerPlayer p, ItemStack gun, int tier) {
        ItemStack shell = ammo(p);
        if (shell.isEmpty() && !p.getAbilities().instabuild) return;
        if (tier > 0 && CinderVolley.current(p) != null) return;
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
        var sun = CinderVolley.current(p);
        if (sun != null) return sun.canClose(gun);
        return !p.isUsingItem() && heat(gun) < CinderFlow.CAPACITY && pending(gun,p) > 0;
    }

    @Override public void useGunSkill(ServerPlayer p, InteractionHand hand, ItemStack gun) {
        if (!canUseGunSkill(p,hand,gun)) return;
        var sun = CinderVolley.current(p);
        if (sun != null) sun.close();
        else swallow(p,gun);
    }
}
