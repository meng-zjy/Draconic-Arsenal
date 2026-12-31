package dev.draconicarsenal.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.draconicarsenal.CinderFlow;
import dev.draconicarsenal.DraconicArsenal;
import juitar.gwrexpansions.client.GunSkillKeyHandler;
import juitar.gwrexpansions.network.GWRENetwork;
import juitar.gwrexpansions.network.GunSkillPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.joml.Vector3f;

import static dev.draconicarsenal.CinderChamber.*;

@Mod.EventBusSubscriber(modid = DraconicArsenal.MOD_ID, value = Dist.CLIENT)
public final class CinderHand implements IClientItemExtensions {
    private static boolean watchingSkill, skillWasDown;
    private static final ResourceLocation GRASP = ResourceLocation.fromNamespaceAndPath(
            DraconicArsenal.MOD_ID,"textures/gui/cinder_grasp.png");

    @Mod.EventBusSubscriber(modid = DraconicArsenal.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Models {
        @SubscribeEvent public static void setup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> ItemProperties.register(DraconicArsenal.CINDERMAW.get(),
                    ResourceLocation.fromNamespaceAndPath(DraconicArsenal.MOD_ID,"chamber"),
                    (stack,world,actor,seed) -> {
                        if (world != null && age(stack,OPEN,world.getGameTime()) < 7) return 1;
                        return .25f * (heat(stack)/CinderFlow.UNIT);
                    }));
        }
        @SubscribeEvent public static void renders(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(DraconicArsenal.CINDER_VOLLEY.get(), CinderRenderer::new);
        }
    }

    @Override public HumanoidModel.ArmPose getArmPose(LivingEntity e, InteractionHand hand, ItemStack stack) {
        return hand == InteractionHand.MAIN_HAND && charging(stack,e.level().getGameTime()) >= 0
                ? HumanoidModel.ArmPose.CROSSBOW_HOLD : null;
    }

    private static int charging(ItemStack gun, long now) {
        long elapsed = age(gun,CHARGE,now);
        return elapsed < 72000 ? (int)elapsed : -1;
    }

    // GWRE 1.2.9 polls isDown at END. Only supply taps that began AND ended between polls.
    // Drain stale clicks on equip so switching guns cannot turn a previous press into a shot.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void quickTap(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || mc.player.isSpectator()
                || !mc.player.getMainHandItem().is(DraconicArsenal.CINDERMAW.get())) {
            watchingSkill = false;
            return;
        }
        var key = GunSkillKeyHandler.GUN_SKILL;
        boolean down = key.isDown(), clicked = false;
        while (key.consumeClick()) clicked = true;
        if (watchingSkill && clicked && !skillWasDown && !down) {
            GWRENetwork.CHANNEL.sendToServer(new GunSkillPacket(true));
            GWRENetwork.CHANNEL.sendToServer(new GunSkillPacket(false));
        }
        watchingSkill = true;
        skillWasDown = down;
    }

    // Held use repeats every four ticks. During R, even a no-op CONSUME would reset
    // ItemInHandRenderer.mainHandHeight. Leave the physical key down for automatic resumption.
    @SubscribeEvent public static void whileCharging(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND) return;
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || !p.getMainHandItem().is(DraconicArsenal.CINDERMAW.get())) return;
        if (charging(p.getMainHandItem(),p.level().getGameTime()) < 0) return;
        event.setSwingHand(false);
        event.setCanceled(true);
    }

    @Override public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer p, HumanoidArm arm,
                                                      ItemStack gun, float partial, float equip, float swing) {
        if (arm != p.getMainArm()) return false;
        brace(pose, p, gun, partial);
        long now = p.level().getGameTime();
        if (charging(gun,now) >= 0 || age(gun,OPEN,now)<9 || age(gun,SHOT,now)<7
                || (Minecraft.getInstance().options.keyUse.isDown() && swing == 0)) {
            // Use the same anchor as muzzle(). Only our shot / feed / brace moves the barrel.
            pose.translate(arm == HumanoidArm.LEFT ? -.56 : .56, -.52, -.72);
            return true;
        }
        return false;
    }

    private static void brace(PoseStack pose, LocalPlayer p, ItemStack gun, float partial) {
        long now = p.level().getGameTime();
        float firing = age(gun,SHOT,now)+partial;
        float kick = firing<7 ? (1-firing/7)*(1-firing/7) : 0;
        float feed = age(gun,OPEN,now)+partial;
        float tilt = feed<9 ? Mth.sin(feed/9*Mth.PI) : 0;
        int held = charging(gun,now);
        float brace = held >= 0 ? Math.min(1,(held+partial)/14) : 0;
        brace = brace*brace*(3-2*brace);
        int side = p.getMainArm()==HumanoidArm.LEFT?-1:1;
        float weight = gun.hasTag()?1+.22f*gun.getTag().getInt("CinderTier"):1;
        pose.translate(side*(-.15*tilt-.055*brace),.045*brace+.045*kick+.145*tilt,.07*kick*weight);
        pose.mulPose(Axis.XP.rotationDegrees(7*kick*weight-3*tilt));
        pose.mulPose(Axis.ZP.rotationDegrees(side*(-8*tilt-4*brace)));
        if (tilt > 0) {
            pose.translate(side*.56,-.3,-.72);
            pose.mulPose(Axis.YP.rotationDegrees(side*24*tilt));
            pose.translate(-side*.56,.3,.72);
        }
    }

    // Match the held item's own projection, including the tilted breech during a recall.
    static Vec3 muzzle(LocalPlayer p, float partial) {
        PoseStack pose = new PoseStack();
        boolean left = p.getMainArm() == HumanoidArm.LEFT;
        pose.mulPose(Axis.XP.rotationDegrees((p.getViewXRot(partial)-Mth.lerp(partial,p.xBobO,p.xBob))*.1f));
        pose.mulPose(Axis.YP.rotationDegrees((p.getViewYRot(partial)-Mth.lerp(partial,p.yBobO,p.yBob))*.1f));
        ItemStack gun = p.getMainHandItem();
        brace(pose, p, gun, partial);
        pose.translate(left ? -.56 : .56, -.52, -.72);
        var model = Minecraft.getInstance().getItemRenderer().getModel(gun, p.level(), p, 0);
        model.applyTransform(left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
                pose, left);
        Vector3f pixel = pose.last().pose().transformPosition(-6f/16,6f/16,0,new Vector3f());
        double projection = StormHand.HAND_PROJECTION / Math.max(.1,-pixel.z);
        return new Vec3(pixel.x*projection,pixel.y*projection,0);
    }

    @SubscribeEvent public static void tooltip(ItemTooltipEvent event) {
        ItemStack s = event.getItemStack();
        if (s.is(DraconicArsenal.IGNIVORUS_SHELL.get())) {
            event.getToolTip().add(Component.translatable("item.draconic_arsenal.ignivorus_shell.desc")
                    .withStyle(ChatFormatting.GRAY));
        } else if (s.is(DraconicArsenal.CINDERMAW.get())) {
            event.getToolTip().add(Component.translatable("cindermaw.draconic_arsenal.skill",
                    GunSkillKeyHandler.GUN_SKILL.getTranslatedKeyMessage()).withStyle(ChatFormatting.GOLD));
            event.getToolTip().add(Component.translatable("cindermaw.draconic_arsenal.modes").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    @SubscribeEvent public static void overlay(RenderGuiOverlayEvent.Post event) {
        if (!event.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id())) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || p.isSpectator() || mc.options.hideGui) return;
        ItemStack gun = p.getMainHandItem();
        if (!gun.is(DraconicArsenal.CINDERMAW.get())) return;
        long now = p.level().getGameTime();
        boolean left = p.getMainArm()==HumanoidArm.LEFT;
        GuiGraphics g = event.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        int stored = heat(gun);
        int tier = CinderFlow.tier(charging(gun,now),stored);
        CinderMeter.render(g, p, gun, left, stored, tier, now, event.getPartialTick());
        if (tier>0) for (int i=0;i<tier;i++) {
            int u=w/2-2-(tier-1)*3+i*6;
            g.fill(u,h/2+10,u+4,h/2+12,0xffffba51);
        }
        if (!mc.options.getCameraType().isFirstPerson()) return;
        long elapsed = age(gun,SUN,now), closed = age(gun,CLOSE,now);
        boolean sun = elapsed < CinderFlow.SUN_LIFE;
        if (!sun && closed >= 14) return;
        double partial = event.getPartialTick();
        double held = sun ? elapsed + partial : gun.getTag().getInt(HELD);
        double clock = CinderFlow.fallClock(held, sun ? -1 : closed + partial);
        double power = CinderFlow.growth(held);
        int frame = clock < 0 ? (int) held : 70 + 10 * Math.min(2, (int)(3*power)) + Math.min(9,(int)clock);
        int u = frame % 10 * 100 + 9, v = frame / 10 * 100;
        double show = ease((held + (sun ? 0 : closed + partial))/7) * (1 - ease((clock-9)/8));
        double lift = 65 + power*6 + 2*Math.sin(held*.2) + 15*ease((clock+1.6)/4.4) - 32*ease((clock-4.6)/3.2);
        double offset = -1 + 14*ease(clock/5.8) - 11*ease((clock-6)/2.6) + 3*Math.sin(held*.125);
        double scale = Math.min(h/240.0,w/363.0);
        int x = (int)Math.round(scale*offset), y = h-(int)Math.round(scale*show*lift);
        int width = (int)Math.round(82*scale), height = (int)Math.round(98*scale);
        g.blit(GRASP,left?w-x-width:x,y,width,height,(float)(left?u+82:u),(float)v,left?-82:82,98,1024,1024);
    }

    private static double ease(double t) {
        t = Mth.clamp(t,0,1);
        return t*t*(3-2*t);
    }

    @SubscribeEvent public static void impact(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || p.isSpectator() || event.getCamera().getEntity()!=p || event.getCamera().isDetached()) return;
        ItemStack gun = p.getMainHandItem();
        if (!gun.is(DraconicArsenal.CINDERMAW.get())) return;
        long now = p.level().getGameTime(), closed = age(gun,CLOSE,now);
        if (closed >= 12 || age(gun,SUN,now) < CinderFlow.SUN_LIFE) return;
        int held = gun.getTag().getInt(HELD);
        double t = CinderFlow.fallClock(held, closed + event.getPartialTick()) - CinderFlow.DROP;
        if (t<0 || t>=7) return;
        double kick = (.42+.58*CinderFlow.growth(held))*Math.cos(t*1.78)*Math.exp(-t*.51);
        event.setPitch(event.getPitch()+(float)(1.25*kick*mc.options.damageTiltStrength().get()));
    }
}
