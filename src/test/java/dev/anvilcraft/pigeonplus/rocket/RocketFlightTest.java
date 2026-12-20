package dev.anvilcraft.pigeonplus.rocket;

import dev.anvilcraft.pigeonplus.util.NozzleExhaustUtil.JetPropellant;
import net.minecraft.nbt.CompoundTag;

final class RocketFlightTest {
    public static void main(String[] args) {
        if (!RocketFlightTest.class.desiredAssertionStatus()) {
            throw new IllegalStateException("回归检查需要启用 Java 断言");
        }
        RocketFlight flight = new RocketFlight(128, 80, 0.2, 0.4, JetPropellant.HYDROGEN);
        assert flight.duration() == 160;
        assert flight.altitude(0) == 0.0;
        assert Math.abs(flight.altitude(flight.halfTicks()) - 128.0) < 0.0001;
        assert Math.abs(flight.altitude(flight.duration())) < 0.0001;
        assert flight.throttle(-1) >= 0.0F && flight.throttle(-1) <= 1.0F;
        assert flight.throttle(flight.halfTicks()) >= 0.0F && flight.throttle(flight.halfTicks()) <= 1.0F;
        CompoundTag tag = flight.save();
        RocketFlight loaded = RocketFlight.load(tag);
        assert loaded.equals(flight);
    }
}
