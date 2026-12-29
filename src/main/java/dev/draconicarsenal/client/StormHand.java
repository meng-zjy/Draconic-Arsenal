package dev.draconicarsenal.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.draconicarsenal.DraconicArsenal;
import dev.draconicarsenal.StormBreath;
import dev.draconicarsenal.StormIgnition;
import dev.draconicarsenal.StormcallItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ForgeRenderTypes;
import net.minecraftforge.client.event.RegisterNamedRenderTypesEvent;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

/** Item model, two-handed pose and recoil. Does not change aim or movement speed. */
@Mod.EventBusSubscriber(modid = DraconicArsenal.MOD_ID, value = Dist.CLIENT)
public final class StormHand implements IClientItemExtensions {
    static final double HAND_PROJECTION = 1 / Math.tan(Math.toRadians(70.0 / 2));

    @Mod.EventBusSubscriber(modid = DraconicArsenal.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Models {
        @SubscribeEvent
        public static void renderTypes(RegisterNamedRenderTypesEvent event) {
            // Only the conductive inlay ignores side lighting. The shell retains normal shading.
            event.register("storm_inlay", RenderType.cutout(), ForgeRenderTypes.ITEM_UNSORTED_UNLIT_TRANSLUCENT.get());
        }

        @SubscribeEvent
        public static void setup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> {
                var gun = DraconicArsenal.STORMCALL.get();
                ItemProperties.register(gun, ResourceLocation.fromNamespaceAndPath(DraconicArsenal.MOD_ID, "overload"),
                        (stack, level, entity, seed) -> using(stack, entity) && remaining(stack, entity) > 0 ? 1 : 0);
                ItemProperties.register(gun, ResourceLocation.fromNamespaceAndPath(DraconicArsenal.MOD_ID, "flow"),
                        (stack, level, entity, seed) -> {
                            if (!using(stack, entity)) return 0;
                            var mc = Minecraft.getInstance();
                            StormBreath breath = entity == mc.player ? StormMarks.localBreath(mc) : null;
                            int left = remaining(stack, entity);
                            long ticks = breath == null ? entity.getTicksUsingItem() : breath.visibleSprayAge();
                            if (breath != null && breath.dischargedHere() && left > 0) ticks = breath.visibleOverloadAge();
                            int frame = pulseFrame(ticks, left);
                            // The outlet flashes, the chamber refills, then the charge runs up the barrel.
                            return frame < 2 ? .75f : frame < 4 ? .25f : .5f;
                        });
            });
        }

        private static boolean using(ItemStack stack, LivingEntity entity) {
            return entity != null && entity.isUsingItem() && entity.getUseItem() == stack;
        }

        private static int remaining(ItemStack stack, LivingEntity entity) {
            return StormBreath.activeTicks(StormcallItem.hudCooldown(stack, entity.level().getGameTime()));
        }
    }

    // One clock for the item and the first flight segment. Overload starts on a fresh crest.
    static int pulseFrame(long ticks, int overloadLeft) {
        int period = overloadLeft > 0 ? StormIgnition.OVERLOADED : StormIgnition.NORMAL;
        return (int) (ticks % period) * 6 / period;
    }

    @Override
    public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
        return entity.getUseItem() == stack && hand == InteractionHand.MAIN_HAND
                ? HumanoidModel.ArmPose.CROSSBOW_HOLD : null;
    }

    @Override
    public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack,
                                           float partial, float equip, float swing) {
        if (arm != player.getMainArm()) return false;
        StormBreath breath = StormMarks.localBreath(Minecraft.getInstance());
        brace(pose, player, breath, partial);
        return false;
    }

    private static void brace(PoseStack pose, LocalPlayer player, StormBreath breath, float partial) {
        boolean held = breath == null ? player.getUseItem().getItem() instanceof StormcallItem : breath.firing();
        if (!held && (breath == null || !StormIgnition.warm(breath.idleAge()))) return;
        float ticks = breath == null ? player.getTicksUsingItem() + partial : breath.visibleSprayAge() + partial;
        float fade = held ? 1 : StormIgnition.afterglow(breath.idleAge() + partial);
        float kick = breath == null ? 0 : recoil(breath, partial) * fade;
        float lift = Mth.clamp(ticks / 3, 0, 1);
        if (breath != null && breath.resumed() && held) {
            float start = StormIgnition.afterglow(breath.idleAge() - breath.sprayAge());
            lift = Mth.lerp(Mth.clamp(ticks / 2, 0, 1), start, 1);
        }
        lift *= fade;
        float entry = breath == null || breath.resumed() ? 0 : impulse(ticks, 6) * fade;
        int sign = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        pose.translate(sign * (-.069 * lift + .022 * kick), .047 * lift + .016 * kick, .03 * lift + .044 * kick);
        pose.mulPose(Axis.XP.rotationDegrees(2.1f * kick + 2.8f * entry));
        pose.mulPose(Axis.ZP.rotationDegrees(sign * (-3.1f * kick - 3.5f * entry)));
    }

    // Project the centre of the bore through the same pose as the held sprite.
    // ItemInHandRenderer uses a separate 70-degree projection, even during overload.
    static Vec3 muzzle(LocalPlayer player, StormBreath breath, float partial) {
        boolean left = player.getMainArm() == HumanoidArm.LEFT;
        PoseStack pose = new PoseStack();
        float pitch = Mth.lerp(partial, player.xBobO, player.xBob);
        float yaw = Mth.lerp(partial, player.yBobO, player.yBob);
        pose.mulPose(Axis.XP.rotationDegrees((player.getViewXRot(partial) - pitch) * .1f));
        pose.mulPose(Axis.YP.rotationDegrees((player.getViewYRot(partial) - yaw) * .1f));
        brace(pose, player, breath, partial);
        pose.translate(left ? -.56 : .56, -.52, -.72);
        var model = Minecraft.getInstance().getItemRenderer().getModel(player.getMainHandItem(), player.level(), player, 0);
        model.applyTransform(left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
                pose, left);
        // Both 16px sprites have the same muzzle at (1.5, 1.5) from the top left.
        Vector3f bore = pose.last().pose().transformPosition(-6.5f / 16, 6.5f / 16, 0, new Vector3f());
        double scale = HAND_PROJECTION / Math.max(.1, -bore.z);
        return new Vec3(bore.x * scale, bore.y * scale, 0);
    }

    private static float impulse(float age, float duration) {
        if (age < 0 || age >= duration) return 0;
        float t = age / duration;
        return Math.min(1, t * 6) * (1 - t) * (1 - t) * 1.44f;
    }

    static float recoil(StormBreath breath, float partial) {
        float t = breath.ignitionAge() + partial;
        if (breath.dischargedHere() && breath.overloadAge() < 8) {
            float age = breath.overloadAge() + partial;
            // Brief draw-in, hard stop, then a small undershoot on the way back to idle.
            return 4.75f * impulse(age - .63f, 6.4f)
                    - .61f * impulse(age + .14f, 1.15f) - .82f * impulse(age - 4.6f, 3.4f);
        }
        // Brace once on ignition. Sustained pressure has no connection to the ammo or damage clock.
        float drift = .062f * Mth.sin(t * .63f) + .034f * Mth.sin(t * 1.73f) + .025f * Mth.sin(t * 2.71f);
        return (breath.overloadLeft() > 0 ? .69f + 1.5f * drift : .32f + drift)
                + (breath.resumed() ? 0 : 1.12f * impulse(breath.visibleSprayAge() + partial, 6))
                + snap(breath.collapseAge() + partial);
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
