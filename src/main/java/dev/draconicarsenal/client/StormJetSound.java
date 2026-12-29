package dev.draconicarsenal.client;

import dev.draconicarsenal.DraconicArsenal;
import dev.draconicarsenal.StormBreath;
import dev.draconicarsenal.StormIgnition;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;

/** Track the firing state independently of the renderer and the lifetime of a lingering chain. */
@Mod.EventBusSubscriber(modid = DraconicArsenal.MOD_ID, value = Dist.CLIENT)
public final class StormJetSound extends AbstractTickableSoundInstance {
    private static final Map<StormBreath, StormJetSound> channels = new HashMap<>();
    private final StormBreath breath;
    private final boolean local;
    private final boolean overloaded;
    private int age;

    private StormJetSound(StormBreath breath, boolean local, boolean overloaded) {
        super(overloaded ? DraconicArsenal.OVERLOAD_LOOP.get() : DraconicArsenal.SWEEP.get(),
                SoundSource.PLAYERS, RandomSource.create());
        this.breath = breath;
        this.local = local;
        this.overloaded = overloaded;
        looping = true;
        relative = local;
        if (local) attenuation = Attenuation.NONE;
        volume = local ? .30f : .20f;
        updatePosition();
    }

    @SubscribeEvent
    public static void join(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide && event.getEntity() instanceof StormBreath breath) {
            channels.putIfAbsent(breath, null);
        }
    }

    @SubscribeEvent
    public static void leave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide && event.getEntity() instanceof StormBreath breath) {
            var jet = channels.remove(breath);
            if (jet != null) jet.stop();
        }
    }

    @SubscribeEvent
    public static void update(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || channels.isEmpty()) return;
        var mc = Minecraft.getInstance();
        var sounds = mc.getSoundManager();
        channels.entrySet().removeIf(e -> e.getKey().isRemoved() || e.getKey().level() != mc.level);
        if (mc.player == null || mc.isPaused()) return;
        for (var entry : channels.entrySet()) {
            var channel = entry.getKey();
            var current = entry.getValue();
            // The opening thunder is a one-shot sent by the server. Starting or resuming
            // a loop late must never retrigger it, even when joining mid-overload.
            boolean overloaded = channel.overloadLeft() > 0;
            // Keep an existing loop silent between taps instead of layering fresh starts.
            boolean audible = (channel.firing() || current != null && StormIgnition.warm(channel.idleAge()))
                    && channel.ignitionAge() >= 4
                    && channel.overloadAge() >= StormBreath.OVERLOAD_CUE_TICKS
                    && mc.player.distanceToSqr(channel) < 24 * 24
                    && mc.options.getSoundSourceVolume(SoundSource.PLAYERS) > 0
                    && mc.options.getSoundSourceVolume(SoundSource.MASTER) > 0;
            if (current != null && (!audible || current.overloaded != overloaded)) {
                current.stop();
                entry.setValue(null);
                current = null;
            }
            if (!audible || !channel.firing()) continue;
            if (current == null || current.isStopped()
                    || channel.tickCount % 20 == 0 && !sounds.isActive(current)) {
                var sound = new StormJetSound(channel, mc.player.getId() == channel.casterId(), overloaded);
                entry.setValue(sound);
                sounds.play(sound);
            }
        }
    }

    private void updatePosition() {
        if (local) return;
        x = breath.getX();
        y = breath.getY();
        z = breath.getZ();
    }

    @Override
    public void tick() {
        if (breath.isRemoved() || breath.level() != Minecraft.getInstance().level) {
            stop();
            return;
        }
        if (!breath.firing()) {
            volume = 0;
            age = 0;
            return;
        }
        updatePosition();
        float strength = Math.min(1f, ++age / 2f);
        if (overloaded) strength *= Math.min(1f, breath.overloadLeft() / 3f);
        long bite = breath.collapseAge();
        // The bite lands about 120 ms into the clip. Dip the loop around the snap.
        if (bite >= 0 && bite < 9) {
            float dip = Math.min(1f, Math.min((bite + 1) / 2f, (9 - bite) / 4f));
            strength *= 1f - (overloaded ? .52f : .45f) * dip;
        }
        volume = (local ? 1f : .68f) * strength;
        float target = !overloaded && breath.focused() ? 1.025f : 1f;
        pitch += .25f * (target - pitch);
    }
}
