package dev.draconicarsenal;

import juitar.gwrexpansions.item.GunSkillItem;
import lykrast.gunswithoutroses.item.GunItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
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

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** The stack owns paid time. Targets and skill timing belong to the server-side channel. */
public final class StormcallItem extends GunItem implements GunSkillItem {
    private static final String ENERGY = "RaevyxTicks";
    private static final String HUD_READY_AT = "StormHudReadyAt";
    private static final String HUD_RESERVE = "StormHudReserve";
    private static final Predicate<ItemStack> AMMO = stack -> stack.is(DraconicArsenal.RAEVYX_CELL.get());

    public StormcallItem() {
        super(new Properties().durability(1250).rarity(Rarity.EPIC), 0, 1.0, 4, 0, 14);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new dev.draconicarsenal.client.StormHand());
    }

    @Override public Predicate<ItemStack> getAllSupportedProjectiles() { return AMMO; }
    @Override public int getUseDuration(ItemStack stack) { return 72000; }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.NONE; }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }

    @Override
    public boolean canContinueUsing(ItemStack oldStack, ItemStack newStack) {
        return oldStack.is(this) && newStack.is(this);
    }

    public static int energy(ItemStack stack) {
        if (!stack.hasTag()) return 0;
        return Math.max(0, Math.min(StormFlow.CELL, stack.getTag().getInt(ENERGY)));
    }

    public static long hudCooldown(ItemStack stack, long gameTime) {
        if (!stack.hasTag()) return 0;
        return Math.max(0, stack.getTag().getLong(HUD_READY_AT) - gameTime);
    }

    public static int hudReserve(ItemStack stack) {
        return stack.hasTag() ? stack.getTag().getInt(HUD_RESERVE) : 0;
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (!(entity instanceof ServerPlayer player)) return;
        // Mirror the player's deadline on the selected stack only
        // when it changes, so a fresh client also sees the timer. Never authorize a skill from item NBT.
        long readyAt = selected ? StormBreath.readyAt(player) : 0;
        // While the player is resting, only recovery needs an extra reserve indicator.
        int reserve = readyAt > level.getGameTime() && player.getUseItem() != stack ? StormBreath.chargeOf(player) : 0;
        if (hudReserve(stack) != reserve) {
            if (reserve > 0) stack.getOrCreateTag().putInt(HUD_RESERVE, reserve);
            else stack.removeTagKey(HUD_RESERVE);
        }
        if (readyAt <= level.getGameTime()) {
            if (stack.hasTag() && stack.getTag().contains(HUD_READY_AT)) stack.removeTagKey(HUD_READY_AT);
        } else if (!stack.hasTag() || stack.getTag().getLong(HUD_READY_AT) != readyAt) {
            stack.getOrCreateTag().putLong(HUD_READY_AT, readyAt);
        }
    }

    private static ItemStack findCell(Player player) {
        if (AMMO.test(player.getOffhandItem())) return player.getOffhandItem();
        for (ItemStack item : player.getInventory().items) {
            if (AMMO.test(item)) return item;
        }
        return ItemStack.EMPTY;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) return InteractionResultHolder.fail(stack);
        if (!player.getAbilities().instabuild && energy(stack) == 0 && findCell(player).isEmpty()) {
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("stormcall.draconic_arsenal.empty"), true);
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        if (!(user instanceof ServerPlayer player)) return;
        if (!player.isAlive() || player.isSpectator() || player.getMainHandItem() != stack) {
            player.stopUsingItem();
            return;
        }
        if (!player.getAbilities().instabuild && !payTick(player, stack)) {
            player.stopUsingItem();
            player.displayClientMessage(Component.translatable("stormcall.draconic_arsenal.empty"), true);
            return;
        }
        StormBreath.channel(player, stack);
    }

    private boolean payTick(ServerPlayer player, ItemStack stack) {
        int ticks = energy(stack);
        if (ticks == 0) {
            ItemStack cell = findCell(player);
            if (cell.isEmpty()) return false;
            cell.shrink(1);
            ticks = StormFlow.CELL;
        }
        stack.getOrCreateTag().putInt(ENERGY, ticks - 1);
        if (ticks == 1) stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(InteractionHand.MAIN_HAND));
        return true;
    }

    @Override
    public void onStopUsing(ItemStack stack, LivingEntity entity, int remaining) {
        if (entity instanceof ServerPlayer player) StormBreath.release(player);
    }

    @Override
    public boolean canUseGunSkill(ServerPlayer player, InteractionHand hand, ItemStack stack) {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || !player.isAlive()
                || player.getMainHandItem() != stack || player.getUseItem() != stack) return false;
        StormBreath breath = StormBreath.current(player);
        return breath != null && breath.canOverload();
    }

    @Override
    public void useGunSkill(ServerPlayer player, InteractionHand hand, ItemStack stack) {
        if (canUseGunSkill(player, hand, stack)) StormBreath.current(player).overload();
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        for (String key : List.of("marks", "sweep", "rise", "skill", "burst", "branch", "meter")) {
            lines.add(Component.translatable("stormcall.draconic_arsenal." + key).withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.translatable("stormcall.draconic_arsenal.energy", energy(stack), StormFlow.CELL)
                .withStyle(ChatFormatting.RED));
    }
}
