package dev.draconicarsenal.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.draconicarsenal.CinderFlow;
import dev.draconicarsenal.DraconicArsenal;
import juitar.gwrexpansions.client.GunSkillKeyHandler;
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
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.joml.Vector3f;

import static dev.draconicarsenal.CinderChamber.*;

@Mod.EventBusSubscriber(modid = DraconicArsenal.MOD_ID, value = Dist.CLIENT)
public final class CinderHand implements IClientItemExtensions {
    private static final ResourceLocation[] CLAWS = {claw(0), claw(1), claw(2)};
    private static ResourceLocation claw(int n) {
        return ResourceLocation.fromNamespaceAndPath(DraconicArsenal.MOD_ID,"textures/gui/cinder_claw_"+n+".png");
    }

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
        int stored = heat(gun), waiting = pending(gun,p);
        int tier = CinderFlow.tier(charging(gun,now),stored);
        int x = left?12:w-24;
        long arrival = age(gun,HARVEST,now);
        int previous = arrival<14 ? gun.getTag().getInt(HARVEST_FROM) : stored;
        for (int i=0; i<3; i++) {
            int y = h/2+12-i*15;
            int filled = Mth.clamp(stored-4*i,0,4);
            int ready = Mth.clamp(waiting-4*i,0,4);
            g.fill(x-2,y-1,x+12,y+12,0xff2d1a20);
            g.fill(x,y-3,x+10,y+13,0xff2d1a20);
            g.fill(x-1,y,x+11,y+11,i<tier?0xffffda80:0xff855044);
            g.fill(x+1,y-2,x+9,y+12,0xff493036);
            g.fill(x+2,y+9-2*filled,x+8,y+9,0xffed5819);
            if (filled>0) g.fill(x+3,y+10-2*filled,x+6,y+9,filled==4?0xffffdb6a:0xffff9828);
            // Flash only the chambers that actually received heat, as the stream reaches the bore.
            if (arrival>=6 && arrival<14 && previous<(i+1)*CinderFlow.UNIT && stored>i*CinderFlow.UNIT) {
                int bright=arrival<10?0xfffff2a6:0xffff942d;
                g.fill(x-1,y-1,x+11,y+1,bright);
                g.fill(x-1,y+10,x+11,y+12,bright);
                g.fill(x+2,y+9-2*filled,x+8,y+9,bright);
                int spark = (int)(arrival-6);
                int u = left?x+14+spark:x-7-spark;
                g.fill(u,y+6-spark,u+3,y+9-spark,bright);
            }
            if (ready>0) {
                int ember = left?x+13:x-5;
                g.fill(ember,y+9-2*ready,ember+2,y+9,now%8<4?0xfffc8531:0xffffce64);
            }
        }
        if (tier>0) for (int i=0;i<tier;i++) {
            int u=w/2-2-(tier-1)*3+i*6;
            g.fill(u,h/2+10,u+4,h/2+12,0xffffba51);
        }
        long elapsed = age(gun,SUN,now), closed = age(gun,CLOSE,now);
        boolean sun = elapsed<CinderFlow.SUN_LIFE;
        if (!mc.options.getCameraType().isFirstPerson() || (!sun && closed>=8)) return;
        int frame = sun?0:closed<2?1:2;
        int rise = (int)(sun?Math.max(0,4-elapsed)*5:Math.max(0,closed-3)*6);
        int size = Mth.clamp(h/5,40,82);
        int edge = Math.min(w/5, 30) + 4;
        g.blit(CLAWS[frame],left?w-edge-size:edge,h-size+rise,size,size,0,0,40,40,40,40);
    }
}
