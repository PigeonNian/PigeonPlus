package dev.anvilcraft.pigeonplus.client.sound;

import dev.anvilcraft.pigeonplus.init.AddonSounds;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

final class NozzleSoundInstance extends AbstractTickableSoundInstance {
    private static final int FADE_OUT_TICKS = 6;
    private final boolean ignition;
    private int fadeTicks;

    NozzleSoundInstance(BlockPos outlet, boolean ignition) {
        super(ignition ? AddonSounds.ENGINE_ON.get() : AddonSounds.ENGINE_FIRE.get(), SoundSource.BLOCKS, RandomSource.create());
        this.ignition = ignition;
        this.looping = !ignition;
        this.delay = 0;
        this.x = outlet.getX() + 0.5;
        this.y = outlet.getY() + 0.5;
        this.z = outlet.getZ() + 0.5;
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
        this.stop();
    }
}
