package dev.draconicarsenal.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.draconicarsenal.DraconicArsenal;
import dev.draconicarsenal.StormBreath;
import dev.draconicarsenal.StormcallItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Item model, two-handed pose and recoil. Does not change aim or movement speed. */
@Mod.EventBusSubscriber(modid = DraconicArsenal.MOD_ID, value = Dist.CLIENT)
public final class StormHand implements IClientItemExtensions {
    @Mod.EventBusSubscriber(modid = DraconicArsenal.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Models {
        @SubscribeEvent
        public static void setup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> ItemProperties.register(DraconicArsenal.STORMCALL.get(),
                    ResourceLocation.fromNamespaceAndPath(DraconicArsenal.MOD_ID, "overload"),
                    (stack, level, entity, seed) -> {
                        if (entity == null || !entity.isUsingItem() || entity.getUseItem() != stack) return 0;
                        long left = StormcallItem.hudCooldown(stack, entity.level().getGameTime());
                        return StormBreath.activeTicks(left) > 0 ? 1 : 0;
                    }));
        }
    }

    @Override
    public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
        return entity.getUseItem() == stack && hand == InteractionHand.MAIN_HAND
                ? HumanoidModel.ArmPose.CROSSBOW_HOLD : null;
    }

    @Override
    public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack,
                                           float partial, float equip, float swing) {
        if (!player.isUsingItem() || !player.getUseItem().is(stack.getItem()) || arm != player.getMainArm()) return false;
        StormBreath breath = StormMarks.localBreath(Minecraft.getInstance());
        float ticks = player.getTicksUsingItem() + partial;
        float kick = breath == null ? 0 : recoil(breath, partial);
        float lift = Mth.clamp(ticks / 3, 0, 1);
        float entry = impulse(ticks, 6);
        int sign = arm == HumanoidArm.RIGHT ? 1 : -1;
        pose.translate(sign * (-.069 * lift + .022 * kick), .047 * lift + .016 * kick, .03 * lift + .044 * kick);
        pose.mulPose(Axis.XP.rotationDegrees(2.1f * kick + 2.8f * entry));
        pose.mulPose(Axis.ZP.rotationDegrees(sign * (-3.1f * kick - 3.5f * entry)));
        return false;
    }

    private static float impulse(float age, float duration) {
        if (age < 0 || age >= duration) return 0;
        float t = age / duration;
        return Math.min(1, t * 6) * (1 - t) * (1 - t) * 1.44f;
    }

    static float recoil(StormBreath breath, float partial) {
        float t = breath.sprayAge() + partial;
        if (breath.dischargedHere() && breath.overloadAge() < 8) {
            float age = breath.overloadAge() + partial;
            // Brief draw-in, hard stop, then a small undershoot on the way back to idle.
            return 4.75f * impulse(age - .63f, 6.4f)
                    - .61f * impulse(age + .14f, 1.15f) - .82f * impulse(age - 4.6f, 3.4f);
        }
        // Brace once on ignition. Sustained pressure has no connection to the ammo or damage clock.
        float drift = .062f * Mth.sin(t * .63f) + .034f * Mth.sin(t * 1.73f) + .025f * Mth.sin(t * 2.71f);
        return (breath.overloadLeft() > 0 ? .69f + 1.5f * drift : .32f + drift)
                + 1.12f * impulse(t, 6) + snap(breath.collapseAge() + partial);
    }

    private static float snap(float age) {
        return -.66f * impulse(age, 2.15f) + 2.43f * impulse(age - 1.8f, 5.1f)
                - .40f * impulse(age - 5, 3);
    }

    // Normal view only. Respect the vanilla FOV effects slider and avoid continuous screen shake.
    @SubscribeEvent
    public static void roar(ViewportEvent.ComputeFov event) {
        Minecraft mc = Minecraft.getInstance();
        if (!event.usedConfiguredFov() || mc.player == null || event.getCamera().getEntity() != mc.player
                || event.getCamera().isDetached() || !(mc.player.getUseItem().getItem() instanceof StormcallItem)) return;
        StormBreath breath = StormMarks.localBreath(mc);
        if (breath == null || !breath.dischargedHere() || breath.overloadAge() >= 8) return;
        float age = breath.overloadAge() + (float) event.getPartialTick();
        float punch = impulse(age - .62f, 7.38f) - .21f * impulse(age + .1f, 1.35f);
        event.setFOV(event.getFOV() + 9 * punch * mc.options.fovEffectScale().get());
    }
}
