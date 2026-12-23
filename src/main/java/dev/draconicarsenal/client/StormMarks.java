package dev.draconicarsenal.client;

import dev.draconicarsenal.DraconicArsenal;
import dev.draconicarsenal.StormBreath;
import dev.draconicarsenal.StormGauge;
import dev.draconicarsenal.StormcallItem;
import juitar.gwrexpansions.client.GunSkillKeyHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = DraconicArsenal.MOD_ID, value = Dist.CLIENT)
public final class StormMarks {
    private static final ResourceLocation RETICLE = ResourceLocation.fromNamespaceAndPath(
            DraconicArsenal.MOD_ID, "textures/gui/storm_meter.png");

    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent event) {
        if (event.getItemStack().getItem() instanceof StormcallItem) {
            event.getToolTip().add(Component.translatable("stormcall.draconic_arsenal.controls",
                    GunSkillKeyHandler.GUN_SKILL.getTranslatedKeyMessage()).withStyle(ChatFormatting.GRAY));
            event.getToolTip().add(Component.translatable("stormcall.draconic_arsenal.pin",
                    Minecraft.getInstance().options.keyShift.getTranslatedKeyMessage()).withStyle(ChatFormatting.GOLD));
        }
    }

    static StormBreath localBreath(Minecraft mc) {
        var player = mc.player;
        var channels = player.level().getEntitiesOfClass(StormBreath.class, player.getBoundingBox().inflate(6),
                beam -> beam.casterId() == player.getId());
        return channels.isEmpty() ? null : channels.get(0);
    }

    @SubscribeEvent
    public static void hud(RenderGuiOverlayEvent.Post event) {
        if (!event.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id())) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isSpectator()) return;
        var stack = mc.player.getMainHandItem();
        if (!(stack.getItem() instanceof StormcallItem)) return;
        StormBreath breath = localBreath(mc);
        var first = breath == null ? null : breath.first();
        var second = breath == null ? null : breath.second();
        var gui = event.getGuiGraphics();
        int x = gui.guiWidth() / 2;
        int y = gui.guiHeight() / 2;
        boolean firing = breath != null && breath.firing();
        boolean dual = first != null && second != null;
        if (firing && dual && breath.pinProgress() >= 0) brackets(gui, x, y, breath);
        if (breath != null) hitFlash(gui, x, y, breath, event.getPartialTick());
        // Only show the three intermediate steps while acquiring or transferring the second mark.
        if (firing && breath.progress() > 0) {
            int step = Math.round(breath.progress() * 4) - 1;
            gui.blit(RETICLE, x - 5, y + 11, step * 12f, 28f, 11, 4, 36, 32);
        }
        long cooldown = breath != null ? breath.cooldown() : StormcallItem.hudCooldown(stack, mc.level.getGameTime());
        int charge = breath == null ? StormcallItem.hudReserve(stack) : breath.chargeTicks();
        var gauge = StormGauge.resolve(cooldown, firing, dual, charge);
        int cellTicks = mc.player.getAbilities().instabuild ? -1 : StormcallItem.energy(stack);
        StormMeter.render(gui, gauge, mc.player, cellTicks, event.getPartialTick());
    }

    private static void brackets(GuiGraphics gui, int x, int y, StormBreath breath) {
        boolean ready = breath.chosen() != null;
        int r = 14 - breath.pinProgress();
        int color = ready ? 0xffffdf87 : 0xffe96341;
        for (int sx : new int[]{-1, 1}) {
            for (int sy : new int[]{-1, 1}) {
                int a = x + sx * r, b = y + sy * r;
                gui.fill(a, b, a - sx * 4, b - sy, color);
                gui.fill(a, b, a - sx, b - sy * 4, color);
            }
        }
    }

    private static void hitFlash(GuiGraphics gui, int x, int y, StormBreath breath, float partial) {
        float age = breath.confirmedAge() + partial;
        if (age < 0 || age >= 3 || breath.pinProgress() >= 0) return;
        boolean heavy = breath.collapseAge() < 4 || breath.boltAge() < 3 || breath.pulseAge() < 3
                || (breath.dischargedHere() && breath.overloadAge() < 5);
        int reach = (heavy ? 7 : 5) - (int) age;
        int frame = Math.max(0, (heavy ? 2 : 1) - (int) age);
        for (int j = 0; j < 4; j++) {
            gui.blit(RETICLE, x + (j < 2 ? -8 - reach : reach), y + (j == 1 || j == 2 ? reach : -8 - reach),
                    9f * j, 9f * frame, 8, 8, 36, 32);
        }
    }

    @SubscribeEvent
    public static void marks(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isSpectator()) return;
        if (!(mc.player.getMainHandItem().getItem() instanceof StormcallItem)) return;
        var breath = localBreath(mc);
        if (breath == null) return;
        var first = breath.first();
        var second = breath.second();
        if (first == null && second == null) return;
        var source = mc.renderBuffers().bufferSource();
        var atlas = new StormAtlas(source, event.getPoseStack().last().pose(), Vec3.ZERO);
        float age = breath.markAge(event.getPartialTick());
        float flash = Math.max(0, 1 - age / 5);
        int column = breath.overloadLeft() > 0 ? 4 : 0;
        boolean linked = first != null && second != null && first != second;
        int row = (breath.tickCount / 2 & 1) * 2;
        if (flash > .48 || (linked ? breath.pulseAge() : breath.boltAge()) < 2) row++;
        if (linked) {
            // Mirror inner barbs when the camera crosses the pair, including rear third person.
            var left = event.getCamera().getLeftVector();
            var delta = first.getPosition(event.getPartialTick()).subtract(second.getPosition(event.getPartialTick()));
            boolean firstOnLeft = delta.x * left.x() + delta.y * left.y() + delta.z * left.z() >= 0;
            marker(event, atlas, first, column + (firstOnLeft ? 2 : 3), row, flash);
            marker(event, atlas, second, column + (firstOnLeft ? 3 : 2), row, flash);
        } else {
            marker(event, atlas, first != null ? first : second, column + (first == second ? 1 : 0), row, flash);
        }
        source.endBatch(StormAtlas.TYPE);
    }

    private static void marker(RenderLevelStageEvent event, StormAtlas atlas, LivingEntity target, int symbol, int row, float flash) {
        Vec3 c = target.getPosition(event.getPartialTick()).subtract(event.getCamera().getPosition())
                .add(0, target.getBbHeight() + .72, 0);
        double distance = c.length();
        // Cap the angle at close range, then preserve a readable silhouette out to breath range.
        double radius = Math.min(.52, Math.min(Math.max(.34, distance * .021), distance * .04));
        atlas.face(c, radius * (1 + .12 * flash), symbol * 16, 256 + row * 16, 16, 255);
    }
}
