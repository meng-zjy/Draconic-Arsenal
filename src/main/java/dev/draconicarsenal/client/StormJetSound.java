package dev.draconicarsenal.client;

import dev.draconicarsenal.DraconicArsenal;
import dev.draconicarsenal.StormBreath;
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
    private int age;

    private StormJetSound(StormBreath breath, boolean local) {
        super(DraconicArsenal.SWEEP.get(), SoundSource.PLAYERS, RandomSource.create());
        this.breath = breath;
        this.local = local;
        looping = true;
        relative = local;
        if (local) attenuation = Attenuation.NONE;
        volume = .06f;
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
            boolean audible = channel.firing() && channel.sprayAge() >= 2
                    && mc.player.distanceToSqr(channel) < 24 * 24
                    && mc.options.getSoundSourceVolume(SoundSource.PLAYERS) > 0
                    && mc.options.getSoundSourceVolume(SoundSource.MASTER) > 0;
            if (!audible) {
                if (current != null) {
                    current.stop();
                    entry.setValue(null);
                }
            } else if (current == null || current.isStopped()
                    || channel.tickCount % 20 == 0 && !sounds.isActive(current)) {
                var sound = new StormJetSound(channel, mc.player.getId() == channel.casterId());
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
        if (breath.isRemoved() || !breath.firing() || breath.level() != Minecraft.getInstance().level) {
            stop();
            return;
        }
        updatePosition();
        int opening = breath.overloadAge();
        float strength = opening < 8 ? .035f : opening < 23 ? .45f : .81f;
        long bite = breath.collapseAge();
        if (bite < 9) strength *= .14f + .86f * Math.max(0, bite - 4) / 5f;
        volume = (local ? 1.22f : .82f) * strength * Math.min(1, ++age / 5f);
        float target = breath.overloadLeft() > 0 ? 1.14f : breath.focused() ? 1.035f : 1f;
        pitch += .25f * (target - pitch);
    }
}
