package dev.draconicarsenal.client;

import dev.draconicarsenal.CinderFlow;
import dev.draconicarsenal.DraconicArsenal;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import static dev.draconicarsenal.CinderChamber.*;

/** Separate the heart's lifetime from heat earned while the claws are open. */
final class CinderMeter {
    private static final ResourceLocation ATLAS = ResourceLocation.fromNamespaceAndPath(
            DraconicArsenal.MOD_ID, "textures/gui/cinder_heartlock.png");
    private static final int SIZE = 1024, WIDTH = 64, COLUMNS = 16;
    // Each tier packs only affordable amounts of heat, starting at the cost of the tier.
    // 13 idle states, 9 one-flame, 5 two-flame, 1 three-flame. Each has six fire frames.
    private static final int[] FIRST_SHELL = {0, 13, 22, 27};

    private CinderMeter() {}

    private static int heart(ItemStack gun, long now, int stored, int tier, int beat) {
        long sun = age(gun, SUN, now);
        if (sun < CinderFlow.SUN_LIFE) {
            return sun < CinderFlow.SUN_GROWTH ? 40 + (int) (sun * 60 / CinderFlow.SUN_GROWTH)
                    : 100 + (int) ((sun - CinderFlow.SUN_GROWTH) % 10);
        }
        long closed = age(gun, CLOSE, now);
        if (closed < 12) return 110 + (int) closed;
        long feed = age(gun, OPEN, now);
        if (tier == 0 && feed < 6) return 122 + (int) feed;
        // Empty, loaded, then three cocked poses with an eight-frame heartbeat each.
        return (stored == 0 ? 0 : (tier + 1) * 8) + beat;
    }

    static void render(GuiGraphics gui, LocalPlayer player, ItemStack gun, boolean left,
                       int stored, int tier, long now, float partial) {
        // Stick to whole physical pixels even at a large GUI scale. Keep the heart above the barrel.
        double guiScale = Minecraft.getInstance().getWindow().getGuiScale();
        int pixels = Math.max(1, (int) Math.round(guiScale * Math.min(1, gui.guiHeight() / 360.0)));
        float scale = (float) (pixels / guiScale);
        int width = Math.round(gui.guiWidth() / scale), height = Math.round(gui.guiHeight() / scale);
        int x = left ? 6 : width - WIDTH - 6;
        int y = Math.min(Math.round(height * .35f) - 42, Math.round(height * .47f) - 80);
        if (!left && player.getActiveEffects().stream().anyMatch(e -> !e.getEffect().isBeneficial())) {
            y = Math.max(y, Mth.ceil(52 / scale));
        }
        y = Mth.clamp(y, 0, Math.max(0, height - 96));

        // Keep the animation clock precise in long-running worlds and frozen when paused.
        float time = now % 120 + partial;
        int flame = (int) (time * .8f) % 6;
        int shell = (FIRST_SHELL[tier] + stored - CinderFlow.cost(tier)) * 6 + flame;
        int core = heart(gun, now, stored, tier, (int) (time * .6f) % 8);
        gui.pose().pushPose();
        gui.pose().scale(scale, scale, 1);
        gui.pose().translate(x, y, 0);
        // Lower layer starts at atlas row 512. The metal hinge covers its upper edge.
        draw(gui, left, 0, 40, WIDTH, 40, shell % COLUMNS * WIDTH, 512 + shell / COLUMNS * 40);
        draw(gui, left, 0, 0, WIDTH, 64, core % COLUMNS * WIDTH, core / COLUMNS * 64);

        int waiting = pending(gun, player);
        long arrival = age(gun, HARVEST, now);
        int before = arrival < 12 ? gun.getTag().getInt(HARVEST_FROM) : stored;
        for (int i = 0; i < 3; i++) {
            int u = 9 + i * 15, drop = i == 1 ? 4 : 0;
            int start = i * CinderFlow.UNIT;
            int ready = Mth.clamp(waiting - start, 0, CinderFlow.UNIT);
            if (ready > 0) {
                draw(gui, left, u, 71 + drop + (i < tier ? 4 : 0), 16, 16,
                        (flame * 4 + ready - 1) * 16, 960);
            }
            // Heat arrives on hit. Only flash the affected shells as the sparks reach the bore.
            if (arrival >= 6 && arrival < 12 && before < start + CinderFlow.UNIT && stored > start) {
                draw(gui, left, u, 45 + drop, 16, 32, (int) (arrival - 6) * 16, 976);
            }
        }
        gui.pose().popPose();
    }

    private static void draw(GuiGraphics gui, boolean left, int x, int y, int w, int h, int u, int v) {
        gui.blit(ATLAS, left ? WIDTH - x - w : x, y, w, h, (float) (left ? u + w : u), (float) v,
                left ? -w : w, h, SIZE, SIZE);
    }
}
