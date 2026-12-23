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
            double horizontalOffset = (overloaded ? .866 : .806) + .014 * kick;
            double verticalOffset = (overloaded ? -.161 : -.185) + .032 * kick;
            mouth = eye.add(forward.scale(.68)).add(side.scale(horizontalOffset * .68 / projection))
                    .add(up.scale(verticalOffset * .68 / projection));
        }
        new StormPlume(atlas, anchor, mouth, forward, local, projection, spell, partial, effects, detail)
                .draw(spell, partial);

        if (spell.dischargedHere() && spell.overloadAge() < 10) {
            effects.shock(mouth, forward, up, spell.overloadAge() + partial, local, projection);
            for (int i = 0; i < 2; i++) {
                Entity target = spell.dischargedTarget(i == 1);
                if (target != null) strike(spell, target, effects, origin, partial, true, detail, spell.overloadAge() - i * 2);
            }
        }
        float closing = spell.collapseAge() + partial;
        if (closing >= 0 && closing < 7) {
            Vec3 hit = spell.returnPoint(2);
            for (int i = 0; i < 2; i++) {
                Vec3 endpoint = spell.returnPoint(i);
                if (closing < 4) effects.arc(endpoint.lerp(hit, closing * .25), hit, closing, 97 + i, false);
            }
            effects.shards(hit, closing, 1.22);
            effects.claw(hit, closing, true);
            effects.impact(hit, forward, closing, 1.13, true, true);
        }
        var first = spell.first();
        var second = spell.second();
        if (first == null || second == null) return;
        if (first == second) {
            if (spell.boltAge() < 8) strike(spell, first, effects, origin, partial, false, detail, spell.boltAge());
            return;
        }
        Vec3 a = center(first, partial).subtract(origin);
        Vec3 b = center(second, partial).subtract(origin);
        float wave = spell.pulseAge() + partial;
        effects.chain(a, b, wave, spell.markAge(partial), overloaded || spell.pinProgress() >= 0);
        effects.ground(first.getPosition(partial).subtract(origin), wave, false);
        effects.ground(second.getPosition(partial).subtract(origin), wave, false);
        // A heavy return stroke accents every fourth live pulse. It never applies extra damage.
        long pulseTick = spell.overloadAge() - spell.pulseAge();
        if (overloaded && spell.firing() && pulseTick >= 40 && pulseTick % 40 < 10 && wave < 8) {
            strike(spell, pulseTick < 80 ? first : second, effects, origin, partial, false, detail, spell.pulseAge());
        }
        for (int i = 0; i < 3; i++) {
            int id = spell.arc(i);
            if (id == 0) continue;
            Entity other = spell.level().getEntity(id);
            if (other != null) effects.arc(a.lerp(b, spell.arcStart(i)), center(other, partial).subtract(origin), wave, i, true);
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
