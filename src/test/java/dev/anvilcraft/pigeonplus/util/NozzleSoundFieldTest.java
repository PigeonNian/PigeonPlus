package dev.anvilcraft.pigeonplus.util;

import dev.anvilcraft.pigeonplus.init.AddonSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.List;

final class NozzleSoundFieldTest {
    public static void main(String[] args) {
        if (!NozzleSoundFieldTest.class.desiredAssertionStatus()) {
            throw new IllegalStateException("回归检查需要启用 Java 断言");
        }
        double near = AddonSounds.ENGINE_FIRE_RANGE;
        int far = AddonSounds.ENGINE_DISTANT_RANGE;
        assert NozzleSoundField.gain(near / 4) == 0;
        assert NozzleSoundField.gain(near * 0.75) > 0;
        assert NozzleSoundField.gain(near * 0.75) < NozzleSoundField.gain(near);
        assert NozzleSoundField.gain(far - 1) > 0 && NozzleSoundField.gain(far) == 0;
        assert NozzleSoundField.delay(near) > 0;
        assert NozzleSoundField.delay(near) < NozzleSoundField.delay(far / 2);
        assert NozzleSoundField.delay(far / 2) < NozzleSoundField.delay(far);

        Vec3 listener = Vec3.atCenterOf(BlockPos.ZERO);
        var close = new NozzleSoundField.Pulse(new BlockPos(70, 0, 0), false);
        var launch = new NozzleSoundField.Pulse(new BlockPos(72, 0, 0), true);
        var distant = new NozzleSoundField.Pulse(new BlockPos(far - 2, 0, 0), false);
        var above = new NozzleSoundField.Pulse(new BlockPos(0, far - 3, 0), false);
        var below = new NozzleSoundField.Pulse(new BlockPos(0, 1 - far, 0), false);
        var outside = new NozzleSoundField.Pulse(new BlockPos(0, 0, far + 1), true);
        assert NozzleSoundField.select(List.of(outside), listener).isEmpty();
        assert NozzleSoundField.select(List.of(close, launch), listener).equals(List.of(launch));
        var sources = List.of(distant, above, below, close);
        var selected = NozzleSoundField.select(sources, listener);
        assert selected.contains(close) && !selected.contains(below);
        assert selected.equals(NozzleSoundField.select(sources.reversed(), listener));
        var weak = new NozzleSoundField.Pulse(new BlockPos(33, 0, 0), false);
        var strong = new NozzleSoundField.Pulse(new BlockPos(49, 0, 0), false);
        assert NozzleSoundField.select(List.of(weak, strong), listener).equals(List.of(strong));
    }
}
