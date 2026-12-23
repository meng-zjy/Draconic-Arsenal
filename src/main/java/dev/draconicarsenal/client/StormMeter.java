package dev.draconicarsenal.client;

import dev.draconicarsenal.DraconicArsenal;
import dev.draconicarsenal.StormGauge;
import dev.draconicarsenal.StormGauge.Phase;
import dev.draconicarsenal.StormHudConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;

/** Vertical dragon on the main-arm side. The active animation follows server time, even after re-equipping. */
final class StormMeter {
    private static final int WIDTH = 40, HEIGHT = 64, MARGIN = 14;
    private static final int COLUMNS = 16, ATLAS_WIDTH = COLUMNS * WIDTH, ATLAS_HEIGHT = 9 * HEIGHT;
    private static final ResourceLocation DRAGON = ResourceLocation.fromNamespaceAndPath(
            DraconicArsenal.MOD_ID, "textures/gui/storm_dragon.png");
    private static Phase last = Phase.HIDDEN;
    private static int lastTick;
    private static float lastPartial, level, reserve;

    static void render(GuiGraphics gui, StormGauge state, Player player, int cellTicks, float partial) {
        Phase phase = state.phase();
        if (phase == Phase.HIDDEN) {
            last = Phase.HIDDEN;
            return;
        }
        int tick = player.tickCount;
        float delta = tick - lastTick + partial - lastPartial;
        lastTick = tick;
        lastPartial = partial;
        if (phase != last || delta < 0 || delta > 4) {
            level = state.fraction();
            reserve = state.reserve();
            last = phase;
        } else {
            float blend = 1 - (float) Math.exp(-delta * 1.35);
            level = approach(level, state.fraction(), blend);
            reserve = approach(reserve, state.reserve(), blend);
        }
        int frame = switch (phase) {
            case CHARGING -> Mth.clamp(Math.round(level * 25), 0, 25);
            case READY -> 26 + (tick / 2 & 3);
            case ACTIVE -> 32 + Mth.clamp((int) ((1 - state.fraction()) * 72 + partial * .6f), 0, 71);
            case RECHARGING -> 104 + Mth.clamp(Math.round(reserve * 25), 0, 25);
            default -> throw new IllegalStateException();
        };
        int w = gui.guiWidth(), h = gui.guiHeight();
        boolean left = player.getMainArm() == HumanoidArm.LEFT;
        int edge = left ? MARGIN : w - MARGIN - WIDTH;
        // At high GUI scales leave room for peak recoil, without resampling the pixel art.
        int top = Math.min(Math.round(h * .35f) - HEIGHT / 2, Math.round(h * .455f) - HEIGHT);
        if (!left && top < 52) {
            for (var effect : player.getActiveEffects()) {
                if (effect.showIcon() && !effect.getEffect().isBeneficial()) {
                    top = 52; // Vanilla's second effect row ends at y=51.
                    break;
                }
            }
        }
        int x = Mth.clamp(edge + StormHudConfig.OFFSET_X.get(), 2, w - WIDTH - 2);
        int y = Mth.clamp(top + StormHudConfig.OFFSET_Y.get(), 2, h - HEIGHT - 2);
        dragon(gui, left, x, y, frame, HEIGHT);
        if (phase == Phase.RECHARGING) {
            // The cold frame shows stored charge too. Restore warm colours from tail to horns.
            dragon(gui, left, x, y, frame - 104, Math.round(HEIGHT * level));
        }
        if (cellTicks >= 0) {
            // The unused part of the last row holds 41 inlays for the current breath cell.
            int cell = Math.min(cellTicks, 40);
            region(gui, left, x + (left ? WIDTH - 18 - 17 : 18), y + 45,
                    80 + (cell % 28) * 20, 512 + (cell / 28) * 16, 17, 15);
        }
    }

    private static void dragon(GuiGraphics gui, boolean left, int x, int y, int frame, int height) {
        if (height <= 0) return;
        int skip = HEIGHT - height;
        region(gui, left, x, y + skip, frame % COLUMNS * WIDTH, frame / COLUMNS * HEIGHT + skip, WIDTH, height);
    }

    private static void region(GuiGraphics gui, boolean left, int x, int y, int u, int v, int width, int height) {
        // Mirror U only. Reversing the quad winding can cull the entire left-hand HUD.
        gui.blit(DRAGON, x, y, width, height, (float) (left ? u + width : u), (float) v,
                left ? -width : width, height, ATLAS_WIDTH, ATLAS_HEIGHT);
    }

    private static float approach(float current, float target, float blend) {
        return target == 0 || target == 1 ? target : Mth.lerp(blend, current, target);
    }
}
