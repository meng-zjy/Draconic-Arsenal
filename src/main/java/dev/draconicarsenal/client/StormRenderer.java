package dev.draconicarsenal.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.draconicarsenal.DraconicArsenal;
import dev.draconicarsenal.StormBreath;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.WeakHashMap;

import static dev.draconicarsenal.client.StormAtlas.UP;

@Mod.EventBusSubscriber(modid = DraconicArsenal.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class StormRenderer extends EntityRenderer<StormBreath> {
    private static final ResourceLocation ZAP = ResourceLocation.fromNamespaceAndPath("saintsdragons", "raevyx_storm_zap");
    private final WeakHashMap<StormBreath, Long> lastZap = new WeakHashMap<>();

    private StormRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(DraconicArsenal.BREATH.get(), StormRenderer::new);
    }

    @Override public ResourceLocation getTextureLocation(StormBreath spell) { return StormAtlas.TEXTURE; }

    private static Vec3 center(Entity target, float partial) {
        return target.getPosition(partial).add(0, target.getBbHeight() * .50, 0);
    }

    @Override
    public void render(StormBreath spell, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (!(spell.level().getEntity(spell.casterId()) instanceof Player player)) return;
        var mc = Minecraft.getInstance();
        var camera = mc.gameRenderer.getMainCamera();
        Vec3 origin = spell.getPosition(partial);
        Vec3 eye = camera.getPosition().subtract(origin);
        int detail = switch (mc.options.particles().get()) {
            case ALL -> 2;
            case DECREASED -> 1;
            case MINIMAL -> 0;
        };
        if (eye.lengthSqr() > 32 * 32) detail = 0;
        StormAtlas atlas = new StormAtlas(buffers, pose.last().pose(), eye);
        StormEffects effects = new StormEffects(atlas, detail);
        boolean overloaded = spell.overloadLeft() > 0;
        boolean local = !camera.isDetached() && camera.getEntity() == player;
        Vec3 forward = player.getViewVector(partial);
        Vec3 horizontal = Vec3.directionFromRotation(0, player.getViewYRot(partial)).cross(UP);
        Vec3 side = horizontal.scale(player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1);
        Vec3 up = horizontal.cross(forward);
        double projection = Math.max(.5, RenderSystem.getProjectionMatrix().m11());
        Vec3 anchor = player.getEyePosition(partial).subtract(origin);
        Vec3 mouth = anchor.add(forward.scale(1.04)).add(side.scale(.29)).add(up.scale(-.27));
        if (local) {
            float kick = StormHand.recoil(spell, partial);
            // The muzzle is a physical locator, so overload must not move it.
            // Only recoil changes the view, keeping the breath centred on the
            // same barrel when the HUD and energy state switch.
            double horizontalOffset = .806 + .014 * kick;
            double verticalOffset = -.185 + .032 * kick;
            mouth = eye.add(forward.scale(.68)).add(side.scale(horizontalOffset * .68 / projection))
                    .add(up.scale(verticalOffset * .68 / projection));
        }
        new StormPlume(atlas, anchor, mouth, forward, local, projection, spell, partial, effects, detail)
                .draw(spell, partial);
        if (spell.firing()) {
            effects.muzzle(mouth, forward, spell.sprayAge() + partial,
                    overloaded, local, projection, detail);
        }

        if (spell.dischargedHere() && spell.overloadAge() < 10) {
            effects.shock(mouth, forward, up, spell.overloadAge() + partial, local, projection);
            for (int i = 0; i < 2; i++) {
                Entity target = spell.dischargedTarget(i == 1);
                if (target != null) strike(spell, target, effects, origin, partial, true, detail, spell.overloadAge() - i * 2);
            }
        }
        float closing = spell.collapseAge() + partial;
        if (closing >= 0 && closing < 9 && spell.victimSlot() >= 0) {
            int depth = 1;
            for (int i = 0; i < StormBreath.LIMIT; i++) depth = Math.max(depth, spell.returnDepth(i));
            for (int i = 0; i < StormBreath.LIMIT; i++) {
                int to = spell.returnTo(i);
                if (to < 0) continue;
                float progress = closing / 3.5f * depth - depth + spell.returnDepth(i);
                effects.returnStroke(spell.returnPoint(i).subtract(origin), spell.returnPoint(to).subtract(origin), progress, i);
            }
            if (closing >= 2) effects.bite(spell.returnPoint(spell.victimSlot()).subtract(origin), closing - 2);
        }
        Entity bolt = spell.struck();
        if (bolt != null && spell.boltAge() < 8) strike(spell, bolt, effects, origin, partial, false, detail, spell.boltAge());
        float wave = spell.pulseAge() + partial;
        int lit = 0;
        for (int i = 0; i < StormBreath.LIMIT; i++) {
            int parent = spell.parent(i);
            if (parent < 0) continue;
            var target = spell.mark(i);
            var from = spell.mark(parent);
            if (target == null || from == null) continue;
            Vec3 a = center(from, partial).subtract(origin);
            Vec3 b = center(target, partial).subtract(origin);
            boolean temp = i >= StormBreath.PRIMARY;
            effects.chain(a, b, wave, Math.min(spell.markAge(i, partial), spell.markAge(parent, partial)), overloaded, temp);
            if ((lit & (1 << i)) == 0) effects.ground(target.getPosition(partial).subtract(origin), wave, false);
            if ((lit & (1 << parent)) == 0) effects.ground(from.getPosition(partial).subtract(origin), wave, false);
            long pulseTick = spell.overloadAge() - spell.pulseAge();
            if (lit == 0 && overloaded && spell.firing() && pulseTick >= 40 && pulseTick % 40 < 10 && wave < 8) {
                strike(spell, pulseTick < 80 ? from : target, effects, origin, partial, false, detail, spell.pulseAge());
            }
            lit |= (1 << i) | (1 << parent);
        }
    }

    private void strike(StormBreath spell, Entity target, StormEffects effects, Vec3 origin,
                        float partial, boolean opening, int detail, long ticks) {
        if (ticks < 0 || ticks >= 8) return;
        float age = ticks + partial;
        boolean heavy = opening || spell.overloadLeft() > 0;
        Vec3 world = center(target, partial);
        Vec3 point = world.subtract(origin);
        if (age < (opening ? 6.5 : 5)) {
            Vec3 sky = world.add(0, heavy ? 24 : 18, 0);
            Vec3 top = spell.level().clip(new ClipContext(world, sky, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, spell)).getLocation().subtract(origin);
            long event = spell.level().getGameTime() - ticks;
            effects.bolt(top, point, age, heavy, (int) (event / 8) + target.getId());
            if (detail == 2 && ticks < 2 && lastZap.getOrDefault(spell, Long.MIN_VALUE) != event) {
                lastZap.put(spell, event);
                zap(spell, world);
            }
        }
        effects.ground(target.getPosition(partial).subtract(origin), age, heavy);
        if (heavy) effects.claw(point, age, opening);
        effects.shards(point, age, heavy ? 1.14 : .76);
    }

    private static void zap(StormBreath spell, Vec3 world) {
        double distance = world.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition());
        if (distance < 9 || distance > 24 * 24) return;
        if (ForgeRegistries.PARTICLE_TYPES.getValue(ZAP) instanceof SimpleParticleType type) {
            spell.level().addParticle(type, world.x, world.y + .25, world.z, 0, 0, 0);
        }
    }
}
