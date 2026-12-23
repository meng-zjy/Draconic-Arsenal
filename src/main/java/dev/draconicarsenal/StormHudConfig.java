package dev.draconicarsenal;

import net.minecraftforge.common.ForgeConfigSpec;

/** Per-client offsets in scaled GUI pixels, independent of the player's aim and skill timing. */
public final class StormHudConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue OFFSET_X;
    public static final ForgeConfigSpec.IntValue OFFSET_Y;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("stormcall");
        OFFSET_X = builder.comment("Overload meter horizontal offset. Positive moves right.")
                .defineInRange("meterOffsetX", 0, -2048, 2048);
        OFFSET_Y = builder.comment("Overload meter vertical offset. Positive moves down.")
                .defineInRange("meterOffsetY", 0, -2048, 2048);
        builder.pop();
        SPEC = builder.build();
    }

    private StormHudConfig() {}
}
