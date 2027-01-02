package dev.anvilcraft.pigeonplus.client.sound;

import dev.anvilcraft.pigeonplus.init.AddonSounds;
import dev.dubhe.anvilcraft.api.sound.SoundHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

final class NozzleSoundInstance extends AbstractTickableSoundInstance {
    private static final int FADE_OUT_TICKS = 6;
    private final boolean ignition;
    private Vec3 position;
    private int fadeTicks;

    NozzleSoundInstance(Vec3 outlet, boolean ignition) {
        super(ignition ? AddonSounds.ENGINE_ON.get() : AddonSounds.ENGINE_FIRE.get(), SoundSource.BLOCKS, RandomSource.create());
        this.ignition = ignition;
        this.looping = !ignition;
        this.delay = 0;
        this.moveTo(outlet);
    }

    void moveTo(Vec3 position) {
        this.position = position;
        this.x = position.x;
        this.y = position.y;
        this.z = position.z;
    }

    boolean isMuted() {
        var level = Minecraft.getInstance().level;
        return level == null || SoundHelper.INSTANCE.shouldMute(level, getIdentifier(), position);
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    void mix(float progress) {
        double angle = progress * Math.PI / 2;
        this.volume = (float) (this.ignition ? Math.cos(angle) : Math.sin(angle));
    }

    @Override
    public void tick() {
        if (isMuted()) {
            stop();
            return;
        }
        if (this.fadeTicks > 0) {
            this.volume *= (this.fadeTicks - 1f) / this.fadeTicks;
            if (--this.fadeTicks == 0) {
                this.stop();
            }
        }
    }

    void fadeOut() {
        this.fadeTicks = FADE_OUT_TICKS;
    }

    void forceStop() {
        if (!this.isStopped()) {
            this.stop();
            Minecraft.getInstance().getSoundManager().stop(this);
        }
    }
}
