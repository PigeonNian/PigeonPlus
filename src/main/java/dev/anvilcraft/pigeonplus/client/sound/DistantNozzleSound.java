package dev.anvilcraft.pigeonplus.client.sound;

import dev.anvilcraft.pigeonplus.init.AddonSounds;
import dev.anvilcraft.pigeonplus.util.NozzleSoundField;
import dev.dubhe.anvilcraft.api.sound.SoundHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** 远场声按声程延迟到达，靠近喷口时逐渐让位给已有的点火声和喷射声。 */
public final class DistantNozzleSound extends AbstractTickableSoundInstance {
    private static final List<Arrival> PENDING = new ArrayList<>();
    private static final List<DistantNozzleSound> PLAYING = new ArrayList<>();
    private final ClientLevel level;
    private final Vec3 outlet;
    private final long started;

    private DistantNozzleSound(ClientLevel level, Vec3 outlet, boolean launch, float gain) {
        super(launch ? AddonSounds.ENGINE_DISTANT_LAUNCH.get() : AddonSounds.ENGINE_DISTANT.get(),
            SoundSource.BLOCKS, RandomSource.create());
        this.level = level;
        this.outlet = outlet;
        this.started = level.getGameTime();
        this.x = outlet.x;
        this.y = outlet.y;
        this.z = outlet.z;
        this.volume = gain;
        this.pitch = 0.96f + this.random.nextFloat() * 0.08f;
    }

    public static void emit(BlockPos pos, boolean launch) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) {
            PENDING.add(new Arrival(level, Vec3.atCenterOf(pos), level.getGameTime(), launch));
        }
    }

    static void clientTick(Minecraft minecraft, ClientLevel level) {
        if (PENDING.isEmpty() && PLAYING.isEmpty()) {
            return;
        }
        var sounds = minecraft.getSoundManager();
        PLAYING.removeIf(sound -> !sound.canPlaySound() || !sounds.isActive(sound));
        Vec3 listener = minecraft.gameRenderer.getMainCamera().getPosition();
        long now = level.getGameTime();
        var iterator = PENDING.iterator();
        while (iterator.hasNext()) {
            Arrival arrival = iterator.next();
            double distance = listener.distanceTo(arrival.outlet());
            long age = now - arrival.emitted() - NozzleSoundField.delay(distance);
            if (arrival.level() != level || age >= NozzleSoundField.INTERVAL) {
                iterator.remove();
                continue;
            }
            // 从近处走入远场时只接续轰鸣，避免重放已经经过的起喷冲击。
            boolean launch = arrival.launch() && age <= 1;
            var event = launch ? AddonSounds.ENGINE_DISTANT_LAUNCH : AddonSounds.ENGINE_DISTANT;
            if (SoundHelper.INSTANCE.shouldMute(level, event.get().getLocation(), arrival.outlet())) {
                iterator.remove();
                continue;
            }
            float gain = NozzleSoundField.gain(distance);
            if (age < 0 || gain <= 0) {
                continue;
            }
            // 跨入远场时第一段可能晚播。续段提前到达就留在队列中，直到上一段进入淡出期。
            boolean busy = PLAYING.size() >= NozzleSoundField.MAX_SOURCES * 2;
            for (DistantNozzleSound sound : PLAYING) {
                if (now - sound.started < (launch ? 8 : NozzleSoundField.INTERVAL)
                    && sound.outlet.distanceToSqr(arrival.outlet()) <= NozzleSoundField.GROUP_RADIUS * NozzleSoundField.GROUP_RADIUS) {
                    busy = true;
                    break;
                }
            }
            if (busy) {
                // 起喷冲击只在到达时播放，避免同一发射台的重复爆响延后变成轰鸣。
                if (launch) {
                    iterator.remove();
                }
                continue;
            }
            iterator.remove();
            var sound = new DistantNozzleSound(level, arrival.outlet(), launch, gain);
            sounds.play(sound);
            PLAYING.add(sound);
        }
    }

    static void clear() {
        PENDING.clear();
        PLAYING.forEach(DistantNozzleSound::stop);
        PLAYING.clear();
    }

    @Override
    public boolean canPlaySound() {
        return Minecraft.getInstance().level == this.level && !isStopped()
            && !SoundHelper.INSTANCE.shouldMute(this.level, getLocation(), this.outlet);
    }

    @Override
    public void tick() {
        Vec3 listener = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        this.volume = NozzleSoundField.gain(listener.distanceTo(outlet));
        if (!canPlaySound()) {
            stop();
        }
    }

    private record Arrival(ClientLevel level, Vec3 outlet, long emitted, boolean launch) {
    }
}
